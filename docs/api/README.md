# API 包总览与发现机制

**PlainCraft Worldgen API**（`API_VERSION = 1`）共有 **28 个顶层公开类型**，分布于 `net.shiroha233.roadweaver.api` 及其两个子包 `.incoming` 和 `.outgoing`。

---

## 为什么契约必须与实现物理分离

早期部分跨模组能力曾通过内嵌 `api.interop` 或 `Class.forName` 反射实现：当被探测模组重构内部类名或方法签名时，调用方往往捕获 `Throwable` 后静默降级，导致测试依然通过但运行期联动无声失效（如道路穿过巨树、巡航期间未能降载、长城与道路同时抢跑）。

将契约独立迁出至 `plaincraft-worldgen-api` 后，形成三层硬边界：

1. **编译期强绑定**：接口或签名变更会立即导致消费方与提供方的 `compileJava` 失败。
2. **零内部依赖**：`:api` 模块严禁 `import` 任何非 `api` 内部包或内容模组类。
3. **加载期依赖门禁**：消费方在 `fabric.mod.json` 声明 `depends: { "roadweaver_api": ">=..." }`，缺失前置在加载期即报错，而非运行期 `NoClassDefFoundError`。

---

## 三包职责划分

| 包名 | 顶层类型数 | 设计定位 |
| --- | :---: | --- |
| `net.shiroha233.roadweaver.api` | 3 | 核心服务定位门面 `RoadWeaverApi`、仅由道路本体实现的 `RoadWeaverBackend` SPI、路网操作门面 `RoadNetworkApi` |
| `net.shiroha233.roadweaver.api.incoming` | 11 | 消费方调用入口：结构预留、规划生命周期、区域规划就绪度、走廊预检、河流就绪订阅、长城/巡航/Chunky 状态查询 |
| `net.shiroha233.roadweaver.api.outgoing` | 14 | 提供方接口与独立内存注册表：负载信号聚合、线程控制命令通道、只读远景 `WorldgenPreviewApi`、三维道路地图 `RoadOverlayApi` |

---

## 服务发现与注册机制

本库不依赖 Fabric `entrypoints`，也不使用 `ServiceLoader`；所有组件发现均在模组初始化期间通过两类**静态内存载体**完成：

### 1. 道路后端服务定位（`RoadWeaverApi` + `RoadWeaverBackend`）
- **适用范围**：`RoadNetworkApi`、`StructureReservationApi`、`PlanningReadinessApi`、`PlanningLifecycleApi`。
- **注入方式**：RoadWeaver 在其 Fabric `ModInitializer.onInitialize()` 早期调用 `RoadWeaverApi.installBackend(ApiBackendImpl.INSTANCE)`，将单例写入 `volatile RoadWeaverBackend backend`。
- **早注册缓冲**：Fabric 的 `depends` 只保证 `roadweaver_api` 先加载，不保证 RoadWeaver 的 `onInitialize` 早于其他消费方执行。因此 `PlanningLifecycleApi` 在 `backend == null` 时会将监听器暂存在受锁保护的队列中，待 `installBackend` 时通过 `flushPending` 补注册。

### 2. 独立于道路后端的内存注册表 / 总线（不经过 `RoadWeaverBackend`）
- **适用范围**：
  - `RiverReadinessApi` / `RiverReadinessBroadcast`（`CopyOnWriteArrayList` + `volatile String readyProviderId`）
  - `GreatWallReadinessRegistry`（`ConcurrentHashMap<String, GreatWallReadiness>`）
  - `CruiseSignalsRegistry`（`ConcurrentHashMap<String, CruiseSignals>`）
  - `ChunkyRuntimeRegistry`（`ConcurrentHashMap<String, ChunkyRuntime>`）
  - `RoadLoadSignalsRegistry`（`ConcurrentHashMap<String, RoadLoadSignals>` + `volatile StreamsThreadControl`）
  - `WorldgenPreviewApi`（`ConcurrentHashMap<String, Provider>` + `CopyOnWriteArrayList<Listener>`）
  - `RoadOverlayApi`（`volatile Provider` + `volatile Predicate<Object> permission`）
- **优势**：提供方（如河流、长城、Chunky、超速巡航、巨树）与消费方无需安装 RoadWeaver 本体即可完成绑定与通信；且提供方在各自初始化时直接注册，不存在「后端尚未注入」的中间态。

---

## 线程模型与异常保证总览

不同类别的接口在线程安全与异常捕获上有所区分，接入时需注意边界：

| 类别 | 线程调用上下文 | 异常捕获保证 |
| --- | --- | --- |
| `RoadNetworkApi` / `StructureReservationApi` / `PlanningReadinessApi` | 服务端线程或异步规划调度线程（`RoadNetworkApi` 写操作在 `RoadWeaverBackend` 侧切回服务端线程） | 门面捕获 `RuntimeException \| LinkageError`，后端缺失或异常时安全降级 |
| `PlanningLifecycleApi` / `RiverReadinessApi` | `addListener` / `removeListener` 可在初始化期任意线程调用；回调在服务端或广播触发线程执行 | 队列操作线程安全；`RiverReadinessApi` 派发捕获 `RuntimeException \| LinkageError`；`PlanningLifecycleListener` 回调异常由后端实现捕获记录 |
| `ChunkyRuntimeApi` / `CruiseSignalsApi` / `GreatWallReadinessApi` | 任意工作线程、服务端 tick 或渲染相关轮询线程（实现方不得阻塞，除 `awaitReady` 外） | 业务查询和 `describe()` 均捕获 `RuntimeException \| LinkageError`，提供方异常降级为保守默认值或失败类型占位 |
| `RoadLoadSignalsRegistry` / `RoadLoadSnapshot` | 任意工作线程高频调用（实现方必须无锁、无阻塞、无磁盘 I/O） | `snapshot()`、`isBusy()`、`describeAll()` 和快照的按类查询均对单源捕获 `RuntimeException \| LinkageError` 跳过坏源 |
| `WorldgenPreviewApi` | 远景线程 / 服务端区块线程（按世界句柄隔离，禁止跨世界借用） | `completed()` 捕获监听器 `RuntimeException \| LinkageError` 并打日志；⚠️ `peek()` 未捕获提供方异常 |
| `RoadOverlayApi` | 客户端/服务端地图读取线程（不得触发读盘或区块加载） | ⚠️ `peek()` 与 `isAllowed()` 未捕获提供方或权限谓词异常 |

更多异常边界细节见 [已知问题与契约限制](../maintenance/known-issues.md)。

`RoadLoadSignals.foregroundActivity()` 与 `foregroundInteraction()` 继续保持独立语义。为保持 `RoadLoadSnapshot` 的公开记录构造器 ABI，聚合快照不新增字段，调用方需要从 `sources()` 读取前台活动维度。
