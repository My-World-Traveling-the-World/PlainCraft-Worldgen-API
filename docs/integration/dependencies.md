# 模组依赖与版本边界

本页汇总生态内各下游模组对 `roadweaver_api` 的实际依赖声明、契约 JAR 消费方式、注册标识约定及当前未消费类型说明。

---

## 1. 下游 `fabric.mod.json` 与 Gradle 消费方式矩阵

| 模组仓库 | `fabric.mod.json` 中的 `roadweaver_api` | Gradle 引入的契约件 | 备注 |
| --- | --- | --- | --- |
| `roadweaver-next` | `>=1.3.0` | `named` (`compileOnly` / `testImplementation`)<br>`devmod` (`modLocalRuntime`)<br>`intermediary`（打包校验参考） | 道路实现方；通过 `separate-road-api.gradle` 校验自身打出的发行包中不包含内嵌 `roadweaver_api` |
| `streams-reflowing-src` | `>=1.2.0` | `named` (`compileOnly`)<br>`devmod` (`modLocalRuntime`) | 河流预热、线程控制与 `"rivers"` 远景 |
| `plaincraft-great-wall` | `>=1.2.0` | `named` (`compileOnly`)<br>`devmod` (`modLocalRuntime`)<br>`intermediary`（`smoke-tests.gradle`） | 长城就绪、河流订阅与 `"great_wall"` 远景 |
| `tanshugetrees` | `>=1.2.0` | `intermediary` (`compileOnly` / `testImplementation` / `modLocalRuntime`) | 源码基于 intermediary 映射（`class_3218` / `class_2338`），因此消费 intermediary 契约 |
| `plaincraft-chunky-autogen` | `>=1` | `named` (`compileOnly`) | 运行期由玩家安装的 `plaincraft-worldgen-api` 满足强依赖 |
| `plaincraft-hyperspeed-lod-cruise` | `>=1` | `named` (`compileOnly`) | 提供 `CruiseSignals` 与 `RoadLoadSignals` |
| `plaincraft-twilight-teleport-intent-filter` | `>=1` | `named` (`compileOnly`)<br>`devmod` (`modLocalRuntime`) | 提供传送期 `RoadLoadSignals` |
| `plaincraft-autotune` | *未在 `depends` 中声明* | `named` (`compileOnly`) | 仅在 `preLaunch` 调 `ChunkyRuntimeApi.reloadSettings()`，刻意不硬性要求加载 `roadweaver_api` |

---

## 2. 注册 ID（`ownerId` / `providerId` / `previewId`）约定

为保证诊断日志可读性与旧身份精确查询兼容，生态内已约定以下稳定标识，请勿随意改动：

| 注册表 / 总线 | 约定 ID | 注册方 | 说明 |
| --- | --- | --- | --- |
| `RiverReadinessBroadcast` | `"streams"` (`PROVIDER_STREAMS`) | `streams-reflowing-src` | 河流就绪提供方 ID |
| `GreatWallReadinessRegistry` | `"great-wall"` | `plaincraft-great-wall` | 长城就绪提供方 ID |
| `CruiseSignalsRegistry` | `"hyperspeed"` | `plaincraft-hyperspeed-lod-cruise` | 超速巡航信号 ID |
| `ChunkyRuntimeRegistry` | `"chunky-autogen"` | `plaincraft-chunky-autogen` | Chunky 运行态提供方 ID |
| `RoadLoadSignalsRegistry` | `"chunky-autogen"` | `plaincraft-chunky-autogen` | 区块预生成负载（`PREGENERATION`）；`LoadSignalBridge` 旧身份匹配依赖此 ID |
| `RoadLoadSignalsRegistry` | `"chunky-teleport"` | `plaincraft-chunky-autogen` | Chunky 传送准入暂停信号（`TELEPORT`） |
| `RoadLoadSignalsRegistry` | `"hyperspeed"` | `plaincraft-hyperspeed-lod-cruise` | 巡航负载（`CRUISE`）；`LoadSignalBridge` 旧身份匹配依赖此 ID |
| `RoadLoadSignalsRegistry` | `"twilight-teleport"` | `plaincraft-twilight-teleport-intent-filter` | 传送预热负载（`TELEPORT`） |
| `WorldgenPreviewApi` | `"rivers"` | `streams-reflowing-src` | 河床/水面预览（`GEOMETRY`） |
| `WorldgenPreviewApi` | `"great_wall"` | `plaincraft-great-wall` | 长城施工体素预览（`BLOCKS`） |
| `WorldgenPreviewApi` | `"roads"` | `roadweaver-next` | 道路路面几何预览（`GEOMETRY`） |
| `WorldgenPreviewApi` | `"huge_trees"` | `tanshugetrees` | 已确认落块巨树预览（`BLOCKS`） |

---

## 3. 未消费类型与状态边界说明

- **`RoadLoadSnapshot`（当前未被下游模组消费）**：经核验各兄弟模组源码，目前没有消费方调用 `RoadLoadSignalsRegistry.snapshot()` 或直接持有 `RoadLoadSnapshot`。`roadweaver-next` 的 `LoadSignalBridge`（含 `RuntimeSignals`）与 `streams-reflowing-src` 的 `StreamsRuntimeLoadPolicy` 均直接遍历 `RoadLoadSignalsRegistry.sources()`，以便传入真实的当前线程数与队列长度。
- **`ReadinessState.BLOCKED`（当前不会被后端产出）**：在 `roadweaver-next` 的 `ApiBackendImpl.mapState` 中，仅 `"READY"` → `READY`、`"QUEUED"` / `"UNPLANNED"` → `NOT_STARTED`、`"PLANNING"` → `IN_PROGRESS`；其余状态（含 `"FAILED"`）均映射为 `UNKNOWN`（按「不阻塞」处理），防止单条路规划失败永久卡死整个区域的预生成流程。因此消费方虽然可以在分支中兼容 `shouldWait()`，但当前生态中不会实际收到 `ReadinessState.BLOCKED`。
