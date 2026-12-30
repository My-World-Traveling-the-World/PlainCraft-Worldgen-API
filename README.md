<div align="center">

# 🔌 云游四海 · 公共世界生成 API

### PlainCraft Worldgen API

专为 Minecraft 1.21.1 Fabric 世界生成与性能调度生态设计的**纯契约、零实现前置库**。

[![Version](https://img.shields.io/badge/Version-1.4.0-2ea44f?style=flat-square)](CHANGELOG.md)
[![Minecraft](https://img.shields.io/badge/Minecraft-1.21.1-62b47a?style=flat-square)](https://minecraft.net)
[![Fabric Loader](https://img.shields.io/badge/Fabric%20Loader-%3E%3D0.16.10-dbd0b4?style=flat-square)](https://fabricmc.net)
[![Java](https://img.shields.io/badge/Java-21-orange?style=flat-square)](https://adoptium.net)
[![License](https://img.shields.io/badge/License-MIT-blue?style=flat-square)](LICENSE)
[![GitHub Stars](https://img.shields.io/github/stars/My-World-Traveling-the-World/PlainCraft-Worldgen-API?style=flat-square)](https://github.com/My-World-Traveling-the-World/PlainCraft-Worldgen-API/stargazers)
[![GitHub Issues](https://img.shields.io/github/issues/My-World-Traveling-the-World/PlainCraft-Worldgen-API?style=flat-square)](https://github.com/My-World-Traveling-the-World/PlainCraft-Worldgen-API/issues)
[![Release Workflow](https://img.shields.io/github/actions/workflow/status/My-World-Traveling-the-World/PlainCraft-Worldgen-API/release-api.yml?style=flat-square&label=Release)](https://github.com/My-World-Traveling-the-World/PlainCraft-Worldgen-API/actions/workflows/release-api.yml)

[接口总览](#接口总览) · [快速接入](#快速接入) · [生态联动](#生态联动) · [API 文档](docs/README.md) · [已知问题](docs/maintenance/known-issues.md)

</div>

---

## 概述

**PlainCraft Worldgen API**（Mod ID：`roadweaver_api`）是 **云游四海（PlainCraft）** 生态中道路、长城、河流、区块预生成、巨树避让与三维远景/地图展示模组的共用前置库。

它将原本分散在各模组之间的 `Class.forName` 反射探测与 `@Pseudo @Mixin` 注入，收口为编译期强类型、物理隔离的 Java 契约：

- **纯契约、零实现**：仅包含接口、枚举、常量、记录（`record`）、只读快照与内存注册表，自身**不生成任何地形、建筑或道路**。
- **零侵入打包**：`fabric.mod.json` 中无 `entrypoints`、无 `mixins`、无内嵌 `jars`，仅声明 `fabricloader >=0.16.10`、`minecraft ~1.21.1` 与 `java >=21`。
- **物理边界守护**：`:api` 模块严禁引用 `net.shiroha233.roadweaver` 下任何非 `api` 实现包，并由 `:api-fabric:verifyStandaloneApi` 在每次构建时校验 JAR 类集合与元数据纯净度。
- **缺失安全降级**：无论玩家仅安装生态中的单个玩法模组，还是全套合装，只需安装一份 `plaincraft-worldgen-api`；后端或对端提供方缺失时，门面查询按约定降级（`false` / `-1` / `null` / `ReadinessState.UNKNOWN` / `UNAVAILABLE`）。

---

## 生态定位与严格串行启动链路

在 PlainCraft 世界生成体系中，河流板块采样、长城结构预热与道路网络规划存在严格的空间与时间依赖，同时在运行期需要与区块预生成、超速巡航、传送预热及巨树放置协同调度：

```mermaid
flowchart LR
    subgraph Startup["开局严格串行预热链路"]
        direction LR
        S["Streams Reflowing (RiverReadinessBroadcast)"] -->|"publishReady('streams')"| R["RiverReadinessApi (roadweaver_api 内置总线)"]
        R -->|"onRiversReady"| G["PlainCraft Great Wall (GreatWallReadinessProvider)"]
        G -->|"isReady / awaitReady / progressSignature"| W["RoadWeaver Remastered (GreatWallPrewarmCompat)"]
    end

    subgraph Runtime["运行期跨模组协作 (roadweaver_api)"]
        direction TB
        W2["RoadWeaver 后端 (RoadWeaverApi / RoadWeaverBackend)"] <-->|"规划就绪 & 生命周期"| C["Chunky AutoGen / Streams"]
        T["Tan's Huge Trees (StructureReservationApi)"] -->|"巨树占地预留"| W2
        P["预览提供方 (rivers / great_wall / roads / huge_trees)"] -->|"WorldgenPreviewApi"| V["远景消费者"]
        W2 -->|"RoadOverlayApi (3D 中心线 + 权限)"| M["三维道路地图适配"]
    end
```

---

## 接口总览

当前 API（`API_VERSION = 1`，产品版本 `1.4.0`）共包含 **28 个顶层公开类型**，按职责分布于 3 个包内。完整签名、线程模型与降级语义请查阅 [API 完整参考](docs/api/reference.md)。

### `net.shiroha233.roadweaver.api`（核心门面与后端契约 · 3 个类型）

| 类型 | 种类 | 用途 |
| --- | --- | --- |
| `RoadWeaverApi` | `final class` | 后端安装/查询入口、能力位常量（`CAP_*`）与状态诊断 `describe()` |
| `RoadWeaverBackend` | `interface` | 仅由 RoadWeaver 实现的后端 SPI（结构预留、生命周期、就绪、路网） |
| `RoadNetworkApi` | `final class` | 外部模组登记结构端点、确保两点连通与异步区域规划门面 |

### `net.shiroha233.roadweaver.api.incoming`（消费方查询与订阅 · 11 个类型）

| 类型 | 种类 | 用途 |
| --- | --- | --- |
| `StructureReservationApi` | `final class` | 结构/巨树占地预留、查询与按区块/世界释放 |
| `PlanningLifecycleApi` | `final class` | 初始生成生命周期监听注册与未注入后端时的队列缓冲 |
| `PlanningLifecycleListener` | `interface` | 初始生成开始/结束回调及 `InitialGenerationSummary`（含已废弃 `onRiversPrewarmed`） |
| `PlanningReadinessApi` | `final class` | 32×32 区块区域规划状态查询、请求与 Chunky 预检/独占让路通知 |
| `CorridorPlanning` | `interface` | 可选道路后端能力。按长城或巨构选区预热河网，区域检查后复核两侧村庄 |
| `ReadinessState` | `enum` | 五态区域就绪枚举（`READY`、`NOT_STARTED`、`IN_PROGRESS`、`BLOCKED`、`UNKNOWN`） |
| `RiverReadinessApi` | `final class` | 独立于道路后端的河流就绪内存总线，支持晚订阅立即补发 |
| `RiverReadinessListener` | `@FunctionalInterface` | 河流就绪回调接口 `onRiversReady(String providerId)` |
| `GreatWallReadinessApi` | `final class` | 长城预热就绪轮询、阻塞等待、终态失败与进度签名查询 |
| `CruiseSignalsApi` | `final class` | 超速巡航 CPU 保护状态、Sodium 线程上限建议与资源档位查询 |
| `ChunkyRuntimeApi` | `final class` | Chunky 活跃任务检测与配置热重载门面 |

### `net.shiroha233.roadweaver.api.outgoing`（提供方注册、负载聚合与只读输出 · 14 个类型）

| 类型 | 种类 | 用途 |
| --- | --- | --- |
| `RiverReadinessBroadcast` | `final class` | 河流提供方发布就绪与服务器停止时重置状态标记的广播端 |
| `GreatWallReadiness` | `interface` | 长城预热就绪状态与无时钟进度签名提供方契约 |
| `GreatWallReadinessRegistry` | `final class` | `GreatWallReadiness` 全局并发注册表 |
| `CruiseSignals` | `interface` | 超速巡航资源档位与线程建议提供方契约 |
| `CruiseSignalsRegistry` | `final class` | `CruiseSignals` 全局并发注册表 |
| `ChunkyRuntime` | `interface` | Chunky 运行期活跃任务与配置重载提供方契约 |
| `ChunkyRuntimeRegistry` | `final class` | `ChunkyRuntime` 全局并发注册表 |
| `LoadKind` | `enum` | 负载类别与优先级（`TELEPORT(4)` > `PREGENERATION(3)` > `CRUISE(2)` > `FOREGROUND(1)` > `OTHER(0)`） |
| `RoadLoadSignals` | `interface` | 跨模组 CPU 保护、线程/Lane 上限建议、暂停标志与前台交互信号契约 |
| `RoadLoadSignalsRegistry` | `final class` | 多源 `RoadLoadSignals` 注册表、`snapshot()` 聚合及 `StreamsThreadControl` 通道 |
| `RoadLoadSnapshot` | `record` | 多源负载聚合后的不可变诊断快照 |
| `StreamsThreadControl` | `interface` | 道路侧向 Streams 下发供应线程数与 Chunky 独占状态的命令通道 |
| `WorldgenPreviewApi` | `final class` | 按当前世界句柄隔离的只读远景查询契约（`GEOMETRY`/`BLOCKS`）与完工事件 |
| `RoadOverlayApi` | `final class` | 三维道路中心线只读快照（`ROAD`/`BRIDGE`/`TUNNEL`/`CROSSING`）、顶点预算与服务端权限端口 |

---

## 快速接入

### 1. 玩家与整合包安装（运行时）

- 要求：**Minecraft `1.21.1`**、**Fabric Loader `>=0.16.10`**、**Java `21+`**。
- 从 [GitHub Releases](https://github.com/My-World-Traveling-the-World/PlainCraft-Worldgen-API/releases) 下载（或自行构建）`plaincraft-worldgen-api-1.4.0.jar` 并放入 `mods/` 目录。
- 单装任意一个兼容模组或全套合装均**只需安装一份**。若升级自旧版 `roadweaver-api-fabric-*.jar`，直接替换即可（两者 Mod ID 均为 `roadweaver_api`）。

### 2. 模组开发者接入（Gradle）

> [!NOTE]
> 本仓库目前**尚未发布至公共 Maven 仓库**，下游工程通过本地源码构建生成的无版本号契约 JAR 进行接入。

先在本仓库根目录构建本地契约产物：

```bash
./gradlew :api:contractJar :api-fabric:devModJar :api-fabric:contractIntermediaryJar :api-fabric:build
```

在下游模组的 `build.gradle` 中按映射口径引入（支持通过 `-PworldgenApiProjectDir=<路径>` 覆盖默认同级目录 `../plaincraft-worldgen-api`）：

```groovy
dependencies {
    def apiDir = rootProject.file(providers.gradleProperty('worldgenApiProjectDir')
        .orElse('../plaincraft-worldgen-api').get())

    // 1) Official Mojang Mappings (named) 工程编译期契约
    compileOnly files(new File(apiDir, 'api/build/contract/roadweaver-api-contract-named.jar'))

    // 2) 开发期运行 / GameTest 时作为真实 Fabric Mod 载入
    modLocalRuntime files(new File(apiDir, 'api-fabric/build/contract/roadweaver-api-fabric-devmod.jar'))

    // 注：若工程直接基于 intermediary 映射源码开发（如反编译重建工程），改用：
    // compileOnly files(new File(apiDir, 'api-fabric/build/contract/roadweaver-api-intermediary.jar'))
}
```

并在下游模组的 `fabric.mod.json` 中声明强前置依赖（强硬依赖加载期校验，避免运行期出现 `NoClassDefFoundError`）：

```json
{
  "depends": {
    "roadweaver_api": ">=1.4.0"
  }
}
```

> 按所用接口的最低引入版本选择 `>=1`、`>=1.2.0`（使用 `WorldgenPreviewApi`）、`>=1.3.0`（使用 `RoadOverlayApi`）或 `>=1.4.0`（使用 `CorridorPlanning`）。详细接入步骤请看 [快速上手指南](docs/api/getting-started.md)。

---

## 生态联动

| 联动方 | 角色与使用的契约 |
| --- | --- |
| **[RoadWeaver Remastered](https://github.com/My-World-Traveling-the-World/Roadweaver-Remastered)** (`roadweaver-next`) | 注入 `RoadWeaverBackend`；注册 `RoadPreviewProvider`（`"roads"`）与 `RoadOverlayProvider`；消费 `GreatWallReadinessApi`、`RoadLoadSignalsRegistry`、`StreamsThreadControl` 与 `PlanningLifecycleApi` |
| **[Streams Reflowing](https://github.com/My-World-Traveling-the-World/Streams-Reflowing)** (`streams-reflowing-src`) | 通过 `RiverReadinessBroadcast` 广播 `"streams"` 就绪并在停服时 `reset()`；实现 `StreamsThreadControl`；订阅 `PlanningLifecycleApi`；注册 `RiverPreviewProvider`（`"rivers"`） |
| **[PlainCraft Great Wall](https://github.com/My-World-Traveling-the-World/PlainCraft-Great-Wall)** (`plaincraft-great-wall`) | 订阅 `RiverReadinessApi`；注册 `GreatWallReadiness`（`"great-wall"`）；注册 `WallPreviewProvider`（`"great_wall"`）并触发 `WorldgenPreviewApi.completed` |
| **[PlainCraft Chunky AutoGen](https://github.com/My-World-Traveling-the-World/PlainCraft-Chunky-AutoGen)** (`plaincraft-chunky-autogen`) | 注册 `ChunkyRuntime`（`"chunky-autogen"`）、`RoadLoadSignals`（`"chunky-autogen"` 与 `"chunky-teleport"`）；消费 `PlanningReadinessApi` 与 `CruiseSignalsApi` |
| **[PlainCraft HyperSpeed LOD Cruise](https://github.com/My-World-Traveling-the-World/PlainCraft-HyperSpeed-LOD-Cruise)** | 注册 `CruiseSignals`（`"hyperspeed"`）与 `RoadLoadSignals`（`"hyperspeed"`） |
| **[PlainCraft AutoTune](https://github.com/My-World-Traveling-the-World/PlainCraft-AutoTune)** | 在 `preLaunch` 阶段通过 `ChunkyRuntimeApi.reloadSettings()` 触发配置热重载 |
| **[PlainCraft Twilight Teleport Intent Filter](https://github.com/My-World-Traveling-the-World/PlainCraft-Twilight-Teleport-Intent-Filter)** | 注册 `RoadLoadSignals`（`"twilight-teleport"` / `LoadKind.TELEPORT`） |
| **Tan's Huge Trees (Fabric Rebuild)** | 通过 `StructureReservationApi` 登记巨树占地；注册 `TreePreviewBridge`（`"huge_trees"`）并发布 `WorldgenPreviewApi.completed` |

更多细节请参考 [生态集成总览](docs/integration/overview.md)、[世界生成联动时序](docs/integration/world-generation.md)、[依赖与契约矩阵](docs/integration/dependencies.md) 与 [云游四海组织主页](https://github.com/My-World-Traveling-the-World)。

---

## 文档导航

- [📚 文档中心索引](docs/README.md)
- [🧭 API 包总览与发现机制](docs/api/README.md)
- [🚀 快速上手与 Gradle 配置](docs/api/getting-started.md)
- [📖 28 个公开类型完整参考](docs/api/reference.md)
- [📡 事件与生命周期总线](docs/api/events.md)
- [💻 可编译集成示例](docs/api/examples.md)
- [🔧 本地构建与验证任务](docs/development/building.md)
- [⚠️ 已知问题与契约限制](docs/maintenance/known-issues.md)
- [🤝 贡献指南](CONTRIBUTING.md) · [🔒 安全策略](SECURITY.md) · [📝 更新日志](CHANGELOG.md)

---

## 许可证

本项目采用 [MIT License](LICENSE) 开源授权，Copyright (c) 2025 shiroha-233。
