# 本地源码与整合包启用清单

核对于北京时间 2026 年 12 月 19 日。对应用户指定的 WAYFARING 实例 `mods` 目录，直接启用的 JAR 共 524 个。按模组 ID 对照主源码元数据，并单独核对直接修改上游 JAR 的四个补丁工程。嵌套测试模组、历史备份和服务端烟测驱动均排除。

## 当前未启用的源码

| 源码目录 | 安装状态 | 用途与已有说明 |
| --- | --- | --- |
| `plaincraft-friendsandfoes-stability` | 已禁用 | 铜傀儡动画稳定补丁。补丁和 Friends & Foes 本体均保留 `.disabled` 文件 |
| `plaincraft-tacz-gunsmith-render-safety` | 未安装 | TaCZ 枪械工作台渲染修复。README 已注明归档 |
| `plaincraft-tacz-pack-upgrader` | 未安装 | TaCZ 枪包迁移工具。README 已注明归档 |
| `plaincraft-wings-tacz-punchy-render-compat` | 未安装 | TaCZ / Punchy / Wings 历史兼容层。README 已注明归档 |

这四项保留现状。三份 TaCZ 项目已有归档说明，Friends & Foes 补丁随本体禁用。维护者可据此确认是否继续维护。当前未改变源码、仓库归档状态或安装状态。

## 已生效的上游补丁

| 源码目录 | 安装核对 |
| --- | --- |
| `jecharacters-threadsafe-transformer-patch` | JECharacters `4.5.23+plaincraft.2` 已包含线程局部栈、同步入口和清理逻辑 |
| `plaincraft-c2me-runtime-qos` | 已合入 C2ME；当前 JAR 与本地 QoS 0.3.6 产物逐条目一致 |
| `plaincraft-exposure-lightroom-crash-fix` | 已合入 Exposure；当前 JAR 与本地暗房补丁产物逐条目一致 |
| `plaincraft-ipla-layingitem-guard` | 已合入 IPLA；字节码含 LayingItemEntity 的 instanceof 守卫 |

## 全部源码目录对照

54 个顶层源码目录中，44 个有对应的直接启用模组，4 个补丁已合入上游包，4 个独立项目未启用，2 个道路旧源码目录用于对照。是否加载按文件状态与模组 ID 判定，当前构建是否与安装包逐字节相同需另查部署记录。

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
| `plaincraft-friendsandfoes-stability` | `plaincraft-friendsandfoes-stability` | 已禁用 |
| `plaincraft-great-wall` | `plaincraft_great_wall` | 已启用 |
| `plaincraft-height-6000-patch` | `plaincraft_height_6000_patch` | 已启用 |
| `plaincraft-hyperspeed-lod-cruise` | `plaincraft_hyperspeed_lod_cruise` | 已启用 |
| `plaincraft-integrated-gpu-opencl-compat` | `plaincraft_integrated_gpu_opencl_compat` | 已启用 |
| `plaincraft-ipla-layingitem-guard` | `ipla` | 补丁已合入上游包 |
| `plaincraft-kaleidoscope-compat` | `plaincraft_kaleidoscope_compat` | 已启用 |
| `plaincraft-lithostitched-biome-optimizer` | `plaincraft-lithostitched-biome-optimizer` | 已启用 |
| `plaincraft-localization-fixes` | `plaincraft-localization-fixes` | 已启用 |
| `plaincraft-menu-localization` | `plaincraft-menu-localization` | 已启用 |
| `plaincraft-pack-bootstrap` | `plaincraft_pack_bootstrap` | 已启用 |
| `plaincraft-pocket-repose-stability` | `plaincraft-pocket-repose-stability` | 已启用 |
| `plaincraft-reactivemusic-seasons` | `plaincraft_reactivemusic_seasons` | 已启用 |
| `plaincraft-refined-buckets-frog-model-fix` | `plaincraft_refined_buckets_frog_model_fix` | 已启用 |
| `plaincraft-soundengine-concurrency-guard` | `plaincraft_soundengine_concurrency_guard` | 已启用 |
| `plaincraft-spark-config-menu` | `plaincraft_spark_config_menu` | 已启用 |
| `plaincraft-tacz-gunsmith-render-safety` | `plaincraft_tacz_gunsmith_render_safety` | 未安装 |
| `plaincraft-tacz-pack-upgrader` | `plaincraft_tacz_pack_upgrader` | 未安装 |
| `plaincraft-towns-towers-c2me-compat` | `plaincraft-towns-towers-c2me-compat` | 已启用 |
| `plaincraft-trek-structure-optimizer` | `plaincraft_trek_structure_optimizer` | 已启用 |
| `plaincraft-twilight-teleport-intent-filter` | `plaincraft_twilight_teleport_intent_filter` | 已启用 |
| `plaincraft-voicechat-auth-retry` | `plaincraft-voicechat-auth-retry` | 已启用 |
| `plaincraft-voxy-homeostaticseasons-compat` | `plaincraft_voxy_homeostaticseasons_compat` | 已启用 |
| `plaincraft-wings-tacz-punchy-render-compat` | `plaincraft_wings_tacz_punchy_render_compat` | 未安装 |
| `plaincraft-worldgen-api` | `roadweaver_api` | 已启用 |
| `plaincraft-worldgen-config-menu` | `plaincraft-worldgen-config-menu` | 已启用 |
| `punchy-third-person` | `plaincraft_punchy_third_person` | 已启用 |
| `roadweaver` | `roadweaver` | 旧版对照源码，正式开发包来自 roadweaver-next |
| `roadweaver-next` | `roadweaver` | 已启用 |
| `RoadWeaver原版仓库` | `roadweaver` | 旧版对照源码，正式开发包来自 roadweaver-next |
| `streams-reflowing-src` | `streamsreflowing` | 已启用 |
| `tanshugetrees` | `tanshugetrees` | 已启用 |
| `vss-horizon` | `vss` | 已启用 |
| `wings-ac` | `wings_ac` | 已启用。元数据 modId 由 gradle.properties 展开 |
| `world-alive-patch` | `plaincraft_world_alive_optimized` | 已启用 |

## 部署约定

每次部署先核对当前启用的模组 ID，只替换已启用的对应发行包。`.disabled`、`.bak` 和未安装项目保留现状。相同版本号的重新构建以完整 SHA-256 为准。回滚压缩包放在实例 `mods` 目录之外，隔离服当前保持暂停。
