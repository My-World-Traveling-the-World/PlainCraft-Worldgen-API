# 已知问题与契约限制

本文档记录通过逐文件源码审查确认的契约实现细节偏差、并发窗口、异常边界以及构建/发布流程限制。所有结论均对照仓库当前源码（版本 `1.3.0`）核实。

## 2026-12-23 离线任务收口

本轮修复了三个运行时诊断门面未捕获 `ownerId()` 异常的问题，并让 `RoadLoadSnapshot.busy(...)` 按源隔离 `RuntimeException | LinkageError`，坏提供方不会阻断后续负载源。`PREVIEW-CONTRACT` 扩展为 `checks=41`，` :api:check`、契约包、Fabric 正式包和独立验包全部通过。

`RoadLoadSnapshot` 仍不增加 `foregroundActivity` 记录字段。该字段属于 `RoadLoadSignals` 的独立语义，直接扩展公开 `record` 会改变构造器和访问器 ABI，留待下一次版本化 API 变更；当前调用方继续从 `RoadLoadSignals` 读取该维度。

---

## 1. 注册表重复注册

`ChunkyRuntimeRegistry`、`CruiseSignalsRegistry`、`GreatWallReadinessRegistry` 按同一 `ownerId` 替换实例。预览与地图注册表有各自的重复注册规则，接入前请查[接口参考](../api/reference.md)。

## 2. 河流重置

`RiverReadinessApi.reset()` 清除就绪状态并换代，跨世界监听器继续保留。旧快照中尚未认领的回调会被跳过，注销也会使对应订阅失效。晚订阅补发与独立重复发布继续支持，每份订阅对同一发布代最多认领一次。

认领后回调在锁外执行，因此已经认领的回调允许结束。API 无法撤销回调发起的异步工作，订阅方需在提交世界变更前核对自己的世界句柄，并自行控制注销时机。

## 3. 门面 `describe()` 的异常边界（已修复）

- **涉及文件**：
  - `api/.../incoming/ChunkyRuntimeApi.java`（第 57 行 `runtime.ownerId()`）
  - `api/.../incoming/CruiseSignalsApi.java`（第 63 行 `p.ownerId()`）
  - `api/.../incoming/GreatWallReadinessApi.java`（第 84 行 `p.ownerId()`）
- **处理**：三个门面现在也对 `ownerId()` 单独捕获 `RuntimeException | LinkageError`，诊断字符串使用失败类型占位并继续输出其他状态。
- **对比**：`RoadLoadSignalsRegistry.describeAll()` 将整个单源格式化逻辑（包含 `s.ownerId()`）都放在 `try/catch` 内。
- **验证**：契约回归注入会抛异常的提供方，确认三个 `describe()` 都能返回字符串，不向调用方泄漏异常。

---

## 4. B10 生命周期订阅

生命周期订阅在后端缺席时排队，替换后端时迁移，卸载时恢复待绑定。每份绑定使用独立代理，注销或换代会使旧代理失效。在途注册结束后补做撤销，部分注册后抛异常也会清理，撤销后重加同一监听器不会被旧绑定的清理误删。

外部后端与用户监听器均在注册表锁外执行，支持回调重入或转交其他线程。已经通过绑定有效性检查的回调允许结束。后端拒绝撤销时会记录警告，旧代理继续保持失效，消费方仍需校验耗时或异步工作的世界句柄。

离线 `:api:lifecycleContractTest` 覆盖补注册时撤销、卸载、重新排队与重复安装。`:api:readinessRaceContractTest` 使用显式线程屏障覆盖在途注册撤销、后端替换、重加同一监听器、部分注册失败，以及河流重置和重入发布。

## 5. 预览与地图提供方的进程生命周期

2026-12-22 检查工作区全部 Java 源码，生产注册方为河流、长城、道路和巨树的初始化入口。它们按每次传入的世界句柄选择缓存或当前会话。当前工作区提供这些接口的生产实现，查询与权限门面暂未发现生产消费方。

提供方的注册期覆盖整个模组进程，换世界时继续使用相同提供方并查询新的世界句柄。同一实例允许重复注册，同标识的其他实例会抛出 `IllegalStateException`。地图允许原提供方刷新权限谓词，冲突或无效注册保留原配置。

查询错误向调用方传播，提供方以 `UNAVAILABLE` 表达当前计划缺席。`WorldgenPreviewApi.peek()` 的空返回值触发 `NullPointerException`，`RoadOverlayApi.Provider` 也应返回非空快照。实际施工完成后的通知逐订阅捕获 `RuntimeException | LinkageError`，记录警告后继续通知后续订阅。

离线契约直接验证重复注册、冲突保留、跨世界查询、权限刷新、异常传播、订阅撤销及异常订阅隔离。每次测试由独立 `JavaExec` 进程执行。运行期卸载或替换提供方的需求继续由未来接入场景决定。

---

## 6. 负载快照的用途与不可变来源

- **涉及文件**：`api/.../outgoing/RoadLoadSnapshot.java`、`api/.../outgoing/RoadLoadSignalsRegistry.java`
- **字段缺失**：`RoadLoadSignals` 明确区分了 `foregroundInteraction()`（只看交互）与 `foregroundActivity()`（移动或交互，Javadoc 明确强调「不能与前者合并」），但 `RoadLoadSnapshot` 记录仅包含 `foregroundInteraction` 字段，`RoadLoadSignalsRegistry.snapshot()` 也只聚合了 `s.foregroundInteraction()`，完全丢失了 `foregroundActivity` 维度。
- **异常边界**：`RoadLoadSnapshot.busy(LoadKind kind, List<RoadLoadSignals> all)` 现在按源捕获 `RuntimeException | LinkageError`，坏源被跳过，后续源继续判断；`RoadLoadSignalsRegistry.isBusy(LoadKind)` 保持同样语义。
- **来源已固定**：2026-12-22 为公开构造器补充 `List.copyOf(sources)`，直接构造与注册表构造统一生成不可变来源列表。回归先复现外部清空原列表会改变快照，修复后同时验证原列表隔离与返回列表只读。注册表直接传递本地列表，由构造器统一复制。
- **生态消费现状**：当前维护中模组均直接读取 `sources()` 并传入真实线程上下文，工作区内仅冻结旧版 `roadweaver` 的 `LoadSignalBridge` 消费 `snapshot()`。该快照的推荐值按 `-1` 上下文聚合，供诊断使用。公开字段及方法签名保持兼容。

---

## 7. 缺失 `v1.2.0` 与 `v1.3.0` Git 标签

- **核验日期**为 2026-12-22，`git ls-remote --tags origin` 仅返回 `v1.1.2`，注解标签对象为 `b8f3ce2dda3576587b869e17ddb0d8c5f1e16198`，目标提交为 `b696c413de0d5da89d2c07c45979dadd949237d6`。该提交的产品版本为 `1.1.2`。
- 产品版本 `1.2.0` 首次出现在提交 `649f111`，`1.3.0` 首次出现在 `4f96cb4`。远端仍缺少对应标签，历史发布归属由维护者确认后处理。
- `.github/workflows/release-api.yml` 仅在推送 `v*.*.*` 标签时触发，发布包名必须与标签去除 `v` 后的版本一致。当前源码版本与构建成品均为 `1.3.0`。

---

## 8. B16 发布前检查

2026-12-22 使用 JDK 21 离线执行 `:api:check :api:contractJar :api-fabric:build :api-fabric:devModJar :api-fabric:contractIntermediaryJar` 全部通过。预览、地图、负载快照与就绪枚举合计 36 个实际校验点，生命周期切换场景通过，并发契约 9 个场景通过，独立包检查通过。

`:api:previewContractTest` 的校验计数随实际成功断言累加，输出 `PREVIEW-CONTRACT PASS checks=41`。测试中的预期订阅异常会生成警告，并验证后续订阅继续收到通知。完整入口为 `:api:check`，同时执行预览、生命周期和并发三套离线契约。

## 9. 其他契约消费现状备忘

- **`ReadinessState.BLOCKED`**：契约虽定义了 `BLOCKED` 状态（及 `shouldWait()` 对其返回 `true`），但当前 `roadweaver-next` 后端 `ApiBackendImpl.mapState` 不会产出 `BLOCKED`，规划失败会被映射为 `UNKNOWN`（按「不阻塞」处理）以避免永久卡死预生成。
- **非契约反射残留**：`plaincraft-c2me-runtime-qos` 目前仍通过反射探测 `PlayerChunkPriorityGuard.isForegroundActivityActive()`，尚未迁移至 `RoadLoadSignalsRegistry`。
