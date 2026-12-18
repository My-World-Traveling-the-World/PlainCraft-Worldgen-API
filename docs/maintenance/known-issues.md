# 已知问题与契约限制

本文档记录通过逐文件源码审查确认的契约实现细节偏差、并发窗口、异常边界以及构建/发布流程限制。所有结论均对照仓库当前源码（版本 `1.3.0`）核实。

---

## 1. 注册表文件头注释与重复注册实际行为不一致

- **涉及文件**：
  - `api/.../outgoing/ChunkyRuntimeRegistry.java`
  - `api/.../outgoing/CruiseSignalsRegistry.java`
  - `api/.../outgoing/GreatWallReadinessRegistry.java`
- **现象**：三个文件首行文件职责注释均写为「`按 ownerId 注册/注销，重名直接拒绝`」，但 `register(...)` 方法的 Javadoc 明确写明「`重复注册同一 ownerId() 会覆盖旧的`」，且实现使用 `PROVIDERS.put(id, ...)` **静默覆盖**旧实例。
- **对比**：`WorldgenPreviewApi.register(...)` 使用 `PROVIDERS.putIfAbsent(...)` 且重名不同实例会抛 `IllegalStateException`；`RoadOverlayApi.register(...)` 对不同实例也会抛 `IllegalStateException`。
- **影响**：调用方若期望通过重名抛异常捕获冲突，在这三个注册表上不会触发异常而是直接覆盖。

---

## 2. `RiverReadinessApi.reset()` Javadoc 与实现矛盾

- **涉及文件**：`api/.../incoming/RiverReadinessApi.java`
- **现象**：`reset()` 方法的第一句 Javadoc 写着「`清空就绪状态与监听器`」，但紧接着下一段写「`只清状态、不回调任何东西 —— 监听器注销由它们自己的生命周期负责`」，且实现体仅执行：
  ```java
  readyProviderId = null;
  ```
  **并未清空 `LISTENERS`**（`LISTENERS.clear()` 仅存在于 `clearListenersForTest()` 中）。
- **实际行为**：在 `StreamsServerLifecycleMixin.stopServer` 通过 `RiverReadinessBroadcast.reset()` 清理状态时，**只清除 `readyProviderId`**，订阅者列表跨存档保留。这与 `RiverReadinessBroadcast.reset()` 的 Javadoc（「订阅方列表保持不动」）一致，但 `RiverReadinessApi.reset()` 的首句注释表述有误。

---

## 3. 门面 `describe()` 方法未捕获 `ownerId()` 异常

- **涉及文件**：
  - `api/.../incoming/ChunkyRuntimeApi.java`（第 57 行 `runtime.ownerId()`）
  - `api/.../incoming/CruiseSignalsApi.java`（第 63 行 `p.ownerId()`）
  - `api/.../incoming/GreatWallReadinessApi.java`（第 84 行 `p.ownerId()`）
- **现象**：上述三个门面类的业务查询方法均用 `try { ... } catch (RuntimeException | LinkageError failure)` 做了完整兜底（`GreatWallReadinessApi.describe()` 也单独捕获了 `progressSignature()`），但它们在拼接诊断字符串时**直接调用提供方的 `ownerId()` 且未包在 `try/catch` 内**。
- **对比**：`RoadLoadSignalsRegistry.describeAll()` 将整个单源格式化逻辑（包含 `s.ownerId()`）都放在 `try/catch` 内。
- **影响**：若某个受损或版本失配的提供方在 `ownerId()` 中抛出 `RuntimeException` 或 `LinkageError`，调用 `describe()` 会直接抛出异常，违背门面「任何情况下都不抛异常」的声明。

---

## 4. `PlanningLifecycleApi` 启动期刷新竞态窗口

- **涉及文件**：`api/.../incoming/PlanningLifecycleApi.java` 与 `api/.../RoadWeaverApi.java`
- **现象**：`RoadWeaverApi.installBackend(instance)` 先将 `volatile backend = instance`，随后调用 `PlanningLifecycleApi.flushPending(instance)`；而 `flushPending` 遍历 `PENDING`（`CopyOnWriteArrayList`）后调用 `PENDING.clear()`。与此同时，`addListener` 先读取 `RoadWeaverBackend b = RoadWeaverApi.backend()`，若看到 `b == null` 则执行 `PENDING.add(listener)`。
- **潜在竞态窗口**：
  1. 线程 A 在 `addListener` 中读到 `b == null` 后挂起；线程 B 执行 `installBackend` 完成 `flushPending` 并 `PENDING.clear()`；线程 A 恢复并执行 `PENDING.add(listener)`，导致该监听器永远滞留在 `PENDING` 中且不会被注入后端。
  2. 线程 A 在 `flushPending` 遍历快照之后、`PENDING.clear()` 之前向 `PENDING` 写入监听器，随后会被 `PENDING.clear()` 一并清空而丢失。
- **规避建议**：Fabric 模组 `onInitialize()` 通常在主线程串行执行，尽量避免从后台线程并发调用 `addListener` 与 `installBackend`。

---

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

## 8. CI 发布工作流未执行 `:api:previewContractTest`

- **涉及文件**：`.github/workflows/release-api.yml`（第 18 行）与 `api/build.gradle`（第 43 行）
- **原因**：`api/build.gradle` 将 `previewContractTest` 挂接到了 `:api:check`，而 `.github/workflows/release-api.yml` 仅执行：
  ```bash
  bash ./gradlew :api-fabric:build
  ```
  `:api-fabric:build` 只会执行 `:api-fabric:check`（包含 `:api-fabric:verifyStandaloneApi`）以及 `:api:classes` / 编译前置，**不会自动触发 `:api:check` / `:api:previewContractTest`**。
- **规避建议**：在本地验证或发版前，显式运行 `./gradlew :api:previewContractTest :api-fabric:build`（或 `./gradlew check build`）。

---

## 9. 其他契约消费现状备忘

- **`ReadinessState.BLOCKED`**：契约虽定义了 `BLOCKED` 状态（及 `shouldWait()` 对其返回 `true`），但当前 `roadweaver-next` 后端 `ApiBackendImpl.mapState` 不会产出 `BLOCKED`，规划失败会被映射为 `UNKNOWN`（按「不阻塞」处理）以避免永久卡死预生成。
- **非契约反射残留**：`plaincraft-c2me-runtime-qos` 目前仍通过反射探测 `PlayerChunkPriorityGuard.isForegroundActivityActive()`，尚未迁移至 `RoadLoadSignalsRegistry`。
