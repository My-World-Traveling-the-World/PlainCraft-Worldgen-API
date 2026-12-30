# 更新日志 · PlainCraft Worldgen API

本文件记录 `PlainCraft Worldgen API`（Mod ID：`roadweaver_api`）各发布版本的契约变更与发行说明。

---

## 1.4.0 · 2026-12-30

新增可选接口 `CorridorPlanning`，让 Chunky 使用实际区块清单请求河网预热和沿线村庄补接。调用方通过 `RoadWeaverApi.backend() instanceof CorridorPlanning` 判断支持情况。现有 `RoadWeaverBackend` 实现可以沿用原有区域预检。

## 1.3.0 维护修订 · 2026-12-22

- 负载快照公开构造器固定来源列表，外部修改原列表与已发布快照隔离。
- 补齐提供方注册生命周期、冲突保留、世界隔离、权限刷新及异常边界的行为回归，预览契约按实际成功断言输出 36 个校验点。
- 修正就绪枚举的五态说明，统一完整离线验证入口及维护中模组的接口消费记录。
- 公开调用签名及产品版本保持兼容。远端历史版本标签的核验结果见维护文档。

---

## [1.3.0] · 2026-11-25

### 新增
- 新增 `net.shiroha233.roadweaver.api.outgoing.RoadOverlayApi` 独立三维道路地图只读契约：
  - 支持 `State`（`UNAVAILABLE` / `EMPTY` / `READY`）与 `Kind`（`ROAD` / `BRIDGE` / `TUNNEL` / `CROSSING`）。
  - 保留施工三维坐标 `Point(x, y, z)`、不可变折线 `Line` 与不可变快照 `Snapshot`。
  - 支持视口范围 `[minX, minZ, maxX, maxZ]`、单次输出顶点预算 `maxVertices`（最小为 `2`）及 `truncated` 截断标记。
  - 新增 `isAllowed(Object serverPlayer)` 权限判断入口，供地图适配复用服务端道路地图权限。
- 扩充 `WorldgenPreviewContractTest` 至 11 项离线契约检查，覆盖 `RoadOverlayApi` 未就绪语义、折线冻结、预算截断标记、世界隔离与权限隔离。

### 边界
- 查询只读当前世界已发布快照，不触发读盘、区块加载、精采或规划；联机网络同步仍需消费方自行实现。

---

## [1.2.0] · 2026-11-25

### 新增
- 新增 `net.shiroha233.roadweaver.api.outgoing.WorldgenPreviewApi` 按世界句柄隔离的只读远景查询契约：
  - 区分 `UNAVAILABLE`、`EMPTY`、`READY` 三态，以及 `GEOMETRY` / `BLOCKS` 两种保真度。
  - 约束 `Run(localX, localZ, fromY, toY, blockState)` 在区块水平范围内且高度区间非空；`Chunk` 对 `runs` 做不可变复制，且非 `READY` 状态禁止携带体素。
  - 提供 `Listener`、`addListener`、`removeListener` 与 `completed(world, chunkX, chunkZ)` 施工完工通知，异常监听不会影响实际施工。
- 新增 `WorldgenPreviewContractTest`（6 项离线契约断言）。

### 兼容性
- 保持 `roadweaver_api` Mod ID、既有包名与接口二进制兼容；不修改任何下游存档格式。

---

## [1.1.2] · 2026-11-23

### 变更
- 将原内置于道路工程的 `api` 与 `api-fabric` 迁出为独立仓库 `PlainCraft-Worldgen-API`，集中维护预热就绪、生命周期、负载信号与结构预留契约。
- 输出稳定无版本号本地契约构建件：`roadweaver-api-contract-named.jar`、`roadweaver-api-fabric-devmod.jar` 与 `roadweaver-api-intermediary.jar`。
- 增加 `:api-fabric:verifyStandaloneApi` 校验任务，确保独立前置包零 `entrypoints`、零 `mixins`、零嵌套 `jars`、类集完整且不混入内容模组依赖。
- 保留 `roadweaver_api` Mod ID 与 `net.shiroha233.roadweaver.api.*` 公开包名。

---

## 1.1.1 · 独立仓库建立前

- 由 RoadWeaver Remastered 内嵌维护的独立 API 基线版本；旧版记录见 [RoadWeaver API v1.1.1 标签](https://github.com/My-World-Traveling-the-World/Roadweaver-Remastered/tree/api-v1.1.1)。

[1.3.0]: https://github.com/My-World-Traveling-the-World/PlainCraft-Worldgen-API/commits/main
[1.2.0]: https://github.com/My-World-Traveling-the-World/PlainCraft-Worldgen-API/commits/main
[1.1.2]: https://github.com/My-World-Traveling-the-World/PlainCraft-Worldgen-API/releases/tag/v1.1.2
