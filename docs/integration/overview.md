# 生态集成总览

**PlainCraft Worldgen API**（`roadweaver_api`）作为云游四海（PlainCraft）世界生成与性能调度模组群的中枢契约层，将所有跨模组协作收敛为两类清晰路径：

1. **后端门面路径（`RoadWeaverApi` / `RoadWeaverBackend`）**：处理与 RoadWeaver 强绑定的状态与操作（结构预留、区域就绪协调、道路规划生命周期与路网端点）。
2. **独立静态总线与注册表路径（`api.incoming` / `api.outgoing`）**：处理不必经过 RoadWeaver 后端的跨模组协调（河流就绪、长城就绪、巡航档位、Chunky 运行态、多源负载信号、远景快照与三维地图叠加层）。

---

## 全生态提供方 / 消费方接线矩阵

下表基于各生态仓库源码核验整理，反映当前实际接线关系：

| 仓库 / 模组 | 扮演角色 | 提供的契约 / 实现 | 消费的契约 / 接口 |
| --- | --- | --- | --- |
| **RoadWeaver Remastered** (`roadweaver-next`) | 核心后端与道路提供方 | `RoadWeaverBackend` (`ApiBackendImpl`)<br>`WorldgenPreviewApi` (`"roads"`)<br>`RoadOverlayApi` (`RoadOverlayProvider`)<br>触发 `WorldgenPreviewApi.completed` | `GreatWallReadinessApi`<br>`RoadLoadSignalsRegistry.sources()`<br>`StreamsThreadControl`<br>`RoadNetworkApi`（内部网络包调用） |
| **Streams Reflowing** (`streams-reflowing-src`) | 河流预热与水文提供方 | `RiverReadinessBroadcast` (`"streams"`)<br>`StreamsThreadControl`<br>`WorldgenPreviewApi` (`"rivers"`) | `PlanningLifecycleApi`（初始生成开始/结束）<br>`RoadLoadSignalsRegistry`（`CONSUMER_STREAMS`、`PREGENERATION`、`cpuProtection`、`foreground*`） |
| **PlainCraft Great Wall** (`plaincraft-great-wall`) | 长城结构预热提供方 | `GreatWallReadiness` (`"great-wall"`)<br>`WorldgenPreviewApi` (`"great_wall"`)<br>触发 `WorldgenPreviewApi.completed` | `RiverReadinessApi`（订阅河流就绪） |
| **PlainCraft Chunky AutoGen** (`plaincraft-chunky-autogen`) | 区块预生成调度中心 | `ChunkyRuntime` (`"chunky-autogen"`)<br>`RoadLoadSignals` (`"chunky-autogen"`, `PREGENERATION`)<br>`RoadLoadSignals` (`"chunky-teleport"`, `TELEPORT`) | `RoadWeaverApi.isAvailable()`<br>`PlanningReadinessApi`（区域协调与让路）<br>`ChunkyRuntimeApi`（内部时间冻结模块）<br>`CruiseSignalsApi`（巡航期 Sodium 线程限流） |
| **PlainCraft HyperSpeed LOD Cruise** (`plaincraft-hyperspeed-lod-cruise`) | 高速飞行巡航档位提供方 | `CruiseSignals` (`"hyperspeed"`)<br>`RoadLoadSignals` (`"hyperspeed"`, `CRUISE`) | — |
| **PlainCraft Twilight Teleport Intent Filter** | 传送预热负载提供方 | `RoadLoadSignals` (`"twilight-teleport"`, `TELEPORT`) | — |
| **PlainCraft AutoTune** (`plaincraft-autotune`) | 启动期自适应调参 | — | `ChunkyRuntimeApi.reloadSettings()`（`preLaunch` 写入配置后触发热重载） |
| **Tan's Huge Trees** (`tanshugetrees`) | 巨树生成提供方 | `WorldgenPreviewApi` (`"huge_trees"`)<br>触发 `WorldgenPreviewApi.completed` | `StructureReservationApi.reserve(...)`（放置前向道路登记占地避让） |
| **三维道路地图适配**（如 Diorama 适配） | 地图消费方 | — | `RoadOverlayApi.peek(...)` & `isAllowed(...)` |

> [!NOTE]
> - 聚合记录 `RoadLoadSnapshot`（由 `RoadLoadSignalsRegistry.snapshot()` 生成）目前**未被任何兄弟模组消费**，各消费方均直接读取 `RoadLoadSignalsRegistry.sources()` 以传递实时上下文参数。
> - `ReadinessState.BLOCKED` 枚举值目前**不会被 RoadWeaver 后端产出**（`ApiBackendImpl.mapState` 将失败态映射为 `UNKNOWN` 以防阻塞预生成）。
> - `plaincraft-c2me-runtime-qos` 目前仍通过反射探测 `PlayerChunkPriorityGuard.isForegroundActivityActive()`，尚未切换至 `RoadLoadSignalsRegistry`。

---

## 运行期多源负载仲裁逻辑

当多个模组同时向 `RoadLoadSignalsRegistry` 注册负载信号时：

- **同一模组多语义拆源**：例如 `plaincraft-chunky-autogen` 同时注册 `"chunky-autogen"`（`LoadKind.PREGENERATION`，优先级 `3`）与 `"chunky-teleport"`（`LoadKind.TELEPORT`，优先级 `4`），避免高优传送期被普通预生成档位覆盖。
- **保护类布尔信号按「或」合并**：`RoadWeaver` 侧 `LoadSignalBridge.RuntimeSignals` 对 `shouldPauseAuxiliaryWorldgen`、`shouldPauseRoadCoordinator`、`foregroundInteraction`、`cpuProtection` 任一源返回 `true` 即生效。
- **线程/Lane 上限建议按「最小非负值」合并**：多个调度器各自给出上限建议时取最小值（`>= 0` 生效，`< 0` 表示放弃投票；`0` 为有效的 Lane 暂停指令）。
- **按消费者分派推荐算法**：`recommendedThreadsFor(CONSUMER_ROAD, n)` 与 `recommendedThreadsFor(CONSUMER_STREAMS, n)` 让同一个提供方（`chunky-autogen`）分别为道路与河流返回各自的自适应线程上限。
