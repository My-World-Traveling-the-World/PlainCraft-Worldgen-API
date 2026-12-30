# 快速上手与 Gradle 接入

本指南介绍如何在下游 Fabric 1.21.1 模组工程中接入 `PlainCraft Worldgen API`（`roadweaver_api`）。

> [!IMPORTANT]
> 本仓库目前**尚未发布到公共 Maven 仓库**（如 Modrinth Maven 或自建 Maven）。下游工程需在本地克隆本仓库并构建契约 JAR 后，通过 `files(...)` 引入。

---

## 第一步：构建本地契约 JAR

确保本机已安装 **JDK 21**，并在 `plaincraft-worldgen-api` 仓库根目录运行 Gradle Wrapper（内置版本 Gradle `8.8`）：

```bash
./gradlew :api:contractJar :api-fabric:devModJar :api-fabric:contractIntermediaryJar :api-fabric:build
```

Windows PowerShell 下：

```powershell
.\gradlew.bat :api:contractJar :api-fabric:devModJar :api-fabric:contractIntermediaryJar :api-fabric:build
```

构建完成后会生成以下 **无版本号固定路径** 的开发期契约件及 **带版本号** 的发行件：

| 产物路径 | 映射口径 | 用途 |
| --- | --- | --- |
| `api/build/contract/roadweaver-api-contract-named.jar` | Official Mojang (`named`) | 使用 Mojang 官方映射的下游模组 `compileOnly` / `testImplementation` |
| `api-fabric/build/contract/roadweaver-api-fabric-devmod.jar` | Official Mojang (`named`) | 开发期客户端/服务端运行与 GameTest (`modLocalRuntime`)，内含 `fabric.mod.json` |
| `api-fabric/build/contract/roadweaver-api-intermediary.jar` | Intermediary | 基于 `intermediary` 映射开发或反编译重建的模组（如 `tanshugetrees`）及生产映射烟测 |
| `api-fabric/build/libs/plaincraft-worldgen-api-1.4.0.jar` | Intermediary（重映射成品） | 放入正式整合包 `mods/` 的最终发行 Mod JAR |

> [!TIP]
> `build/contract/` 下的三个 JAR 刻意**不带版本号**，以便每次 `roadweaver_api` 升级版本时无需逐个修改所有下游工程的 `build.gradle`。

---

## 第二步：配置下游 `build.gradle`

下游仓库通常将 `plaincraft-worldgen-api` 放在同级目录 `../plaincraft-worldgen-api`，并支持通过 `-PworldgenApiProjectDir=<路径>` 覆盖：

### 场景 A：使用 Official Mojang Mappings (`named`) 的下游工程（绝大多数模组）

适用于 `roadweaver-next`、`streams-reflowing-src`、`plaincraft-great-wall`、`plaincraft-chunky-autogen`、`plaincraft-hyperspeed-lod-cruise`、`plaincraft-twilight-teleport-intent-filter`、`plaincraft-autotune` 等工程：

```groovy
dependencies {
    def apiDir = rootProject.file(
        providers.gradleProperty('worldgenApiProjectDir')
            .orElse('../plaincraft-worldgen-api')
            .get()
    )

    def contractJar = new File(apiDir, 'api/build/contract/roadweaver-api-contract-named.jar')
    def devModJar = new File(apiDir, 'api-fabric/build/contract/roadweaver-api-fabric-devmod.jar')

    if (!contractJar.isFile()) {
        throw new GradleException("缺少 named 契约 JAR，请先在 ${apiDir} 执行 :api:contractJar")
    }

    // 编译期绑定契约（不打进下游自身的 jar）
    compileOnly files(contractJar)

    // 单元测试如直接调用契约类
    testImplementation files(contractJar)

    // 开发期 runClient / runServer / runGameTest 需要真实加载 roadweaver_api mod
    if (devModJar.isFile()) {
        modLocalRuntime files(devModJar)
    }
}
```

> [!NOTE]
> 请使用 `compileOnly`（而非 `include` 或 `shadow`）引入契约 JAR，由运行时安装的独立 `plaincraft-worldgen-api-<版本>.jar` 统一提供类与模组元数据，避免多模组各自内嵌旧版契约引发版本冲突。

### 场景 B：使用 Intermediary 映射源码的下游工程（如 `tanshugetrees`）

```groovy
dependencies {
    def apiDir = rootProject.file(
        providers.gradleProperty('worldgenApiProjectDir')
            .orElse('../plaincraft-worldgen-api')
            .get()
    )
    def intermediaryJar = new File(apiDir, 'api-fabric/build/contract/roadweaver-api-intermediary.jar')

    compileOnly files(intermediaryJar)
    testImplementation files(intermediaryJar)
    modLocalRuntime files(intermediaryJar)
}
```

---

## 第三步：声明 `fabric.mod.json` 依赖

在下游模组的 `src/main/resources/fabric.mod.json` 中添加 `roadweaver_api` 依赖，使 Fabric Loader 在加载期校验前置存在性与最低版本：

```json
{
  "depends": {
    "roadweaver_api": ">=1.4.0"
  }
}
```

请按你实际使用的 API 最低版本选择约束：

| 声明版本 | 适用能力范围 |
| --- | --- |
| `>=1` | `1.1.2` 基线全部接口（`RoadWeaverApi`、`RoadNetworkApi`、`StructureReservationApi`、`PlanningLifecycleApi`、`PlanningReadinessApi`、`RiverReadinessApi`、`GreatWallReadinessApi`、`CruiseSignalsApi`、`ChunkyRuntimeApi`、`RoadLoadSignals*`、`StreamsThreadControl`） |
| `>=1.2.0` | 在基线之上还使用 `WorldgenPreviewApi` 只读远景与 `completed` 通知 |
| `>=1.3.0` | 使用 `RoadOverlayApi` 三维道路地图契约 |
| `>=1.4.0` | 使用 `CorridorPlanning` 预热走廊河网和检查村庄接路 |

> 特殊软依赖场景（例如 `plaincraft-autotune` 在 `preLaunch` 阶段运行且允许不装 `roadweaver_api` 独立启动）：可在 `build.gradle` 中使用 `compileOnly` 并在调用前自行做好软依赖或运行期加载策略处理；通常情形均推荐在 `fabric.mod.json` 显式声明 `depends`。

---

## 第四步：运行时验证接线

1. 若你的模组**提供** `outgoing` 契约，在初始化时调用对应 `Registry.register(...)`（例如 `GreatWallReadinessRegistry.register(...)`、`RoadLoadSignalsRegistry.register(...)`、`WorldgenPreviewApi.register(...)`）。
2. 若你的模组与 RoadWeaver 同装，可在服务端启动日志中检索 `LoadSignalBridge` 打印的接线诊断行，确认各提供方与监听器的注册数量及 ID 符合预期。
3. 使用各门面的 `.describe()`（如 `RoadWeaverApi.describe()`、`GreatWallReadinessApi.describe()`、`CruiseSignalsApi.describe()`、`ChunkyRuntimeApi.describe()`、`RoadLoadSignalsRegistry.describeAll()`）输出单行状态。
