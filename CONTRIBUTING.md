# 贡献指南 · PlainCraft Worldgen API

感谢你对 **PlainCraft Worldgen API**（`roadweaver_api`）的关注与贡献！本仓库是云游四海（PlainCraft）生态的**纯契约前置库**，对架构纯净度、二进制兼容性和缺失降级语义有严格要求。提交 Issue 或 Pull Request 前，请仔细阅读本指南。

---

## 核心架构红线

1. **零实现依赖（绝对隔离）**
   - `api/` 模块**只允许**出现接口（`interface`）、枚举（`enum`）、常量、静态注册表/门面类（`final class`）与不可变数据记录（`record`）。
   - **严禁**在 `api/` 或 `api-fabric/` 中 `import` 任何内容模组的实现类（包括 `net.shiroha233.roadweaver` 下非 `api` 的内部包，以及长城、河流、Chunky、巨树等模组内部类）。
2. **零侵入打包**
   - `api-fabric/src/main/resources/fabric.mod.json` 必须保持无 `entrypoints`、无 `mixins`、无嵌套 `jars`，仅声明 `fabricloader`、`minecraft`、`java` 依赖。
   - 独立产物校验 `:api-fabric:verifyStandaloneApi` 必须通过。
3. **版本与向后兼容**
   - `RoadWeaverApi.API_VERSION` 仅在破坏性变更（删除方法、修改公开签名、改变既有语义）时递增。
   - 新增可探测能力请优先新增 `RoadWeaverApi.CAP_*` 常量或新接口方法（使用 `default` 方法保持实现端兼容），并同步提升 `build.gradle` 的次版本号（如 `1.3.0` → `1.4.0`）。
   - 严禁修改 Mod ID（`roadweaver_api`）与既有公开包名（`net.shiroha233.roadweaver.api.*`）。
4. **不可变快照与世界隔离**
   - 返回给外部的快照对象（如 `WorldgenPreviewApi.Chunk`、`RoadOverlayApi.Line` / `Snapshot`、`RoadLoadSnapshot`）必须做防御性不可变复制，防止调用方修改影响已发布数据。
   - 跨存档/跨世界查询不得串用缓存，世界不存在或句柄不匹配时必须返回明确的不可用态（`UNAVAILABLE` / `UNKNOWN`）。
5. **缺失/异常安全降级**
   - 公开查询门面必须明确定义未安装后端或无提供方时的安全降级值，确保单装任意玩法模组时不会因 `NullPointerException` 或缺失实现而崩溃。

---

## 本地开发环境与提交流程

1. **环境要求**：JDK 21、Gradle 8.8（建议使用仓库自带 Wrapper `./gradlew`）。
2. **Fork 与分支**：从 `main` 拉取功能或修复分支，保持单一职责，不要在契约 PR 中混入下游玩法逻辑。
3. **本地构建与验证**：提交前请务必执行完整构建与契约测试：

```bash
./gradlew :api:previewContractTest :api:contractJar :api-fabric:devModJar :api-fabric:contractIntermediaryJar :api-fabric:build
```

确保以下全部输出正常：
- `:api:previewContractTest` 输出 `PREVIEW-CONTRACT PASS tests=...`
- `:api-fabric:verifyStandaloneApi` 输出 `[API-STANDALONE] PASS plaincraft-worldgen-api-<版本>.jar`
4. **文档同步**：
   - 新增、修改公开类型、签名、常量或语义时，必须同步更新 [API 完整参考](docs/api/reference.md)、[快速上手](docs/api/getting-started.md) 及相关示例/集成文档。
   - 如变更涉及未修复的已知限制或兼容注意点，请同步更新 [已知问题](docs/maintenance/known-issues.md)。

---

## 提交检查清单

- [ ] 仅修改目标文档或契约文件，未引入任何非 `api` 内部包依赖。
- [ ] 新增方法/类型具备清晰 Javadoc（含线程模型、缺失降级语义与使用约束）。
- [ ] 跨模组接口改动已在至少一个真实消费方或离线契约测试中验证。
- [ ] 已运行 `./gradlew :api:previewContractTest :api-fabric:build` 且全部通过。
- [ ] 未在任何文档、注释或配置文件中写入个人本机绝对路径或临时凭证。
