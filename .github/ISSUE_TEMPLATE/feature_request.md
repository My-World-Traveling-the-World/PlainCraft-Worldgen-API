---
name: 契约提案 / 功能建议 (Feature Request)
about: 提议新的跨模组契约接口、能力位或现有契约改进
title: "[Contract] "
labels: enhancement
assignees: ''
---

## 背景与解决的问题

请说明当前哪个跨模组联动仍在使用反射、`@Pseudo @Mixin` 或存在静默失效风险，以及为什么适合纳入 `roadweaver_api` 公共契约。

## 提案方向与包归属

- **数据流向**：
  - [ ] `net.shiroha233.roadweaver.api`（核心门面 / 后端 SPI）
  - [ ] `net.shiroha233.roadweaver.api.incoming`（消费方查询 / 订阅入口）
  - [ ] `net.shiroha233.roadweaver.api.outgoing`（提供方实现 / 注册表 / 只读视图）
- **预期提供方**：
- **预期消费方**：

## 建议的 API 签名与契约约束

请列出建议的接口/方法签名草案，并明确：
1. **缺失降级语义**：当提供方或道路后端未安装时，每个方法应当返回什么保守默认值？
2. **线程模型**：会在服务端主线程、世界生成线程还是客户端渲染线程调用？是否禁止阻塞？
3. **异常隔离**：是否保证不向上抛出提供方/监听器的 `RuntimeException` 或 `LinkageError`？
4. **不可变与世界隔离**：如涉及快照或世界查询，如何保证不可变性与世界句柄隔离？

## 兼容性影响

- 是否可以向后兼容地通过新增方法（含 `default` 实现）或 `CAP_*` 能力常量引入，而无需递增 `API_VERSION`？
