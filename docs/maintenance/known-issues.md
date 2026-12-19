# 已知问题与契约限制

本文档记录通过逐文件源码审查确认的契约实现细节偏差、并发窗口、异常边界以及构建/发布流程限制。所有结论均对照仓库当前源码（版本 `1.3.0`）核实。

---

## 1. 注册表重复注册

`ChunkyRuntimeRegistry`、`CruiseSignalsRegistry`、`GreatWallReadinessRegistry` 按同一 `ownerId` 替换实例。预览与地图注册表有各自的重复注册规则，接入前请查[接口参考](../api/reference.md)。

## 2. 河流重置

`RiverReadinessApi.reset()` 清除就绪状态并换代，跨世界监听器继续保留。旧快照中尚未认领的回调会被跳过，注销也会使对应订阅失效。晚订阅补发与独立重复发布继续支持，每份订阅对同一发布代最多认领一次。

认领后回调在锁外执行，因此已经认领的回调允许结束。API 无法撤销回调发起的异步工作，订阅方需在提交世界变更前核对自己的世界句柄，并自行控制注销时机。

## 3. 门面 `describe()` 方法未捕获 `ownerId()` 异常

- **涉及文件**：
  - `api/.../incoming/ChunkyRuntimeApi.java`（第 57 行 `runtime.ownerId()`）
  - `api/.../incoming/CruiseSignalsApi.java`（第 63 行 `p.ownerId()`）
  - `api/.../incoming/GreatWallReadinessApi.java`（第 84 行 `p.ownerId()`）
- **现象**：上述三个门面类的业务查询方法均用 `try { ... } catch (RuntimeException | LinkageError failure)` 做了完整兜底（`GreatWallReadinessApi.describe()` 也单独捕获了 `progressSignature()`），但它们在拼接诊断字符串时**直接调用提供方的 `ownerId()` 且未包在 `try/catch` 内**。
- **对比**：`RoadLoadSignalsRegistry.describeAll()` 将整个单源格式化逻辑（包含 `s.ownerId()`）都放在 `try/catch` 内。
- **影响**：若某个受损或版本失配的提供方在 `ownerId()` 中抛出 `RuntimeException` 或 `LinkageError`，调用 `describe()` 会直接抛出异常，违背门面「任何情况下都不抛异常」的声明。

---

## 4. B10 生命周期订阅

生命周期订阅在后端缺席时排队，替换后端时迁移，卸载时恢复待绑定。每份绑定使用独立代理，注销或换代会使旧代理失效。在途注册结束后补做撤销，部分注册后抛异常也会清理，撤销后重加同一监听器不会被旧绑定的清理误删。

外部后端与用户监听器均在注册表锁外执行，支持回调重入或转交其他线程。已经通过绑定有效性检查的回调允许结束。后端拒绝撤销时会记录警告，旧代理继续保持失效，消费方仍需校验耗时或异步工作的世界句柄。

离线 `:api:lifecycleContractTest` 覆盖补注册时撤销、卸载、重新排队与重复安装。`:api:readinessRaceContractTest` 使用显式线程屏障覆盖在途注册撤销、后端替换、重加同一监听器、部分注册失败，以及河流重置和重入发布。

## 5. `WorldgenPreviewApi` 与 `RoadOverlayApi` 缺少 `unregister()` 与异常兜底

- **涉及文件**：`api/.../outgoing/WorldgenPreviewApi.java`、`api/.../outgoing/RoadOverlayApi.java`
- **缺少注销能力**：
  - `WorldgenPreviewApi` 仅有 `register(String id, Provider provider)`，使用 `putIfAbsent` 且重复注册不同实例即抛 `IllegalStateException`，**没有 `unregister(String id)`**。
  - `RoadOverlayApi` 仅有 `register(Provider next, Predicate<Object> mayView)`，更换实例会抛 `IllegalStateException`，**没有 `unregister()`**。
  - **影响**：一旦注册，提供方无法在运行期热卸载或由测试干净重置全局状态（例如 `WorldgenPreviewContractTest` 依赖一次性进程隔离执行）。
- **缺少异常兜底与非空边界**：
  - `WorldgenPreviewApi.peek(...)` 直接调用 `Objects.requireNonNull(provider.peek(...))`，**没有捕获 `RuntimeException | LinkageError`**（相比之下同类的 `completed(...)` 有完整的 `try/catch`）；且 `id == null` 时 `ConcurrentHashMap.get(null)` 会直接抛 `NullPointerException`。
  - `RoadOverlayApi.peek(...)` 与 `isAllowed(...)` **同样没有捕获 `RuntimeException | LinkageError`**，且 `RoadOverlayApi.peek` 未对提供方返回值做 `Objects.requireNonNull` 检查。

---

## 6. `RoadLoadSnapshot` 缺少 `foregroundActivity()`、缺少异常兜底且未被消费

- **涉及文件**：`api/.../outgoing/RoadLoadSnapshot.java`、`api/.../outgoing/RoadLoadSignalsRegistry.java`
- **字段缺失**：`RoadLoadSignals` 明确区分了 `foregroundInteraction()`（只看交互）与 `foregroundActivity()`（移动或交互，Javadoc 明确强调「不能与前者合并」），但 `RoadLoadSnapshot` 记录仅包含 `foregroundInteraction` 字段，`RoadLoadSignalsRegistry.snapshot()` 也只聚合了 `s.foregroundInteraction()`，完全丢失了 `foregroundActivity` 维度。
- **缺少异常捕获**：`RoadLoadSnapshot.busy(LoadKind kind, List<RoadLoadSignals> all)` 在遍历 `all` 调用 `s.kind()` 与 `s.busy()` 时未捕获 `RuntimeException | LinkageError`（而 `RoadLoadSignalsRegistry.isBusy(LoadKind)` 有捕获）。
- **防御性复制缺失**：`RoadLoadSnapshot` 紧凑构造器未对 `sources` 参数执行 `List.copyOf`（仅靠 `snapshot()` 内部传参保证）。
- **生态消费现状**：经核验各兄弟仓库源码，`RoadLoadSnapshot` 与 `RoadLoadSignalsRegistry.snapshot()` **目前未被任何模组实际消费**；此外 `RoadLoadSignalsRegistry.snapshot()` 会向 `recommendedRoadWorkerThreads(-1)` 传入 `-1`，因此实际调度方均直接读取 `sources()`。

---

## 7. 缺失 `v1.2.0` 与 `v1.3.0` Git 标签

- **核验结果**：仓库当前历史提交已推进到 `1.3.0`（`bfbc1cf`），但本地/远端 Git 标签仅存在 `v1.1.2`，**缺少 `v1.2.0` 与 `v1.3.0` 标签**。
- **影响**：`.github/workflows/release-api.yml` 仅在推送 `v*.*.*` 标签时触发自动打包并发布到 GitHub Releases，因此 `1.2.0` 与 `1.3.0` 目前尚未通过该工作流自动生成对应的 GitHub Release 条目。

---

## 8. B16 发布前检查

发布工作流执行 `:api:check :api-fabric:build`，包含预览契约 11 项、规划生命周期契约、并发契约 9 项及独立包检查。历史标签的归属仍需核对。

## 9. 其他契约消费现状备忘

- **`ReadinessState.BLOCKED`**：契约虽定义了 `BLOCKED` 状态（及 `shouldWait()` 对其返回 `true`），但当前 `roadweaver-next` 后端 `ApiBackendImpl.mapState` 不会产出 `BLOCKED`，规划失败会被映射为 `UNKNOWN`（按「不阻塞」处理）以避免永久卡死预生成。
- **非契约反射残留**：`plaincraft-c2me-runtime-qos` 目前仍通过反射探测 `PlayerChunkPriorityGuard.isForegroundActivityActive()`，尚未迁移至 `RoadLoadSignalsRegistry`。
