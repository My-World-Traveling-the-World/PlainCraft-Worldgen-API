# 本地源码与整合包启用清单

2027 年 1 月 2 日按 `WAYFARING123457` 实例的 517 个启用 JAR 更新。核对依据包括模组 ID、实际安装文件和补丁入口。表中版本反映本次盘点，构建产物的精确对应关系见各次部署记录。

## 当前未安装的可选源码

| 源码目录 | 安装状态 | 用途与已有说明 |
| --- | --- | --- |
| `plaincraft-tacz-gunsmith-render-safety` | 未安装 | TaCZ 枪械工作台渲染修复。维护者确认可选，暂缓处理 |
| `plaincraft-tacz-pack-upgrader` | 未安装 | TaCZ 枪包迁移工具。维护者确认可选，暂缓处理 |
| `plaincraft-wings-tacz-punchy-render-compat` | 未安装 | TaCZ / Punchy / Wings 历史兼容层。维护者确认可选，暂缓处理 |

2026 年 12 月 19 日，维护者确认这三项暂不处理，不计当前开发、构建和部署待办。README 的既有归档标记保留作历史说明。

## 已停止维护

`plaincraft-friendsandfoes-stability` 停止维护，本地源码已由维护者手动删除，本轮核实目录已不存在。后续不再安排构建与部署。此前安装盘点记录补丁及 Friends & Foes 本体均为 `.disabled`，该记录保留作历史依据。

## 已生效的上游补丁

| 源码目录 | 安装核对 |
| --- | --- |
| `jecharacters-threadsafe-transformer-patch` | JECharacters `4.5.23+plaincraft.2` 已包含线程局部栈、同步入口和清理逻辑 |
| `plaincraft-c2me-runtime-qos` | 已合入 C2ME，当前安装件标记为 QoS 0.3.8 |
| `plaincraft-exposure-lightroom-crash-fix` | 已合入 Exposure；当前 JAR 与本地暗房补丁产物逐条目一致 |
| `plaincraft-horseshoes` | 已合入 Horseshoes 1.3.3，搬运时马掌 NBT 读写使用实体所在世界的注册表 |
| `plaincraft-ipla-layingitem-guard` | 已合入 IPLA；字节码含 LayingItemEntity 的 instanceof 守卫 |
| `plaincraft-scalablelux-queue-patch` | 已合入 ScalableLux，当前安装件标记为 `plaincraft.queues.1` |

## 全部源码目录对照

下表覆盖 57 个源码目录。其中 48 个对应直接启用模组，6 个生成上游修改包，3 个 TaCZ 可选项目未安装。

道路开发、构建和回归统一使用 `roadweaver-next`，运行时模组 ID 仍为 `roadweaver`。旧版与原版两个对照工程均已归档。原 `plaincraft-voxy-homeostaticseasons-compat` 独立工程的五项功能均已迁入 `voxy-local`，本机使用一个 Voxy 本体。

| 源码目录 | 对应 ID 或用途 | 当前状态 |
| --- | --- | --- |
| `diorama` | `diorama` | 已启用 |
| `golden-erdtree-sanctuary` | `plaincraft_erdtree_sanctuary` | 已启用 |
| `holy-name-city` | `ac_nailong_1` | 已启用 |
| `immersive-eating-fabric` | `food` | 已启用 |
| `immortalers-delight` | `immortalers_delight` | 已启用 |
| `jecharacters-threadsafe-transformer-patch` | `jecharacters` | 补丁已合入上游包 |
| `kaleidoscope-grilling` | `kaleidoscope_grilling` | 已启用 |
| `lithostitched-c2me-opencl-compat` | `lithostitched-c2me-opencl-compat` | 已启用 |
| `plaincraft-adorable-hamster-food-stack-fix` | `plaincraft_adorable_hamster_food_stack_fix` | 已启用 |
| `plaincraft-autotune` | `plaincraft-autotune` | 已启用 |
| `plaincraft-blocking-chunk-call-safety` | `plaincraft_blocking_chunk_call_safety` | 已启用 |
| `plaincraft-c2me-runtime-qos` | `c2me` | 补丁已合入上游包 |
| `plaincraft-chunky-autogen` | `plaincraft-chunky-autogen` | 已启用 |
| `plaincraft-client-input-safety` | `plaincraft_client_input_safety` | 已启用 |
| `plaincraft-e33chat-foreground-compat` | `plaincraft_e33chat_foreground_compat` | 已启用 |
| `plaincraft-erdtree-sapling` | `plaincraft_erdtree_sapling` | 已启用 |
| `plaincraft-exploration-map-nostall` | `plaincraft_exploration_map_nostall` | 已启用 |
| `plaincraft-exposure-lightroom-crash-fix` | `exposure` | 补丁已合入上游包 |
| `plaincraft-fastmove-playeranimator-compat` | `plaincraft-fastmove-playeranimator-compat` | 已启用 |
| `plaincraft-fieldguide-etf-compat` | `plaincraft_fieldguide_etf_compat` | 已启用 |
| `plaincraft-great-wall` | `plaincraft_great_wall` | 已启用 |
| `plaincraft-height-6000-patch` | `plaincraft_height_6000_patch` | 已启用 |
| `plaincraft-hyperspeed-lod-cruise` | `plaincraft_hyperspeed_lod_cruise` | 已启用 |
| `plaincraft-integrated-gpu-opencl-compat` | `plaincraft_integrated_gpu_opencl_compat` | 已启用 |
| `plaincraft-horseshoes` | `horseshoes` | 补丁已合入上游包 |
| `plaincraft-ipla-layingitem-guard` | `ipla` | 补丁已合入上游包 |
| `plaincraft-kaleidoscope-compat` | `plaincraft_kaleidoscope_compat` | 已启用 |
| `plaincraft-lithostitched-biome-optimizer` | `plaincraft-lithostitched-biome-optimizer` | 已启用 |
| `plaincraft-localization-fixes` | `plaincraft-localization-fixes` | 已启用 |
| `plaincraft-menu-localization` | `plaincraft-menu-localization` | 已启用 |
| `plaincraft-muonium-quiet` | `plaincraft-muonium-quiet` | 已启用 |
| `plaincraft-pack-bootstrap` | `plaincraft_pack_bootstrap` | 已启用 |
| `plaincraft-pocket-repose-stability` | `plaincraft-pocket-repose-stability` | 已启用 |
| `plaincraft-reactivemusic-seasons` | `plaincraft_reactivemusic_seasons` | 已启用 |
| `plaincraft-refined-buckets-frog-model-fix` | `plaincraft_refined_buckets_frog_model_fix` | 已启用 |
| `plaincraft-scalablelux-queue-patch` | `scalablelux` | 补丁已合入上游包 |
| `plaincraft-soundengine-concurrency-guard` | `plaincraft_soundengine_concurrency_guard` | 已启用 |
| `plaincraft-spark-config-menu` | `plaincraft_spark_config_menu` | 已启用 |
| `plaincraft-tacz-gunsmith-render-safety` | `plaincraft_tacz_gunsmith_render_safety` | 未安装 |
| `plaincraft-tacz-pack-upgrader` | `plaincraft_tacz_pack_upgrader` | 未安装 |
| `plaincraft-towns-towers-c2me-compat` | `plaincraft-towns-towers-c2me-compat` | 已启用 |
| `plaincraft-trek-structure-optimizer` | `plaincraft_trek_structure_optimizer` | 已启用 |
| `plaincraft-twilight-teleport-intent-filter` | `plaincraft_twilight_teleport_intent_filter` | 已启用 |
| `plaincraft-voicechat-auth-retry` | `plaincraft-voicechat-auth-retry` | 已启用 |
| `plaincraft-wings-tacz-punchy-render-compat` | `plaincraft_wings_tacz_punchy_render_compat` | 未安装 |
| `plaincraft-worldgen-api` | `roadweaver_api` | 已启用 |
| `plaincraft-worldgen-config-menu` | `plaincraft-worldgen-config-menu` | 已启用 |
| `punchy-third-person` | `plaincraft_punchy_third_person` | 已启用 |
| `roadweaver-next` | `roadweaver` | 已启用 |
| `seasonblend` | `seasonblend` | 已启用 |
| `streams-reflowing-src` | `streamsreflowing` | 已启用 |
| `tanshugetrees` | `tanshugetrees` | 已启用 |
| `trade_post` | `tradepost` | 已启用 |
| `voxy-local` | `voxy` | 已启用，含维度、释放、季节、空叶和线程调度修复 |
| `vss-horizon` | `vss` | 已启用 |
| `wings-ac` | `wings_ac` | 已启用。元数据 modId 由 gradle.properties 展开 |
| `world-alive-patch` | `plaincraft_world_alive_optimized` | 已启用 |

## 部署约定

每次部署先核对当前启用的模组 ID，只替换已启用的对应发行包。`.disabled`、`.bak` 和未安装项目保留现状。相同版本号的重新构建以完整 SHA-256 为准。回滚压缩包放在实例 `mods` 目录之外，隔离服当前保持暂停。
