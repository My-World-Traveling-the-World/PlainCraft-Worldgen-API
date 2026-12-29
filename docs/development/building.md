# 本地构建与独立验包

**PlainCraft Worldgen API** 是一个完全独立的双子项目 Gradle 工程（`:api` 与 `:api-fabric`），不从任何玩法模组仓库拉取源码或产物。

---

## 构建工具链与工程结构

- **JDK**：Java 21（`build.gradle` 强制 `options.release = 21`）
- **Gradle**：`8.8`（通过仓库自带 `./gradlew` / `.\gradlew.bat` 运行）
- **构建插件**：Architectury Plugin `3.4-SNAPSHOT`、Architectury Loom `1.7-SNAPSHOT`、Shadow `8.3.6`（`api-fabric`）
- **目标平台**：Minecraft `1.21.1`（Official Mojang Mappings）、Fabric Loader `0.16.14`（运行期要求 `>=0.16.10`）

| 子模块 | 职责 |
| --- | --- |
| `:api` | 维护 `net.shiroha233.roadweaver.api.*` 公开契约源码与预览、生命周期、并发三套离线契约测试；禁止引入任何非 `api` 内部包 |
| `:api-fabric` | 通过 Shadow + Loom `remapJar` 将 `:api` 打包为可独立安装的 Fabric Mod（Mod ID `roadweaver_api`），内含 `LICENSE` 与 `fabric.mod.json` |

---

## 常用 Gradle 任务

### 一键完整构建与测试（推荐）

```bash
./gradlew :api:check :api:contractJar :api-fabric:devModJar :api-fabric:contractIntermediaryJar :api-fabric:build --console=plain
```

Windows PowerShell：

```powershell
.\gradlew.bat :api:check :api:contractJar :api-fabric:devModJar :api-fabric:contractIntermediaryJar :api-fabric:build --console=plain
```

### 各任务职责与输出产物

| 任务 | 依赖/行为 | 产出文件与说明 |
| --- | --- | --- |
| `:api:contractJar` | 打包 `:api` 主源码集 compiled classes | `api/build/contract/roadweaver-api-contract-named.jar`<br>供下游 `named`（Mojang 官方映射）工程 `compileOnly` 使用，故意不带版本号 |
| `:api-fabric:devModJar` | 合并 `:api` 与 `:api-fabric` 资源（含 `fabric.mod.json`） | `api-fabric/build/contract/roadweaver-api-fabric-devmod.jar`<br>供下游开发环境 `modLocalRuntime`（`runClient` / `runServer` / `runGameTest`）加载 |
| `:api-fabric:contractIntermediaryJar` | 复制 `:api-fabric:remapJar` 产物到无版本号路径 | `api-fabric/build/contract/roadweaver-api-intermediary.jar`<br>供 `intermediary` 源码工程（如 `tanshugetrees`）及生产映射烟测使用 |
| `:api-fabric:build` | 执行 `shadowJar` → `remapJar` → `check`（包含 `verifyStandaloneApi`） | `api-fabric/build/libs/plaincraft-worldgen-api-1.3.0.jar`<br>放入整合包 `mods/` 的最终发行成品 |
| `:api:check` | 执行预览、生命周期与并发三套离线契约 | 当前由下列三个 `JavaExec` 任务执行实际行为校验 |
| `:api:previewContractTest` | 直接运行 `WorldgenPreviewContractTest.main()` | 预览、地图、负载快照及就绪枚举合计 41 个校验点，输出 `PREVIEW-CONTRACT PASS checks=41`，计数来自实际成功断言 |
| `:api:lifecycleContractTest` | 直接运行 `PlanningLifecycleContractTest.main()` | 验证回调内切换后端、撤销与补注册，输出 `LIFECYCLE-CONTRACT PASS` |
| `:api:readinessRaceContractTest` | 直接运行 `ReadinessRaceContractTest.main()` | 14 个场景覆盖并发、重入、重复登记、相等实例注销及长城启动提交，输出 `READINESS-RACE-CONTRACT PASS tests=14` |
| `:api-fabric:verifyStandaloneApi` | 由 `gradle/standalone-api.gradle` 挂接到 `:api-fabric:check` | 校验发行包结构与元数据纯净度，输出 `[API-STANDALONE] PASS plaincraft-worldgen-api-1.3.0.jar` |

---

## 独立验包规则（`verifyStandaloneApi`）

`:api-fabric:verifyStandaloneApi` 会在每次 `:api-fabric:build` 时校验 `plaincraft-worldgen-api-<版本>.jar`，满足以下全部条件方可通过：

1. **类集合精确匹配**：JAR 内 `net/shiroha233/roadweaver/` 下的 `.class` 文件集合必须与 `:api` 编译产物完全一致，既不能缺类，也不能混入其他包类。
2. **元数据边界**：
   - `fabric.mod.json` 中 `id == "roadweaver_api"`，且 `version` 与 `project.version` 一致；
   - `entrypoints`、`mixins`、`jars` 均必须为空；
   - `depends` 的键集合必须严格等于 `{"fabricloader", "minecraft", "java"}`，防止意外把玩法模组写进前置依赖。

---

## CI 发布工作流说明

仓库 `.github/workflows/release-api.yml` 在推送形如 `v*.*.*` 的 Git 标签时自动触发：
- 使用 Temurin JDK 21；
- 运行 `bash ./gradlew :api:check :api-fabric:build`；
- 校验 `api-fabric/build/libs/plaincraft-worldgen-api-${GITHUB_REF_NAME#v}.jar` 存在，并创建对应 GitHub Release。

> [!NOTE]
> `:api:check` 同时执行预览、生命周期与并发三套离线契约。本地可用相同任务组合复验，依赖已缓存时可以添加 `--offline`。预期监听器异常会输出警告，契约继续验证后续通知及清理结果。
