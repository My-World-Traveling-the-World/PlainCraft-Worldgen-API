# 世界生成 API 开发交接记录

## 2026-12-30　1.4.0 走廊预检

`CorridorPlanning` 为独立可选接口。AutoGen 0.7.50 先请求沿线河网，再执行区域预检，最后请求孤村补接。调用方在服务端线程发起，后端通过 `BooleanSupplier` 感知取消。详见[接口参考](docs/api/reference.md#corridorplanning)。

离线重新执行 20 个构建任务，含生命周期、41 项预览检查、14 项就绪竞态检查和独立成品验包。WAYFARING 已部署 `plaincraft-worldgen-api-1.4.0.jar`（SHA-256 前缀 `942e4a5364bb`）。使用实际安装包通过 Fabric Loader 离线核对两项后端方法签名和 Chunky 命令注册。真实世界中的补接和河流施工待复测。

## 2026-12-29 同一实例重复订阅

`RiverReadinessApi` 和 `PlanningLifecycleApi` 在注册表锁内按监听器实例去重。连续两次登记同一实例，晚订阅补发和待绑定项均由 2 次降至 1 次。排队、正在绑定和已绑定期间均复用原订阅。注销后重加会建立新订阅，世界切换后的新发布和同一世界的多次独立发布仍分别通知。已认领的回调允许执行完毕。

多个 `equals` 相等的监听器实例可以分别订阅。注销优先撤销指定实例，该实例没有登记时兼容旧调用方，撤销最早登记的 `equals` 匹配项。两条总线各有一项回归同时核对这两种情况。

JDK 21、Gradle 8.8 执行 `build :api:contractJar :api-fabric:devModJar :api-fabric:contractIntermediaryJar --offline --dependency-verification=strict --max-workers=2 --no-parallel --rerun-tasks`，23 项任务全部执行成功。预览 41 个校验点、生命周期、就绪与并发 14 个场景及独立验包通过。日志见 `build/verification-api-listener-identity-20261229.log`，构建日志另见 `build/verification-api-reproducible-20261229-*.log`。

开发用 `contractJar` 和 `devModJar` 固定 ZIP 时间戳及条目顺序。连续两轮严格重建，四份构件的 SHA-256 各自一致，正式包已在 WAYFARING 按 ID 替换并回读。

| 构件 | 字节 | SHA-256 |
| --- | ---: | --- |
| `roadweaver-api-contract-named.jar` | 51,704 | `61A4C074F741DBEB3BAD91A9EBC95DD271AC4C194F52522A9C34D99D86C436BD` |
| `roadweaver-api-fabric-devmod.jar` | 52,096 | `2C6CCF2A7FCCD011ACC3C79123B39096B7F30AF183D02DA4B38BF52101B8D0FB` |
| `plaincraft-worldgen-api-1.3.0.jar` 与 `roadweaver-api-intermediary.jar` | 55,447 | `7765170BF4B4A290C8DD9C0C11D8551C3A047A49E6E1DD3BD7C411C0348906B9` |

## 2026-12-25 长城启动提交交接

新增默认 `false` 的 `GreatWallReadiness.isStartupCommitted()`，并增加门面同名查询。门面每次读取同一个提供方，同时要求非终态失败、明确提交及 `isReady()`。缺失或异常返回 `false`。完整提交要求当前启动计划持久化与完整保护发布，消费方可据此省去重复五秒宽限。

API 版本为 `1.3.0`，原方法保留。预览契约 41 校验、并发就绪契约 10 场景、生命周期、独立验包及全部正式构件通过，日志为 `build/verification-q25-api.log`。道路旧契约两项新增语义已逐项登记，长城按本地派生 API 的精确内容摘要通过严格构建。下游全量道路 3966、长城 1539 均通过。

正式包为 54600 字节，SHA-256 `07806d430537e65e60295485e1af06a0b43242fd77a9643a49fc8a7072c7467f`，22:56:04 已与启用的道路及长城包联合部署，其余 521 份文件摘要一致。部署与同步见[八组修复](../roadweaver-next/docs/maintenance/2026-12-25-road-latency-eight-fixes.md)。隔离服保持暂停，河流、长城、道路严格串行。

## 2026-12-23 公共 API 异常边界收口

三个 incoming 诊断门面现在捕获提供方 `ownerId()` 的 `RuntimeException | LinkageError`，异常只在诊断字符串中留下失败类型占位。`RoadLoadSnapshot.busy(...)` 也按单源隔离提供方异常，后续健康源仍能参与判定。没有扩展 `RoadLoadSnapshot` 的公开 record 字段，因此 `foregroundActivity` 继续通过 `RoadLoadSignals` 来源读取，保持 1.3.0 ABI 兼容。

契约回归新增坏诊断提供方和坏负载源用例。JDK 21 离线执行 `:api:check :api:contractJar :api-fabric:build :api-fabric:devModJar :api-fabric:contractIntermediaryJar --rerun-tasks` 成功，`PREVIEW-CONTRACT PASS checks=41`，生命周期、9 项并发场景、正式包与独立验包均通过。隔离服、Minecraft 和 GameTest runtime 保持暂停。

## 2026-12-22 注册契约、快照复制与构建复测

本批从 `cbd998d` 接续。`RoadLoadSnapshot` 在公开构造入口复制 `sources`，修复调用方修改原列表后改变已发布快照的问题，注册表共用该入口并删除重复复制。该反例先失败，修复后通过。公开方法和版本 `1.3.0` 保留。

工作区消费核对确认预览和地图提供方均在模组初始化注册，查询按世界句柄选择缓存。契约测试覆盖重复注册、冲突后保留原提供方及权限、权限刷新、跨世界查询、快照不可变、提供方异常传播、订阅异常隔离与撤销。`ReadinessState` 中文注释同步为实际五态，预览入口按实际校验数输出 `checks=41`。

JDK 21 离线执行 `:api:check :api:contractJar :api-fabric:build :api-fabric:devModJar :api-fabric:contractIntermediaryJar --offline --console=plain` 成功。预览契约 36 个校验点、生命周期、9 项并发场景和独立验包全部通过。日志为 `build/verification-api-maintenance-20261222.log`，监听器异常日志来自预期负例注入。

| 本轮构件 | 字节 | SHA-256 |
| --- | ---: | --- |
| named 契约 | 50,250 | `17E95CE06D01CF37476CE22EA675BDD394B728859BF1489272D015579E8FB79A` |
| devmod | 50,642 | `A1157D782D005D2F407C59B8F811A8C00B864AE260DE820E194D179B442DFA6A` |
| 正式包及 intermediary 契约 | 54,483 | `8F5E0A9E7B393D9E963E8A4A472E43970365F17074E3651D211A9DD093E7B859` |

B16 已只读核对远端 `v1.1.2` 归属，`1.2.0` 与 `1.3.0` 的首次版本提交及缺失标签记录在维护文档。历史版本补发由维护者决定。道路旧版契约中两份实现 token 更新按快照复制的实际语义登记，后续下游结果见道路及长城任务清单最新节。

本轮 API 构件已完成下游全量验证。道路 `3736/3736`、Fabric `7/7`、独立验包及三份坏包负控通过。长城在严格依赖校验下 `1292/1292`，客户端、两类烟测、GameTest 源码编译及接口包、正式包成功，新增六项墙段缺口和水文边界用例已核对进入全量结果。

隔离服、Minecraft 和 GameTest runtime 保持暂停，候选包保留本地。河流 → 长城完成并发布保护 → 道路保持严格串行。

## 2026-12-19 全仓外审复核与地图优先安排

本轮复核清单见[道路仓统一实施清单](../roadweaver-next/docs/2026-12-19-audit-tasks.md)。API-RACE-01/02 已完成，9 项确定性并发回归与完整公共 API 离线构建通过。

隔离服保持暂停，开局严格执行河流 → 长城完成并发布保护 → 道路。当前实施道路、河流、长城与必要公共 API，其余生态问题仅保留审查记录。

### 监听代际修复与验证

生命周期订阅使用独立后端绑定。安装、替换及卸载后端时更新绑定，旧代理不再转发尚未通过有效性检查的事件。在途注册完成后发现绑定已失效，会向原后端补做撤销，避免注销先完成却遗留监听器。撤销后重新登记同一监听器不会被旧绑定的清理误删。后端部分注册后抛异常也会补撤销。

河流就绪发布、重置及订阅认领在同一临界区核对代际。重置保留订阅，阻止旧快照继续向尚未认领的订阅投递。回调内可以注销、重置和发布新代通知。外部回调及后端操作全部在锁外，已经认领或通过绑定检查的回调允许结束，消费方的耗时或异步工作需核对自己的世界句柄。

两项缺陷均先以确定性交错验证失败，再修复通过。日志分别为 `build/verification-api-race-red-20261219.log`、`build/verification-api-lifecycle-race-red-20261219.log` 与 `build/verification-api-generation-20261219.log`。JDK 21 离线执行下列命令成功，预览 11 项、并发 9 项、生命周期契约及独立包检查通过。故意抛异常的两项负例会产生警告日志。

```powershell
.\gradlew.bat :api:check :api:contractJar :api-fabric:build :api-fabric:devModJar :api-fabric:contractIntermediaryJar --offline --console=plain
```

已生成 `api/build/contract/roadweaver-api-contract-named.jar` 供下游复测，正式包位于 `api-fabric/build/libs/plaincraft-worldgen-api-1.3.0.jar`。本轮尚未部署客户端或运行游戏，跨仓回归由主线汇总。公开方法签名继续兼容现有调用方。

| 本轮产物 | 字节 | SHA-256 |
| --- | ---: | --- |
| named 契约包 | 50206 | `101FBA282EA8852AE23DB2B4D15350E06519F5F3824B8427DFACFF21F0D0DAB2` |
| 正式公共 API 包 | 53950 | `0438AD13B0C155A67444507398AE7A8EAF006B8B7943416728705578146BA2B0` |


## 2026-12-19 道路与长城后续交付

B11 / L02 已按维护者新要求改为长城实际群系范围停铺。长城发布与群系涂写共用的只读范围，道路按完整路幅持久化保护缺口，修坡和村口接驳后重新补齐，保留范围外道路；自动门洞协商已取消。严格启动顺序继续为河流、长城完成并发布保护、道路。

道路 A109 补齐实际路肩高程及缺口分桥限长，A110 取消局修站数预拒并改为只补实际缺列。W21 前置邻段结构实扫、证据失效及冻结写盘确认，远段定高、编译、保护发布与施工仍未完成。最终道路 3499 项、Fabric 8 项和长城 1233 项通过，GameTest 仅编译。北京时间 11:58 重新部署已启用道路与长城两包，启用 JAR 总数保持 524，其他文件逐项一致。部署清单与回滚包见仓外 `_audit/client-mod-deploy-20261219-115858/`。公共 API 二进制沿用 10:34 已核验版本。

隔离服暂停，实际联动与整轮性能继续归入 R7。各仓 TASKS、HANDOFF、README、接口和维护文档已同步本次范围决定。


## 2026-12-19 维护范围确认

维护者确认 `plaincraft-tacz-gunsmith-render-safety`、`plaincraft-tacz-pack-upgrader`、`plaincraft-wings-tacz-punchy-render-compat` 为未安装的可选模组，暂缓处理。`plaincraft-friendsandfoes-stability` 停止维护，本地源码已由维护者删除，本轮核实目录不存在。已同步任务清单与安装盘点。道路、长城及其联动任务继续按各仓清单处理，隔离服暂停。

## 2026-12-19 客户端部署

北京时间 10 时 34 分，按维护者授权替换 WAYFARING 实例中已启用的本模组包，部署后完整 SHA-256 与构建产物一致。启用 JAR 总数仍为 524，其他文件的名称、大小及修改时间逐项一致。隔离服暂停，游戏启动和实际运行验证待安排。

| 文件 | 字节 | SHA-256 |
| --- | ---: | --- |
| `plaincraft-worldgen-api-1.3.0.jar` | 48722 | `418944DBB84166E8EAEBD431679C3B45C0E1D68DD30C88E049FA2606178601A0` |

回滚旧包收于工作区 `_audit/client-mod-deploy-20261219-103455/previous-six.zip`，同目录 `manifest.json` 记录六包前后摘要及安装核对。备份位于客户端 `mods` 之外。按当前启用清单更新，保留禁用和缺席项目。

道路 A110 与长城 W21 后续增量在 10 时 48 分重新部署，其他四包沿用本次部署。完整六包摘要合并核对见工作区 `_audit/client-mod-deploy-20261219-104822/verification.json`。源码安装及维护范围见[清单](docs/maintenance/installed-sources.md)。

> 本文档保留仓库历史迭代的技术决策、验证范围与回归记录；面向外部接入者的公开开发指南请参阅 [文档中心](docs/README.md) 与 [本地构建与验证](docs/development/building.md)。

---

## 2026-12-18 · B10、B16

修复规划监听器排队与后端安装交错的遗漏，统一三份注册表与河流就绪重置注释。JDK 21 离线执行 `:api:check :api:contractJar :api-fabric:build`，预览契约 11 项、生命周期切换和独立验包通过。发布工作流已加入两套契约检查。跨仓进展见[任务清单](TASKS.md)。

## 2026-11-25 · 三维道路地图契约（1.3.0）

1. **改动**：新增 `RoadOverlayApi`，提供真实三维坐标 `Point(x, y, z)`、`ROAD` / `BRIDGE` / `TUNNEL` / `CROSSING` 分类、不可变快照、单次输出顶点预算 `maxVertices` 与服务端权限判据 `isAllowed`。地图适配不依赖道路内部实现；原有 `WorldgenPreviewApi` 及存档格式保持不变。
2. **验证**：`:api:previewContractTest` 共 11 项检查通过；named / intermediary 契约、开发件 `devmod`、正式 `build` 及独立验包 `verifyStandaloneApi` 通过。新契约已由独立地图适配在隔离客户端消费验证。
3. **未验证**：不提供远端服务器网络同步，也不验证完整整合包内全部路线的视觉贴合、桥隧实际产物或客户端帧率表现。
4. **负控**：在变异验证中将 `Line` 改为保留调用方传入的可变列表，并在测试中清空原列表后 `previewContractTest` 按预期失败；随后通过 `git checkout` 精确恢复生产代码并复测通过。
5. **下一步**：联机地图需另行设计经服务端授权的网络同步协议；禁止地图观察端隐式触发规划、世界加载或存档恢复。完整整合包中的新旧世界切换与大路网视口需持续实测。
6. **历史与回退**：基线提交 `906b3a6`，实现提交 `4f96cb4`（已推送至 `main`）。下游道路将最低前置依赖同步为 `roadweaver_api >=1.3.0`。地图契约与远景契约互相独立，可分别回退对应消费方。正式构建产物 `plaincraft-worldgen-api-1.3.0.jar` SHA256 为 `32b4ed2f7aef0005af4185f3572cd8445daf1c580f778b6c5c5ab9bdb442164b`（已在 `<minecraft-instance>` 独立测试环境与对应新版本 Fabric Loader / Mixin / Fabric API 组合完成启动验证，部署前已对原模组进行实例级备份）。

---

## 2026-11-25 · 只读远景契约（1.2.0）

1. **改动**：新增 `WorldgenPreviewApi`。提供方按当前世界句柄返回 `UNAVAILABLE` / `EMPTY` / `READY`、`GEOMETRY` / `BLOCKS` 与不可变体素区间列表；约束查询不得触发规划、区块加载或磁盘恢复。施工完工通知 `completed` 仅表达真实落块结束，消费者在各自预算内刷新。四个世界生成模组统一使用该契约，本前置不依赖远景引擎或任何玩法实现。
2. **验证**：使用 JDK 21 与 Gradle 8.8 运行 `:api:previewContractTest` 6 项检查通过；`contractJar`、`devModJar`、`contractIntermediaryJar` 与 `:api-fabric:build` 成功，`verifyStandaloneApi` 输出 `PASS`。隔离测试服务端已实际消费该契约完成地形与巨树写入验证。
3. **未验证**：未验收完整整合包全部远景画面、任意远端服务器同步及全部模组特征。接口不承诺 `GEOMETRY` 保真度等同于最终桥隧或河岸方块；不能据此认定原道路规划或长城收口问题已全面消除。
4. **负控**：将 `Chunk.runs` 从 `List.copyOf` 改为直接保留可变原列表，`:api:previewContractTest` 抛出 `AssertionError`；恢复源码后全部检查与构建重新通过。
5. **下一步**：消费方继续将实际施工与预测预览层分开验收；未命中返回 `UNAVAILABLE`，禁止为远景隐式扩大世界生成。需要联机远景时须另行设计服务端授权传输，不得仅按种子推测私有规划。
6. **历史与回退**：基线提交 `1aaa7cb`，实现提交 `649f111`（已推送至 `main`）。不修改道路存储、台账与配置格式，相关消费方最低前置版本同步为 `>=1.2.0`。`plaincraft-worldgen-api-1.2.0.jar` 构建产物 SHA256 为 `6fd538c66048240f4dfc99d41bea6b2a7e729eb2d2287ce12008a7f6b27eaa29`，在 `<minecraft-instance>` 验证期间未改动玩家既有存档。

---

## 构建和验证

使用 **JDK 21** 和 **Gradle 8.8**（推荐直接使用仓库自带 Wrapper `./gradlew`）。本前置工程可完全独立构建：

```bash
./gradlew :api:previewContractTest :api:contractJar :api-fabric:devModJar :api-fabric:contractIntermediaryJar :api-fabric:build --console=plain
```

- 正式发行包：`api-fabric/build/libs/plaincraft-worldgen-api-<版本>.jar`
- 无版本号契约件：各子模块 `build/contract/` 目录
  - `api/build/contract/roadweaver-api-contract-named.jar`：Mojang（named）映射编译期契约
  - `api-fabric/build/contract/roadweaver-api-fabric-devmod.jar`：开发期运行 / GameTest 可加载 Mod
  - `api-fabric/build/contract/roadweaver-api-intermediary.jar`：intermediary 映射编译/烟测用 JAR
- 下游工程默认通过 `../plaincraft-worldgen-api` 引用同级仓库，可通过 `-PworldgenApiProjectDir=<路径>` 指定自定义路径。
- `api/` 维护公开 Java 契约，`api-fabric/` 负责 Fabric 打包，需始终保留 `roadweaver_api` 与 `net.shiroha233.roadweaver.api` 兼容边界。发布前请运行 `verifyStandaloneApi` 与 `:api:previewContractTest`，并确保 Git 标签 `v<版本>` 与 `build.gradle` 版本一致。

---

## 历史交接 · 2026-11-23（1.1.2）

1. **改动**：拆分用户说明、版本历史与开发指南，独立迁出 `PlainCraft-Worldgen-API` 仓库。
2. **验证**：构建通过，`verifyStandaloneApi` 输出 `[API-STANDALONE] PASS plaincraft-worldgen-api-1.1.2.jar`。
3. **未验证**：合装新世界的完整预热和实际落块。
4. **负控**：沿用独立验包守卫，未新增接口。
5. **下一步**：API 变动时复测各玩法单装、合装以及缺前置时的加载期报错提示。
6. **历史与回退**：[前置 v1.1.2](https://github.com/My-World-Traveling-the-World/PlainCraft-Worldgen-API/releases/tag/v1.1.2)。
