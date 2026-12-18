## 变更摘要

请简述本 PR 的目的、涉及的包或文档范围，以及关联的 Issue（如有）。

## 变更类型

- [ ] 新增 / 扩展公开 API 契约（向后兼容）
- [ ] 修复契约实现、并发安全、异常兜底或降级逻辑
- [ ] 构建脚本 / 独立验包 / CI 工作流调整
- [ ] 文档更新（`README.md`、`docs/`、`CHANGELOG.md` 等）

## 契约与构建检查清单

- [ ] `:api` 模块未 `import` 任何非 `api` 内部实现包（保持零内部依赖）。
- [ ] `fabric.mod.json` 保持零 `entrypoints`、零 `mixins`、零嵌套 `jars`。
- [ ] 所有公开方法均已明确缺失提供方/后端时的安全降级返回值与异常边界。
- [ ] 若新增或调整公开 API，已同步更新 `docs/api/reference.md` 与相关示例文档。
- [ ] 已执行 `./gradlew :api:previewContractTest :api:contractJar :api-fabric:devModJar :api-fabric:contractIntermediaryJar :api-fabric:build` 并通过。
- [ ] 已确认修改内容中不包含个人本地绝对路径或敏感环境配置。

## 验证记录

```text
请粘贴本地运行的验证命令与关键输出（例如 PREVIEW-CONTRACT PASS / [API-STANDALONE] PASS）。
```
