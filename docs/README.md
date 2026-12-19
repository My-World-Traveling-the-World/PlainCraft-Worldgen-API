# 文档中心 · PlainCraft Worldgen API

欢迎查阅 **PlainCraft Worldgen API**（Mod ID：`roadweaver_api`，当前版本 `1.3.0`）的开发者文档。

本前置库专为 Minecraft `1.21.1`（Fabric Loader `>=0.16.10`，Java `21`）设计，通过物理隔离的公开契约替代跨模组反射与 `@Pseudo @Mixin`。

---

## 文档目录

### 1. API 使用与参考
- [API 包总览与发现机制](api/README.md) —— 三大包结构、服务发现机制（`RoadWeaverBackend` 与独立内存注册表）、线程与异常语义
- [快速上手与 Gradle 接入](api/getting-started.md) —— 本地契约 JAR（`named` / `devmod` / `intermediary`）构建与下游 `build.gradle` / `fabric.mod.json` 配置
- [API 完整参考（全部 27 个公开类型）](api/reference.md) —— 逐类列出包名、精确签名、参数/返回值、线程安全、缺失降级语义与稳定度
- [事件与生命周期总线](api/events.md) —— `RiverReadinessApi` / `RiverReadinessBroadcast`、`PlanningLifecycleApi` 与 `WorldgenPreviewApi.Listener`
- [可编译集成示例](api/examples.md) —— 贴合真实源码签名的 Java 与 Gradle 接入范例

### 2. PlainCraft 生态集成
- [生态集成总览](integration/overview.md) —— 从硬编码反射向标准契约的演进与全生态提供方/消费方接线矩阵
- [世界生成联动与启动时序](integration/world-generation.md) —— 严格串行预热链路、区块预生成让路、巨树避让、只读远景与三维道路地图
- [模组依赖与版本边界](integration/dependencies.md) —— 下游 `fabric.mod.json` 版本声明、映射选型、`ownerId` 约定与未消费类型说明

### 3. 开发与维护
- [本地构建与独立验包](development/building.md) —— Gradle 8.8 任务全解、产物目录与纯净度/契约校验
- [已知问题与契约限制](maintenance/known-issues.md) —— 代码级边界问题、注册与重置行为、订阅交接与发布标签现状

---

## 相关根目录文档

- [项目主页](../README.md)
- [跨模组维护清单](../TASKS.md)
- [版本更新记录](../CHANGELOG.md)
- [贡献指南](../CONTRIBUTING.md)
- [安全策略](../SECURITY.md)

- [本地源码与整合包启用清单](maintenance/installed-sources.md)
