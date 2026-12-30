# API 完整参考（28 个公开类型）

本文档列出 `PlainCraft Worldgen API`（`1.4.0`，`API_VERSION = 1`）中全部 **28 个顶层公开类型**（及其嵌套公开类型）的精确签名、参数、返回值、线程安全模型、异步规则、缺失后端/提供方降级语义、生态调用方及契约稳定度。

---

## 目录

1. [`net.shiroha233.roadweaver.api`（3 个类型）](#1-netshiroha233roadweaverapi)
   - [RoadWeaverApi](#roadweaverapi) · [RoadWeaverBackend](#roadweaverbackend) · [RoadNetworkApi](#roadnetworkapi)
2. [`net.shiroha233.roadweaver.api.incoming`（11 个类型）](#2-netshiroha233roadweaverapiincoming)
   - [StructureReservationApi](#structurereservationapi) · [PlanningLifecycleApi](#planninglifecycleapi) · [PlanningLifecycleListener](#planninglifecyclelistener) · [PlanningReadinessApi](#planningreadinessapi) · [CorridorPlanning](#corridorplanning) · [ReadinessState](#readinessstate) · [RiverReadinessApi](#riverreadinessapi) · [RiverReadinessListener](#riverreadinesslistener) · [GreatWallReadinessApi](#greatwallreadinessapi) · [CruiseSignalsApi](#cruisesignalsapi) · [ChunkyRuntimeApi](#chunkyruntimeapi)
3. [`net.shiroha233.roadweaver.api.outgoing`（14 个类型）](#3-netshiroha233roadweaverapioutgoing)
   - [RiverReadinessBroadcast](#riverreadinessbroadcast) · [GreatWallReadiness](#greatwallreadiness) · [GreatWallReadinessRegistry](#greatwallreadinessregistry) · [CruiseSignals](#cruisesignals) · [CruiseSignalsRegistry](#cruisesignalsregistry) · [ChunkyRuntime](#chunkyruntime) · [ChunkyRuntimeRegistry](#chunkyruntimeregistry) · [LoadKind](#loadkind) · [RoadLoadSignals](#roadloadsignals) · [RoadLoadSignalsRegistry](#roadloadsignalsregistry) · [RoadLoadSnapshot](#roadloadsnapshot) · [StreamsThreadControl](#streamsthreadcontrol) · [WorldgenPreviewApi](#worldgenpreviewapi) · [RoadOverlayApi](#roadoverlayapi)

---

## 1. `net.shiroha233.roadweaver.api`

### `RoadWeaverApi`

- **包名**：`net.shiroha233.roadweaver.api`
- **声明**：`public final class RoadWeaverApi`
- **稳定度**：稳定（`API_VERSION = 1`；引入自 `1.1.2`）
- **定位**：RoadWeaver 后端安装、可用性查询、能力位查询与诊断入口。

**公开常量**

| 常量 | 类型与值 | 含义 |
| --- | --- | --- |
| `API_VERSION` | `public static final int = 1` | API 主版本；仅在破坏性改动时递增 |
| `CAP_STRUCTURE_RESERVATION` | `public static final String = "structure.reservation"` | 能力位：结构占地预留 |
| `CAP_PLANNING_LIFECYCLE` | `public static final String = "planning.lifecycle"` | 能力位：规划生命周期回调 |
| `CAP_PLANNING_READINESS` | `public static final String = "planning.readiness"` | 能力位：规划就绪查询与协调 |
| `CAP_LOAD_SIGNALS` | `public static final String = "load.signals"` | 能力位：跨 mod 运行时负载信号 |

**公开方法**

| 方法签名 | 参数与返回值 | 说明 |
| --- | --- | --- |
| `public static void installBackend(RoadWeaverBackend instance)` | `instance`：后端实现，`null` 表示卸载 | **仅由 RoadWeaver 实现调用**，外部 mod 不得调用；安装、替换及卸载均触发 `PlanningLifecycleApi.flushPending(instance)` 更新有效订阅的绑定 |
| `public static RoadWeaverBackend backend()` | 返回当前 `RoadWeaverBackend` 或 `null` | 内部/门面读取当前 `volatile` 后端引用 |
| `public static boolean isAvailable()` | 返回 `true` 当且仅当后端已注入且 `b.isAvailable()` 为 `true` | 外部 mod 用于软依赖前置判定 |
| `public static Set<String> capabilities()` | 返回不可变能力名集合；无后端或后端返回 `null` 时返回 `Collections.emptySet()` | 返回 `Collections.unmodifiableSet(...)` |
| `public static boolean hasCapability(String capability)` | `capability`：建议传入 `CAP_*` 常量 | `capability == null` 返回 `false` |
| `public static String describe()` | 返回诊断字符串 | 缺失后端时返回 `"api=1 available=false backend=absent"`；有后端时返回 `"api=1 available=<bool> caps=<set>"` |

- **线程安全与异常**：`backend` 为 `volatile` 字段；`isAvailable()` / `capabilities()` / `describe()` 直接调用后端对应方法，未额外包裹 `try/catch`（要求后端自身稳定）。
- **缺失后端降级**：`backend() == null`、`isAvailable() == false`、`capabilities()` 为空集、`hasCapability(...) == false`。
- **生态使用**：RoadWeaver `onInitialize` 调用 `installBackend` 并打印 `describe()`；`ChunkyRoadAwareCoordinator` 调用 `isAvailable()`。

---

### `RoadWeaverBackend`

- **包名**：`net.shiroha233.roadweaver.api`
- **声明**：`public interface RoadWeaverBackend`
- **稳定度**：稳定 SPI（仅限 RoadWeaver 实现；引入自 `1.1.2`）
- **定位**：将 `api` 契约与 RoadWeaver 内部实现物理隔离的服务提供者接口。外部模组**不得**实现它。

**方法全集**

| 分组 | 方法签名 |
| --- | --- |
| 元信息 | `boolean isAvailable()`<br>`Set<String> capabilities()` |
| 结构预留 | `boolean reserveStructure(ServerLevel level, String structureId, BlockPos center, int[] rotationMirrored, int fallenDirection)`<br>`boolean isReserved(ServerLevel level, BlockPos pos)`<br>`void releaseChunk(ServerLevel level, ChunkPos chunk)`<br>`void clearReservationsForLevel(ServerLevel level)`<br>`void clearAllReservations()` |
| 生命周期 | `void addLifecycleListener(PlanningLifecycleListener listener)`<br>`void removeLifecycleListener(PlanningLifecycleListener listener)` |
| 规划就绪 | `ReadinessState requestRegion(ServerLevel level, int regionX, int regionZ)`<br>`ReadinessState regionState(ServerLevel level, int regionX, int regionZ)`<br>`String progressSummary(ServerLevel level)`<br>`void setChunkyPreflightActive(boolean active)`<br>`void setChunkyExclusiveActive(boolean active)`<br>`void markRegionDispatched(ServerLevel level, int regionX, int regionZ)` |
| 路网操作 | `void registerStructureEndpoint(ServerLevel level, BlockPos pos, String structureId, boolean autoConnect)`<br>`void ensureConnection(ServerLevel level, BlockPos from, BlockPos to, boolean generateImmediately)`<br>`void planRegion(ServerLevel level, int minBlockX, int minBlockZ, int maxBlockX, int maxBlockZ)` |

- **实现方**：`roadweaver-next` 中的 `ApiBackendImpl.INSTANCE`。

---

### `RoadNetworkApi`

- **包名**：`net.shiroha233.roadweaver.api`
- **声明**：`public final class RoadNetworkApi`
- **稳定度**：稳定（引入自 `1.1.2`）
- **定位**：向 RoadWeaver 路网登记结构端点、请求两点连通及异步规划矩形区域的对外门面。

**公开方法**

| 方法签名 | 参数与语义 | 缺失后端 / 异常降级 |
| --- | --- | --- |
| `public static void registerStructureEndpoint(ServerLevel level, BlockPos pos)` | 登记端点，`structureId = null`、`autoConnect = false` | 无操作（静默返回） |
| `public static void registerStructureEndpoint(ServerLevel level, BlockPos pos, boolean autoConnect)` | 登记端点，`structureId = null` | 无操作 |
| `public static void registerStructureEndpoint(ServerLevel level, BlockPos pos, String structureId, boolean autoConnect)` | `structureId` 为 `null`/空表示未知；`autoConnect` 为 `true` 时在后端尝试自动连接最近端点 | 无操作；捕获 `RuntimeException \| LinkageError` |
| `public static void ensureConnection(ServerLevel level, BlockPos from, BlockPos to)` | 确保两点存在连线，`generateImmediately = false` | 无操作 |
| `public static void ensureConnection(ServerLevel level, BlockPos from, BlockPos to, boolean generateImmediately)` | `generateImmediately = true` 表示同步立即生成道路 | 无操作；捕获 `RuntimeException \| LinkageError` |
| `public static void planRegion(ServerLevel level, int minBlockX, int minBlockZ, int maxBlockX, int maxBlockZ)` | 按方块坐标矩形请求异步规划区域内路网 | 无操作；捕获 `RuntimeException \| LinkageError` |

- **线程与异步规则**：所有方法均在门面层转发至 `RoadWeaverBackend` 并吞掉 `RuntimeException | LinkageError`。在 `roadweaver-next` 的 `ApiBackendImpl` 实现中：`registerStructureEndpoint` 与 `ensureConnection` 会检查 `server.isSameThread()`，若在非服务端线程调用将通过 `server.executeBlocking(...)` 切回服务端线程执行（仅处理主世界 `Level.OVERWORLD`）；`planRegion` 则通过 `AsyncPlanningOps.planRectAsync` 提交异步规划任务。
- **生态调用方**：`roadweaver-next` 的 `MapNetworkFabric`、`ApiEndpointGameTest`。

---

## 2. `net.shiroha233.roadweaver.api.incoming`

### `StructureReservationApi`

- **包名**：`net.shiroha233.roadweaver.api.incoming`
- **声明**：`public final class StructureReservationApi`
- **稳定度**：稳定（引入自 `1.1.2`）
- **定位**：供结构/巨树模组在放置前向 RoadWeaver 登记占地保护范围，使道路规划绕行。

**公开方法**

| 方法签名 | 参数与返回值 | 缺失后端 / 异常降级 |
| --- | --- | --- |
| `public static boolean reserve(ServerLevel level, String structureId, BlockPos center, int[] rotationMirrored, int fallenDirection)` | `structureId`：当前巨树实现所需的模板路径（不可用任意结构 ID 替代）；`center`：中心方块坐标；`rotationMirrored`：长度 2 的 `[rotation, mirrored]`，允许 `null`；`fallenDirection`：倒伏方向，未倒伏传 `-1`。<br>返回 `true` 表示已发布非空占地；`false` 表示不可用、参数无效、模板无需预留或读取失败 | 返回 `false` |
| `public static boolean isReserved(ServerLevel level, BlockPos pos)` | 查询指定世界坐标是否已处于预留保护中 | 返回 `false` |
| `public static void releaseChunk(ServerLevel level, ChunkPos chunk)` | 区块施工结案或卸载时释放该区块内预留 | 无操作 |
| `public static void clearForLevel(ServerLevel level)` | 清空指定世界的全部预留 | 无操作 |
| `public static void clearAll()` | 清空全部世界的预留（世界卸载时用） | 无操作 |

- **线程与异常**：全部方法均检查 `backend == null` 并捕获 `RuntimeException | LinkageError`。`reserve` / `isReserved` 失败返回 `false`；释放与清理类方法失败静默忽略。
- **生态调用方**：`tanshugetrees` 中的 `PlainCraftRoadReservation.reserve(...)` 在放置巨树前登记占地；`roadweaver-next` 中的 `RoadChunkConstruction` 在区块结案（`settled == true`）后调用底层释放。

---

### `PlanningLifecycleApi`

- **包名**：`net.shiroha233.roadweaver.api.incoming`
- **声明**：`public final class PlanningLifecycleApi`
- **稳定度**：稳定（引入自 `1.1.2`）
- **定位**：注册/注销 RoadWeaver 初始生成生命周期监听器，并在后端尚未注入时提供内存排队缓冲。

**公开方法**

| 方法签名 | 说明与返回值 |
| --- | --- |
| `public static boolean addListener(PlanningLifecycleListener listener)` | `null` 返回 `false`。同一实例重复登记时沿用已有订阅并返回 `true`。首次登记按后端状态排队或立即绑定，当前绑定抛 `RuntimeException \| LinkageError` 时返回 `false` |
| `public static void removeListener(PlanningLifecycleListener listener)` | 忽略 `null`。优先注销同一实例，找不到时注销首个 `equals` 匹配项。从原后端撤销对应绑定，在途注册结束后补做撤销，后端异常记录警告 |
| `public static void flushPending(RoadWeaverBackend backend)` | **内部用**，由 `RoadWeaverApi.installBackend` 调用；仅处理当前后端，替换时迁移有效订阅，卸载时恢复待绑定，注册失败的当前订阅会被撤销 |
| `public static int pendingCount()` | **内部诊断/测试用**，返回等待绑定的监听器数量，已绑定及正在注册的订阅不计入 |
| `public static void clearPendingForTest()` | **仅测试用**，清空排队队列 |

- **并发注册**。每次后端绑定使用独立代理，注销和替换使旧代理失效。外部后端与回调在锁外执行，允许重入。已经通过绑定有效性检查的回调可以结束，消费方需为耗时或异步工作校验自己的世界句柄。
- **生态调用方**：`streams-reflowing-src` 中的 `PlainCraftRoadWeaverBridge` 订阅初始生成开始/结束以切换采样加强档。

---

### `PlanningLifecycleListener`

- **包名**：`net.shiroha233.roadweaver.api.incoming`
- **声明**：`public interface PlanningLifecycleListener`
- **稳定度**：稳定（`onRiversPrewarmed()` 已废弃）
- **定位**：RoadWeaver 初始生成阶段回调接口。

**方法与嵌套类型**

| 成员 | 签名与说明 |
| --- | --- |
| `@Deprecated default void onRiversPrewarmed()` | **已废弃**：在道路结构扫描后的步骤触发，时机晚于真实河流预热；请改用 `RiverReadinessApi.addListener(...)` |
| `default void onInitialGenerationStart()` | 初始道路生成开始时触发 |
| `default void onInitialGenerationEnd(InitialGenerationSummary summary)` | 初始道路生成结束时触发（无论成败） |
| `record InitialGenerationSummary(int roadsRequested, int roadsBuilt, int roadsFailed, long elapsedMillis)` | 初始生成结果摘要：请求连线数、实际建成数、失败数与墙钟耗时（毫秒） |

- **线程与异常**：所有回调均在**服务端线程**触发，回调内请勿执行长耗时阻塞操作。`roadweaver-next` 在 `InitialGenerationEvents` 中捕获单个监听器的 `RuntimeException | LinkageError` 并记录警告日志，不中断其他监听器或道路生成。

---

### `CorridorPlanning`

`net.shiroha233.roadweaver.api.incoming.CorridorPlanning` 是 1.4.0 引入的可选接口。使用 `RoadWeaverApi.backend() instanceof CorridorPlanning corridor` 取得实现。后端缺失或未实现该接口时，调用方沿用原有区域预检。

```java
CompletableFuture<Void> prewarmCorridor(ServerLevel level, long[] chunks, BooleanSupplier current);
CompletableFuture<Void> connectCorridorVillages(ServerLevel level, long[] chunks, boolean wall, BooleanSupplier current);
```

调用方在主世界服务端线程发起请求。`chunks` 使用 `ChunkPos.asLong` 编码，数组在异步操作期间保持只读。`current` 可从工作线程读取，取消或切换世界后返回 `false`。`wall` 为真时按长城走向分侧补路。

先等 `prewarmCorridor` 完成，再按区域请求就绪，最后调用 `connectCorridorVillages`。跨刻检查完成状态，异步异常交给选区协调器处理。正常完成表示本轮检查和可行计划的提交已结束，也包含沿线没有可补接村庄的情况。实际方块施工随区块加载进行。

### `PlanningReadinessApi`

- **包名**：`net.shiroha233.roadweaver.api.incoming`
- **声明**：`public final class PlanningReadinessApi`
- **稳定度**：稳定（引入自 `1.1.2`）
- **定位**：面向区块预生成协调器（如 `ChunkyRoadAwareCoordinator`）的区域（32×32 区块）规划就绪查询、请求与让路协调入口。

**常量与公开方法**

| 成员 | 说明 | 缺失后端 / 异常降级 |
| --- | --- | --- |
| `public static final int REGION_CHUNKS = 32;` | 单个规划区域边长（32 区块 = 512 方块） | 常量 |
| `public static ReadinessState requestRegion(ServerLevel level, int regionX, int regionZ)` | 请求规划区域并查询其状态 | 返回 `ReadinessState.UNKNOWN`（后端返回 `null` 或抛异常同） |
| `public static ReadinessState regionState(ServerLevel level, int regionX, int regionZ)` | 非触发式查询区域当前就绪状态 | 返回 `ReadinessState.UNKNOWN` |
| `public static String progressSummary(ServerLevel level)` | 获取人类可读进度摘要 | 无后端返回 `"roadweaver unavailable"`；后端返回 `null` 转为 `""`；抛异常返回 `"roadweaver error: " + e.getClass().getSimpleName()` |
| `public static void setChunkyPreflightActive(boolean active)` | 通知 RoadWeaver Chunky 预检阶段开始/结束 | 无操作 |
| `public static void setChunkyExclusiveActive(boolean active)` | 通知 RoadWeaver Chunky 独占阶段开始/结束 | 无操作 |
| `public static void markRegionDispatched(ServerLevel level, int regionX, int regionZ)` | 标记某区域已由外部协调器派发预生成 | 无操作 |

- **生态调用方**：`plaincraft-chunky-autogen` 中的 `ChunkyRoadAwareCoordinator`。

---

### `ReadinessState`

- **包名**：`net.shiroha233.roadweaver.api.incoming`
- **声明**：`public enum ReadinessState`
- **稳定度**：稳定（引入自 `1.1.2`）
- **定位**：规划区域的五态就绪枚举，替代原本容易静默失效的裸 `String`。

**枚举值与方法**

| 枚举常量 / 方法 | 语义说明 |
| --- | --- |
| `READY` | 已就绪，协调器可安全启动该区域区块预生成 |
| `NOT_STARTED` | 尚未轮到该区域 |
| `IN_PROGRESS` | 正在规划中 |
| `BLOCKED` | 契约定义「被前置条件挡住」；⚠️ 当前 `roadweaver-next` 实现不产出此状态（将 `FAILED` 映射为 `UNKNOWN` 以防死锁） |
| `UNKNOWN` | RoadWeaver 不可用或状态未知 —— 调用方应按「不阻塞」处理 |
| `public boolean canStart()` | 仅当 `this == READY` 时返回 `true` |
| `public boolean shouldWait()` | 当 `this == IN_PROGRESS \|\| this == BLOCKED` 时返回 `true` |

---

### `RiverReadinessApi`

- **包名**：`net.shiroha233.roadweaver.api.incoming`
- **声明**：`public final class RiverReadinessApi`
- **稳定度**：稳定（引入自 `1.1.2`）
- **定位**：独立于 RoadWeaver 后端的「河流就绪」事件总线。提供方通过 `RiverReadinessBroadcast` 发布，订阅方通过本类订阅。

**公开方法**

| 方法签名 | 参数、返回值与语义 |
| --- | --- |
| `public static boolean addListener(RiverReadinessListener listener)` | `null` 返回 `false`。河流已就绪时，新订阅立即补发一次 `listener.onRiversReady(provider)`。同一实例重复登记时复用原订阅。两者均返回 `true` |
| `public static void removeListener(RiverReadinessListener listener)` | 忽略 `null`。优先注销同一实例，找不到时注销首个 `equals` 匹配项 |
| `public static boolean isReady()` | 是否已有提供方报告过就绪且此后未调用 `reset()` |
| `public static String readyProviderId()` | 最近一次报告就绪的提供方 ID；未就绪时为 `null` |
| `public static int listenerCount()` | 当前已注册监听器数量 |
| `public static int markReady(String providerId)` | **供 `RiverReadinessBroadcast` 内部转发**：`providerId` 为 `null` 或空串时规范化为 `"unknown"`，写入 `readyProviderId` 并换代，通知有效订阅并返回成功通知数；每次独立发布均可通知，旧代未认领通知随之失效 |
| `public static void reset()` | 清除 `readyProviderId` 并换代，保留订阅列表，使尚未认领的旧通知失效 |
| `public static void clearListenersForTest()` | **仅测试用**：同时清空 `LISTENERS` 与 `readyProviderId` |

- **线程与异常**。登记、发布、重置及通知认领在同一临界区核对，每份订阅对同一发布代最多认领一次。回调在锁外执行，已经认领的回调可以结束，消费方需核对自己的世界句柄。单个监听器的 `RuntimeException | LinkageError` 记录警告并继续通知其他订阅方。
- **生态调用方**：`plaincraft-great-wall` 的 `RoadWeaverLifecycleBridge`。

---

### `RiverReadinessListener`

- **包名**：`net.shiroha233.roadweaver.api.incoming`
- **声明**：`@FunctionalInterface public interface RiverReadinessListener`
- **稳定度**：稳定（引入自 `1.1.2`）
- **方法**：`void onRiversReady(String providerId);` —— 河流板块全部预热/落地后触发，`providerId` 如 `"streams"`。

---

### `GreatWallReadinessApi`

- **包名**：`net.shiroha233.roadweaver.api.incoming`
- **声明**：`public final class GreatWallReadinessApi`
- **稳定度**：稳定，`isTerminalFailure()` 和 `isStartupCommitted()` 兼容旧提供方
- **定位**：供道路侧查询长城预热是否就绪的门面，内部从 `GreatWallReadinessRegistry` 读取提供方（不经过 `RoadWeaverBackend`）。

**公开方法**

| 方法签名 | 语义说明 | 未接线 / 异常降级 |
| --- | --- | --- |
| `public static boolean isLinked()` | 是否有 `GreatWallReadiness` 提供方已注册 | `false` |
| `public static boolean isReady()` | 非阻塞询问长城是否已放行道路 | `false`（安全方向：宁可继续等待也不误放行） |
| `public static boolean isStartupCommitted()` | 同一提供方明确启动计划已持久化、完整保护已发布，且严格就绪及非终态失败时返回 `true`，允许消费方省去重复启动宽限 | `false`，旧提供方默认保留宽限 |
| `public static boolean awaitReady(long timeoutMillis)` | `timeoutMillis <= 0` 转为调用 `p.isReady()`；否则阻塞等待至多 `timeoutMillis` 毫秒 | `false` |
| `public static boolean isTerminalFailure()` | 是否明确确认本世界长城预热已终态失败 | `false`（探针缺失或异常不代表已失败） |
| `public static String progressSignature()` | 获取无时钟的进度签名，供上位检测卡死 | `null` |
| `public static String describe()` | 返回单行诊断文本 | 未接线返回 `"greatwall-readiness: linked=false"`；已接线时 `ownerId()` 与 `progressSignature()` 均有异常降级 |

- **生态调用方**：`roadweaver-next` 中的 `GreatWallPrewarmCompat`。

---

### `CruiseSignalsApi`

- **包名**：`net.shiroha233.roadweaver.api.incoming`
- **声明**：`public final class CruiseSignalsApi`
- **稳定度**：稳定（引入自 `1.1.2`）
- **定位**：查询超速巡航（`plaincraft-hyperspeed-lod-cruise`）资源档位、CPU 保护状态与 Sodium 构建线程建议。

**常量与公开方法**

| 成员 | 语义说明 | 未接线 / 异常降级 |
| --- | --- | --- |
| `public static final int NO_OPINION = -1;` | 提供方未给出建议的哨兵值（**切勿视为 0 线程**） | 常量 |
| `public static boolean isLinked()` | 是否有 `CruiseSignals` 提供方注册 | `false` |
| `public static boolean cpuProtectionActive()` | CPU 保护是否生效 | `false` |
| `public static int sodiumBuilderThreadLimit()` | Sodium 地形构建线程上限建议值 | `NO_OPINION` (`-1`) |
| `public static String resourceStageName()` | 资源档位名（如 `"NORMAL"` / `"PROTECTED_COMPAT"`） | `null` |
| `public static String describe()` | 单行诊断文本 | 未接线返回 `"cruise-signals: linked=false"`；已接线时 `ownerId()` 异常使用失败类型占位 |

- **生态调用方**：`plaincraft-chunky-autogen` 中的 `HyperSpeedCruiseBridge`（带 25 ms 本地缓存并将线程限制夹取到 `[1, 16]`）。

---

### `ChunkyRuntimeApi`

- **包名**：`net.shiroha233.roadweaver.api.incoming`
- **声明**：`public final class ChunkyRuntimeApi`
- **稳定度**：稳定（引入自 `1.1.2`）
- **定位**：查询 Chunky AutoGen 是否有活跃预生成任务，以及通知其热重载配置文件。

**公开方法**

| 方法签名 | 语义说明 | 未接线 / 异常降级 |
| --- | --- | --- |
| `public static boolean isLinked()` | `ChunkyRuntimeRegistry.isRegistered()` | `false` |
| `public static boolean hasActiveTasks()` | 预生成是否有活跃任务 | `false` |
| `public static boolean reloadSettings()` | 让提供方重新读取配置 | `false` |
| `public static String describe()` | 单行诊断文本 | 未接线返回 `"chunky-runtime: linked=false"`；已接线时 `ownerId()` 异常使用失败类型占位 |

- **生态调用方**：`plaincraft-chunky-autogen` 内的 `ChunkyTimeFreeze`（轮询 `hasActiveTasks()` 以决定是否冻结昼夜循环）；`plaincraft-autotune` 的 `PlainCraftAutoTuneSafetyGuard`（写入配置且前置可用时调用 `reloadSettings()`）。

---

## 3. `net.shiroha233.roadweaver.api.outgoing`

### `RiverReadinessBroadcast`

- **包名**：`net.shiroha233.roadweaver.api.outgoing`
- **声明**：`public final class RiverReadinessBroadcast`
- **稳定度**：稳定（引入自 `1.1.2`）
- **定位**：河流提供方发布「河流板块已就绪」的广播端，内部转发至 `RiverReadinessApi`。

**常量与方法**

| 成员 | 说明 |
| --- | --- |
| `public static final String PROVIDER_STREAMS = "streams";` | 河流模组标准 `providerId` |
| `public static int publishReady(String providerId)` | 调用 `RiverReadinessApi.markReady(providerId)`，返回成功通知的订阅方数量；支持跨存档重复调用 |
| `public static boolean isReady()` | 返回 `RiverReadinessApi.isReady()` |
| `public static int listenerCount()` | 返回 `RiverReadinessApi.listenerCount()` |
| `public static void reset()` | 建议在服务器停止时调用，清除 `readyProviderId`（保留订阅方列表）以便下一存档从干净状态启动 |

- **生态调用方**：`streams-reflowing-src` 中的 `StreamsPrewarmService`（发布就绪）与 `StreamsServerLifecycleMixin`（`stopServer` 时 `reset()`）。

---

### `GreatWallReadiness`

- **包名**：`net.shiroha233.roadweaver.api.outgoing`
- **声明**：`public interface GreatWallReadiness`
- **稳定度**：稳定，`isTerminalFailure()` 和 `isStartupCommitted()` 均提供默认 `false`
- **定位**：由长城实现的预热就绪探针契约。

**方法全集**

| 方法签名 | 实现约束 |
| --- | --- |
| `String ownerId()` | 非空标识，长城固定为 `"great-wall"` |
| `boolean isReady()` | 非阻塞询问是否放行；**不得抛异常**，内部出错须返回 `false` |
| `default boolean isStartupCommitted()` | 默认 `false`，仅在当前启动计划已持久化且完整保护已发布时可返回 `true`，消费方还需同时核对严格就绪与失败状态 |
| `default boolean isTerminalFailure()` | 默认返回 `false`；仅在确认本世界不会继续预热时返回 `true` |
| `boolean awaitReady(long timeoutMillis)` | 阻塞等待至多 `timeoutMillis`（`<= 0` 等同非阻塞查询）；内部出错须返回 `false` |
| `String progressSignature()` | 仅在实际工作推进时变化的签名字符串；**严禁包含墙钟耗时**；无信号或出错必须返回 `null`（勿返回空串或固定常量） |

- **生态实现方**：`plaincraft-great-wall` 的 `GreatWallReadinessProvider`。

---

### `GreatWallReadinessRegistry`

- **包名**：`net.shiroha233.roadweaver.api.outgoing`
- **声明**：`public final class GreatWallReadinessRegistry`
- **稳定度**：稳定（引入自 `1.1.2`）
- **定位**：`GreatWallReadiness` 全局并发注册表（`ConcurrentHashMap`）。

**公开方法**

| 方法签名 | 说明 |
| --- | --- |
| `public static void register(GreatWallReadiness provider)` | `provider == null` 忽略；`ownerId()` 为 `null` 或空白时抛 `IllegalArgumentException`；同 `ownerId()` **覆盖**旧值 |
| `public static void unregister(String ownerId)` | 按 `ownerId` 移除（`null` 安全） |
| `public static boolean isRegistered()` | `!PROVIDERS.isEmpty()` |
| `public static GreatWallReadiness get()` | 取首个已注册提供方，空表返回 `null` |
| `public static java.util.List<String> providers()` | 返回已注册 `ownerId` 不可变快照列表 |

---

### `CruiseSignals`

- **包名**：`net.shiroha233.roadweaver.api.outgoing`
- **声明**：`public interface CruiseSignals`
- **稳定度**：稳定（引入自 `1.1.2`）
- **定位**：超速巡航向外部公开的资源档位契约。

**方法全集**

| 方法签名 | 说明 |
| --- | --- |
| `String ownerId()` | 非空标识，超速巡航固定为 `"hyperspeed"` |
| `boolean cpuProtectionActive()` | CPU 保护是否激活 |
| `int sodiumBuilderThreadLimit()` | Sodium 构建线程上限建议值，无建议返回 `CruiseSignalsApi.NO_OPINION`（`-1`） |
| `String resourceStageName()` | 档位名（如 `"NORMAL"` / `"PROTECTED_COMPAT"`）；未知返回 `null`，不要返回空串 |

- **生态实现方**：`plaincraft-hyperspeed-lod-cruise` 的 `CruiseSignalsProvider`。

---

### `CruiseSignalsRegistry`

- **包名**：`net.shiroha233.roadweaver.api.outgoing`
- **声明**：`public final class CruiseSignalsRegistry`
- **稳定度**：稳定（引入自 `1.1.2`）
- **方法**：`register(CruiseSignals)`（`null` 忽略，空 `ownerId()` 抛 `IllegalArgumentException`，同 `ownerId()` 覆盖）、`unregister(String)`、`isRegistered()`、`get()`、`providers()`。

---

### `ChunkyRuntime`

- **包名**：`net.shiroha233.roadweaver.api.outgoing`
- **声明**：`public interface ChunkyRuntime`
- **稳定度**：稳定（引入自 `1.1.2`）
- **定位**：Chunky AutoGen 运行期状态与重载契约。

**方法全集**

| 方法签名 | 说明 |
| --- | --- |
| `String ownerId()` | 非空标识，固定为 `"chunky-autogen"` |
| `boolean hasActiveTasks()` | 预生成当前是否有活跃任务 |
| `boolean reloadSettings()` | 重新读取配置文件并返回是否执行了重载 |

- **生态实现方**：`plaincraft-chunky-autogen` 的 `ChunkyRuntimeProvider`。

---

### `ChunkyRuntimeRegistry`

- **包名**：`net.shiroha233.roadweaver.api.outgoing`
- **声明**：`public final class ChunkyRuntimeRegistry`
- **稳定度**：稳定（引入自 `1.1.2`）
- **方法**：`register(ChunkyRuntime)`（`null` 忽略，空 `ownerId()` 抛 `IllegalArgumentException`，同 `ownerId()` 覆盖）、`unregister(String)`、`isRegistered()`、`get()`、`providers()`。

---

### `LoadKind`

- **包名**：`net.shiroha233.roadweaver.api.outgoing`
- **声明**：`public enum LoadKind`
- **稳定度**：稳定（引入自 `1.1.2`）
- **定位**：负载信号类别与冲突裁决优先级。

| 枚举常量 | 优先级 `priority()` | 典型场景 |
| --- | :---: | --- |
| `TELEPORT` | `4` | 传送预热 / 传送门稳定（最高优先级） |
| `PREGENERATION` | `3` | 区块预生成（Chunky 预热 / 运行） |
| `CRUISE` | `2` | 高速移动 / 巡航 |
| `FOREGROUND` | `1` | 玩家前台交互 |
| `OTHER` | `0` | 其他负载源 |

---

### `RoadLoadSignals`

- **包名**：`net.shiroha233.roadweaver.api.outgoing`
- **声明**：`public interface RoadLoadSignals`
- **稳定度**：稳定（引入自 `1.1.2`）
- **定位**：各外部模组向 RoadWeaver、Streams 等消费方报告自身负载与资源退让建议的通用契约。
- **实现线程与性能要求**：所有方法均可能被**任意线程高频调用**（每秒多次），实现方**必须线程安全且绝不允许阻塞或执行磁盘 I/O**。

**常量与方法全集**

| 成员 | 默认返回值 | 说明 |
| --- | --- | --- |
| `String CONSUMER_ROAD = "road"` | 常量 | RoadWeaver 规划线程消费者 ID |
| `String CONSUMER_STREAMS = "streams"` | 常量 | Streams 采样线程消费者 ID |
| `String ownerId()` | 必需 | 唯一标识（如 `"chunky-autogen"`、`"chunky-teleport"`、`"hyperspeed"`、`"twilight-teleport"`） |
| `LoadKind kind()` | 必需 | 负载类型；同一模组若有语义不同的信号（如预生成与传送），应拆成不同 `ownerId` 分别注册 |
| `boolean busy()` | 必需 | 当前是否处于会抢占 CPU 的忙碌阶段 |
| `default boolean shouldPauseRoadCoordinator()` | `false` | 是否要求暂停道路规划协调器 |
| `default int recommendedRoadWorkerThreads(int currentThreads)` | `-1` | 建议给道路的 worker 线程上限（`-1` 表示无建议） |
| `default int recommendedRoadPlanningLanes(int pendingRegions, int readyAheadRegions, int currentLanes)` | `-1` | 建议给道路的规划 lane 数（`0` 为有效的暂停建议，`-1` 表示无建议） |
| `default int recommendedThreadsFor(String consumerId, int currentThreads)` | `CONSUMER_ROAD` 时转调 `recommendedRoadWorkerThreads`，否则 `-1` | 按消费者 ID 区分推荐线程上限（`>= 0` 为有效建议，`-1` 为无建议） |
| `default boolean shouldPauseAuxiliaryWorldgen()` | `false` | 是否要求暂停辅助世界生成 |
| `default boolean foregroundInteraction()` | `false` | 玩家是否正在进行前台交互（点击方块/使用物品/打开界面等） |
| `default boolean foregroundActivity()` | `foregroundInteraction()` | 玩家是否正在进行任何前台活动（移动或交互）；与 `foregroundInteraction()` 语义不同，不得合并 |
| `default boolean cpuProtection()` | `false` | 是否处于 CPU 保护降载模式 |

- **生态实现方**：`plaincraft-chunky-autogen`（`RoadWeaverLoadSignals` + `ChunkyTeleportLoadSignals`）、`plaincraft-hyperspeed-lod-cruise`（`RoadWeaverLoadSignals`）、`plaincraft-twilight-teleport-intent-filter`（`RoadWeaverLoadSignals`）。

---

### `RoadLoadSignalsRegistry`

- **包名**：`net.shiroha233.roadweaver.api.outgoing`
- **声明**：`public final class RoadLoadSignalsRegistry`
- **稳定度**：稳定（引入自 `1.1.2`）
- **定位**：多源 `RoadLoadSignals` 全局注册表、聚合快照生成与 `StreamsThreadControl` 命令通道托管点。

**公开方法**

| 方法签名 | 语义与异常边界 |
| --- | --- |
| `public static void register(RoadLoadSignals signals)` | `signals == null` 忽略；`ownerId()` 为空/空白抛 `IllegalArgumentException`；同 `ownerId()` 覆盖 |
| `public static void unregister(String ownerId)` | 移除对应 `ownerId` |
| `public static List<RoadLoadSignals> sources()` | 返回所有已注册源的只读快照 `List.copyOf(...)` |
| `public static RoadLoadSnapshot snapshot()` | 空表返回 `RoadLoadSnapshot.EMPTY`；对各源捕获 `RuntimeException \| LinkageError`，透传 `-1` 仅作诊断级近似聚合（注意：未聚合 `foregroundActivity()`） |
| `public static boolean isBusy(LoadKind kind)` | `kind == null` 返回 `false`；遍历捕获异常，任意同 `kind` 源 `busy()` 为 `true` 即返回 `true` |
| `public static String describeAll()` | 空表返回 `"none"`；否则输出如 `chunky-autogen[PREGENERATION,busy,threads=6]`，单源异常跳过 |
| `public static void registerStreamsThreadControl(StreamsThreadControl control)` | 写入 `volatile` 控制通道 |
| `public static StreamsThreadControl streamsThreadControl()` | 读取控制通道，未注册时返回 `null` |

> [!NOTE]
> 由于 `snapshot()` 向 `recommendedRoadWorkerThreads(-1)` 与 `recommendedRoadPlanningLanes(-1, -1, -1)` 传入 `-1`，生产环境的线程决策（如 `roadweaver-next` 的 `LoadSignalBridge.RuntimeSignals` 与 `streams-reflowing-src` 的 `StreamsRuntimeLoadPolicy`）会直接读取 `sources()` 并传入当前真实线程数/队列长度上下文，而非直接消费 `snapshot()`。

---

### `RoadLoadSnapshot`

- **包名**：`net.shiroha233.roadweaver.api.outgoing`
- **声明**：`public record RoadLoadSnapshot(boolean busy, LoadKind highestBusyKind, int recommendedWorkers, int recommendedLanes, boolean pauseRoadCoordinator, boolean pauseAuxiliaryWorldgen, boolean foregroundInteraction, boolean cpuProtection, List<String> sources)`
- **稳定度**：稳定（⚠️ 当前无已知下游模组实际消费；引入自 `1.1.2`）

| 成员 | 说明 |
| --- | --- |
| `public static final RoadLoadSnapshot EMPTY` | `(false, null, -1, -1, false, false, false, false, List.of())` |
| 公开规范构造器 | 对 `sources` 执行 `List.copyOf(sources)`，固定来源并返回只读列表；原列表后续修改与快照隔离 |
| `public boolean busy(LoadKind kind, List<RoadLoadSignals> all)` | 判定给定集合中是否存在 `kind` 匹配的忙碌源；单个提供方异常被跳过并继续检查其他来源 |

---

### `StreamsThreadControl`

- **包名**：`net.shiroha233.roadweaver.api.outgoing`
- **声明**：`public interface StreamsThreadControl`
- **稳定度**：稳定（引入自 `1.1.2`）
- **定位**：由 Streams 实现并注册到 `RoadLoadSignalsRegistry.registerStreamsThreadControl(...)` 的线程控制命令通道。

| 方法签名 | 说明 |
| --- | --- |
| `void setChunkySupplyThreads(int threads)` | 设置供 Chunky 使用的河流采样供应线程数；`<= 0` 表示交回 Streams 自行决定 |
| `void setChunkyExclusive(boolean exclusive)` | 进入（`true`）或退出（`false`）Chunky 独占期 |

---

### `WorldgenPreviewApi`

- **包名**：`net.shiroha233.roadweaver.api.outgoing`
- **声明**：`public final class WorldgenPreviewApi`
- **稳定度**：稳定（引入自 `1.2.0`）
- **定位**：按**当前世界句柄**隔离的只读世界生成远景查询契约与实际施工完工通知总线。禁止因查询而触发区块生成、读盘或启动规划。

**嵌套公开类型**

| 嵌套类型 | 精确签名与不变量 |
| --- | --- |
| `State` | `public enum State { UNAVAILABLE, EMPTY, READY }` |
| `Fidelity` | `public enum Fidelity { GEOMETRY, BLOCKS }` |
| `Run` | `public record Run(int localX, int localZ, int fromY, int toY, String blockState)`<br>约束：`0 <= localX <= 15`、`0 <= localZ <= 15`、`fromY < toY`、`blockState != null`；违例抛 `IllegalArgumentException` / `NullPointerException` |
| `Chunk` | `public record Chunk(State state, Fidelity fidelity, String revision, List<Run> runs)`<br>约束：全部字段非 `null`、`runs = List.copyOf(runs)`（不可变）；当 `state != State.READY` 时 `runs` 必须为空，否则抛 `IllegalArgumentException`。提供 `Chunk.unavailable()`（`UNAVAILABLE, BLOCKS, "", List.of()`） |
| `Provider` | `@FunctionalInterface public interface Provider { Chunk peek(Object world, int chunkX, int chunkZ); }`<br>`world` 必须为当前世界句柄；禁止按种子或显示名跨存档借用 |
| `Listener` | `@FunctionalInterface public interface Listener { void completed(Object world, int chunkX, int chunkZ); }`<br>仅实际施工完成后发布；接收方应合并同区块通知并在自身预算内刷新 |

**静态方法**

| 方法签名 | 说明与边界 |
| --- | --- |
| `public static void register(String id, Provider provider)` | 提供方在模组初始化时注册到进程结束；同实例可重复注册。`id` 或 `provider` 为 `null` 抛 `NullPointerException`；同标识的其他实例抛 `IllegalStateException("远景提供方重复：" + id)` 并保留原提供方 |
| `public static Chunk peek(String id, Object world, int chunkX, int chunkZ)` | 若 `id` 未注册返回 `Chunk.unavailable()`；否则返回 `Objects.requireNonNull(provider.peek(world, chunkX, chunkZ))`。⚠️ 未包裹 `try/catch`，提供方抛异常或 `id == null` 将直接传播 |
| `public static void addListener(Listener listener)` | 去重追加（`addIfAbsent(Objects.requireNonNull(listener))`） |
| `public static void removeListener(Listener listener)` | 移除监听器 |
| `public static void completed(Object world, int chunkX, int chunkZ)` | 逐一回调监听器，内部捕获 `RuntimeException \| LinkageError` 并通过 `System.Logger` 记录 WARNING，不会撤销或中断实际施工 |

- **生态提供方**：`"rivers"`（`RiverPreviewProvider` / `GEOMETRY`）、`"great_wall"`（`WallPreviewProvider` / `BLOCKS`）、`"roads"`（`RoadPreviewProvider` / `GEOMETRY`）、`"huge_trees"`（`TreePreviewBridge` / `BLOCKS`）。每次查询按传入世界句柄选择当前缓存，世界切换继续保留提供方。2026-12-22 检查工作区生产源码暂未发现查询消费方。

---

### `RoadOverlayApi`

- **包名**：`net.shiroha233.roadweaver.api.outgoing`
- **声明**：`public final class RoadOverlayApi`
- **稳定度**：稳定（引入自 `1.3.0`）
- **定位**：三维道路中心线只读地图契约，保留真实施工三维坐标（含高度 `y`）、桥隧类别、视口顶点预算与服务端权限校验。查询不得加载存档或区块。

**嵌套公开类型**

| 嵌套类型 | 精确签名与不变量 |
| --- | --- |
| `State` | `public enum State { UNAVAILABLE, EMPTY, READY }` |
| `Kind` | `public enum Kind { ROAD, BRIDGE, TUNNEL, CROSSING }` |
| `Point` | `public record Point(int x, int y, int z)` |
| `Line` | `public record Line(Kind kind, List<Point> points)`<br>约束：`kind != null`、`points = List.copyOf(points)`（不可变） |
| `Snapshot` | `public record Snapshot(State state, long revision, boolean truncated, List<Line> lines)`<br>约束：`state != null`、`lines = List.copyOf(lines)`（不可变）。提供 `Snapshot.unavailable()`（`UNAVAILABLE, 0, false, List.of()`） |
| `Provider` | `@FunctionalInterface public interface Provider { Snapshot peek(Object world, int minX, int minZ, int maxX, int maxZ, int maxVertices); }` |

**静态方法**

| 方法签名 | 说明与边界 |
| --- | --- |
| `public static synchronized void register(Provider next, Predicate<Object> mayView)` | 提供方在模组初始化时注册到进程结束；`next` 与 `mayView` 非 `null`。其他 `Provider` 实例抛 `IllegalStateException("道路地图提供方重复注册")`；同一实例可更新权限谓词；冲突或无效注册保留原配置 |
| `public static boolean isAllowed(Object serverPlayer)` | 未注册返回 `false`；否则返回 `permission.test(serverPlayer)`。默认初始 `permission` 恒返回 `false`（安全关闭） |
| `public static Snapshot peek(Object world, int minX, int minZ, int maxX, int maxZ, int maxVertices)` | 若 `maxVertices < 2` 抛 `IllegalArgumentException("地图预算必须容纳一条线段")`；未注册提供方返回 `Snapshot.unavailable()`；已注册时调用 `provider.peek(...)`。⚠️ 未包裹 `try/catch` |

- **生态提供方**：`roadweaver-next` 的 `RoadOverlayProvider`（复用 `MapAccessService.canOpenMap(ServerPlayer)`），通过传入的世界句柄查询当前道路快照。2026-12-22 检查工作区生产源码暂未发现查询或权限消费方。
