# 世界生成联动与启动时序

在云游四海整合生态中，河流、长城、道路、巨树与区块预生成共享同一套开局与运行期地形空间。本页说明 `roadweaver_api` 如何协调它们的启动顺序与运行期空间/性能边界。

---

## 1. 开局严格串行预热链路

```mermaid
sequenceDiagram
    autonumber
    participant S as "Streams Reflowing"
    participant R as "RiverReadinessApi (roadweaver_api)"
    participant G as "PlainCraft Great Wall"
    participant GR as "GreatWallReadinessRegistry"
    participant W as "RoadWeaver Remastered"

    Note over S,W: 模组初始化阶段（onInitialize 顺序不保证）
    G->>R: RiverReadinessApi.addListener(...)
    G->>GR: GreatWallReadinessRegistry.register("great-wall")
    W->>W: RoadWeaverApi.installBackend(ApiBackendImpl)

    Note over S,W: 世界启动 / 预热阶段（严格串行）
    S->>S: 预热出生点周边河流板块
    S->>R: RiverReadinessBroadcast.publishReady("streams")
    R->>G: onRiversReady("streams")
    G->>G: 基于已就绪河流开始长城结构预热

    loop RoadWeaver 轮询门控 (GreatWallPrewarmCompat)
        W->>GR: isReady() / isStartupCommitted() / isTerminalFailure() / progressSignature()
    end

    G-->>GR: isReady() == true
    W->>W: 释放长城闸门，进入道路初始规划与生成
    W-->>S: PlanningLifecycleListener.onInitialGenerationStart / End

    Note over S,R: 服务器停止（stopServer）
    S->>R: RiverReadinessBroadcast.reset()
```

### 为什么需要两段独立闸门？
1. **Streams → Great Wall（`RiverReadinessApi`）**：长城必须在河流板块采样完成之后再布置城墙与桥梁衔接点，否则城墙会被铺在尚未成型的水面之上。
2. **Great Wall → RoadWeaver（`GreatWallReadinessApi`）**。道路等待长城全部启动计划持久化、完整保护发布及严格就绪，然后开始规划。`isStartupCommitted()` 对同一个提供方核对提交、就绪及非终态失败，明确成立后消费方可以省去重复五秒宽限。旧提供方默认返回 `false`。`GreatWallPrewarmCompat` 通过无时钟的 `progressSignature()` 判断实际进展，通过 `isTerminalFailure()` 识别终态失败。道路在长城建筑及群系停铺范围保留缺口，当前产品范围不做门洞协商。

---

## 2. 区块预生成与规划协调（Chunky × RoadWeaver × Streams）

AutoGen 0.7.50 的长城和巨构选区会探测 [CorridorPlanning](../api/reference.md#corridorplanning)。支持时，区域排队前按实际区块清单预热河网，区域检查后、独占派发前复核两侧村庄。圆形选区使用原有区域流程。

在区块批量预生成（`plaincraft-chunky-autogen`）运行期间，`PlanningReadinessApi` 与 `RoadLoadSignals` / `StreamsThreadControl` 共同完成「先让道路规划完，再开足马力生成区块」的双向让路：

1. **选区排队与预检**：`ChunkyRoadAwareCoordinator` 拦截主世界 Chunky 选区，按 `PlanningReadinessApi.REGION_CHUNKS`（`32` 区块）调用 `PlanningReadinessApi.requestRegion(level, rx, rz)` 排队等待 RoadWeaver 就绪，并通过 `setChunkyPreflightActive(true)` 通知道路侧进入预检配合状态。
2. **就绪放行与独占期**：目标区域进入 `ReadinessState.READY`（或 `UNKNOWN` 不阻塞）后，协调器调用 `markRegionDispatched(...)` 并通过 `setChunkyExclusiveActive(true)` 通知道路让路；同时通过 `RoadLoadSignals` 压低道路与 Streams 的并发线程或触发 `StreamsThreadControl.setChunkyExclusive(true)`。
3. **昼夜时间冻结**：`ChunkyTimeFreeze` 每 10 tick 轮询 `ChunkyRuntimeApi.hasActiveTasks()`，在预生成任务活跃期间临时暂停 `doDaylightCycle`，任务结束后归还。

---

## 3. 巨树避让与道路施工事务（Tan's Huge Trees × RoadWeaver）

```mermaid
flowchart LR
    T["Tan's Huge Trees 放置前"] -->|"StructureReservationApi.reserve(level, template, pos, rotMirror, fallenDir)"| R["RoadWeaver 占地预留表"]
    R -->|"规划/避让判定"| P["RoadWeaver 路径与施工"]
    P -->|"区块事务结案 (settled)"| F["releaseChunk(level, chunk)"]
```

- `tanshugetrees` 中的 `PlainCraftRoadReservation` 传入**模板路径**（`structureId`）、树心坐标 `center`、旋转镜像 `rotationMirrored` 与倒伏方向 `fallenDirection`。
- 只有后端实际发布非空占地保护时，`reserve(...)` 才返回 `true`，消费方可以明确记录正向接线日志，避免早年反射静默失效导致的「道路穿巨树」。
- 道路在 `RoadChunkConstruction.release()` 中仅当整个区块施工事务真正结案（`settled == true`）后才释放对应区块预留；若遇到延后（`Deferred`）或写回失败，则保留保护等待重试。

---

## 4. 只读远景与三维道路地图（`WorldgenPreviewApi` & `RoadOverlayApi`）

### 只读远景四提供方
`WorldgenPreviewApi` 在 `1.2.0` 中将四类世界生成源统一到一个只读快照模型下，均遵守「**不触发规划、不加载区块、不读盘、按当前世界句柄隔离**」铁律：

| 注册 ID | 提供方类 | 保真度 (`Fidelity`) | 内容与完工通知说明 |
| --- | --- | --- | --- |
| `"rivers"` | `RiverPreviewProvider` (`streams-reflowing-src`) | `GEOMETRY` | 河床（沙砾）与水面几何列 |
| `"great_wall"` | `WallPreviewProvider` (`plaincraft-great-wall`) | `BLOCKS` | 冻结的施工体素计划（过滤 `KEEP`）；实际写入后触发 `completed` |
| `"roads"` | `RoadPreviewProvider` (`roadweaver-next`) | `GEOMETRY` | 缓存路面/快照几何（跳过保护缺口与复用段）；区块事务有实际落块后触发 `completed` |
| `"huge_trees"` | `TreePreviewBridge` (`tanshugetrees`) | `BLOCKS` | 仅收集真实施工中实际写入的方块；写入完成后触发 `completed` |

### 三维道路地图（`1.3.0`）
- `RoadOverlayProvider`（`roadweaver-next`）在 `RoadOverlayApi` 上注册中心线视图（区分 `ROAD` / `BRIDGE` / `TUNNEL` / `CROSSING`）并绑定 `MapAccessService.canOpenMap(serverPlayer)` 权限判据。
- 地图消费方先通过 `RoadOverlayApi.isAllowed(player)` 校验服务端权限，再按视口矩形与顶点预算（`maxVertices >= 2`）调用 `RoadOverlayApi.peek(...)`，若遇到 `truncated() == true` 说明触发了预算截断。
