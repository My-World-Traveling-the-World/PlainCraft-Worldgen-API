# 可编译集成示例

以下示例全部基于 `PlainCraft Worldgen API 1.3.0` 的实际公开签名编写，可直接用于对应项目的接入参考。

---

## 1. 下游 Gradle 与 `fabric.mod.json` 配置

### `build.gradle`（Mojang `named` 映射工程）

```groovy
dependencies {
    def apiDir = rootProject.file(
        providers.gradleProperty('worldgenApiProjectDir')
            .orElse('../plaincraft-worldgen-api')
            .get()
    )

    compileOnly files(new File(apiDir, 'api/build/contract/roadweaver-api-contract-named.jar'))
    testImplementation files(new File(apiDir, 'api/build/contract/roadweaver-api-contract-named.jar'))
    modLocalRuntime files(new File(apiDir, 'api-fabric/build/contract/roadweaver-api-fabric-devmod.jar'))
}
```

### `fabric.mod.json`

```json
{
  "schemaVersion": 1,
  "id": "example_worldgen_addon",
  "version": "${version}",
  "depends": {
    "roadweaver_api": ">=1.3.0",
    "fabricloader": ">=0.16.10",
    "minecraft": "~1.21.1",
    "java": ">=21"
  }
}
```

---

## 2. 河流就绪广播与订阅（`RiverReadinessBroadcast` / `RiverReadinessApi`）

### 河流提供方（广播与停服重置）

```java
package com.example.rivers;

import net.shiroha233.roadweaver.api.outgoing.RiverReadinessBroadcast;

public final class ExampleRiverLifecycle {
    public static void onRiverPlatesPrewarmed() {
        // 河流板块落地后发布就绪；可跨存档重复调用
        int notified = RiverReadinessBroadcast.publishReady(RiverReadinessBroadcast.PROVIDER_STREAMS);
    }

    public static void onServerStopping() {
        // 停服时清除就绪标记，避免下一存档误判；订阅方列表会保留
        RiverReadinessBroadcast.reset();
    }
}
```

### 依赖河流的消费方（订阅与晚订阅安全处理）

```java
package com.example.wall;

import net.shiroha233.roadweaver.api.incoming.RiverReadinessApi;
import net.shiroha233.roadweaver.api.incoming.RiverReadinessListener;

public final class ExampleRiverSubscriber {
    public static void register() {
        RiverReadinessListener listener = providerId -> {
            try {
                // 在此处触发依赖河流的后续预热（需按存档自行幂等）
                onRiversReady(providerId);
            } catch (Throwable ignored) {
                // 避免回调异常影响广播方或其他监听器
            }
        };
        // 若注册时河流已就绪，会立即补发一次 onRiversReady
        RiverReadinessApi.addListener(listener);
    }

    private static void onRiversReady(String providerId) {
        // 消费河流就绪信号
    }
}
```

---

## 3. 长城就绪提供方与消费方（`GreatWallReadiness` / `GreatWallReadinessApi`）

### 提供方注册

```java
package com.example.wall;

import net.shiroha233.roadweaver.api.outgoing.GreatWallReadiness;
import net.shiroha233.roadweaver.api.outgoing.GreatWallReadinessRegistry;

public final class ExampleGreatWallReadiness implements GreatWallReadiness {
    public static void register() {
        GreatWallReadinessRegistry.register(new ExampleGreatWallReadiness());
    }

    @Override
    public String ownerId() {
        return "great-wall";
    }

    @Override
    public boolean isReady() {
        return false; // 替换为真实的非阻塞状态检查（不得抛异常）
    }

    @Override
    public boolean isTerminalFailure() {
        return false; // 仅当确认本世界永不就绪时返回 true
    }

    @Override
    public boolean awaitReady(long timeoutMillis) {
        return timeoutMillis <= 0 ? isReady() : false;
    }

    @Override
    public String progressSignature() {
        // 绝不要包含墙钟耗时！出错或无信号返回 null
        return "stage=prewarm,done=0";
    }
}
```

### 消费方查询

```java
package com.example.roads;

import net.shiroha233.roadweaver.api.incoming.GreatWallReadinessApi;

public final class ExampleWallGateCheck {
    public static boolean canStartRoads() {
        if (!GreatWallReadinessApi.isLinked()) {
            return true; // 未装长城提供方时按本地存在性策略放行
        }
        if (GreatWallReadinessApi.isTerminalFailure()) {
            return false;
        }
        return GreatWallReadinessApi.isReady();
    }
}
```

---

## 4. 运行时负载信号提供方（`RoadLoadSignals` + `CruiseSignals` + `ChunkyRuntime`）

```java
package com.example.load;

import net.shiroha233.roadweaver.api.outgoing.ChunkyRuntime;
import net.shiroha233.roadweaver.api.outgoing.ChunkyRuntimeRegistry;
import net.shiroha233.roadweaver.api.outgoing.CruiseSignals;
import net.shiroha233.roadweaver.api.outgoing.CruiseSignalsRegistry;
import net.shiroha233.roadweaver.api.outgoing.LoadKind;
import net.shiroha233.roadweaver.api.outgoing.RoadLoadSignals;
import net.shiroha233.roadweaver.api.outgoing.RoadLoadSignalsRegistry;

public final class ExampleLoadProviders {
    public static void registerAll() {
        RoadLoadSignalsRegistry.register(new RoadLoadSignals() {
            @Override
            public String ownerId() {
                return "example-pregen";
            }

            @Override
            public LoadKind kind() {
                return LoadKind.PREGENERATION;
            }

            @Override
            public boolean busy() {
                return false; // 必须无锁、非阻塞
            }

            @Override
            public int recommendedThreadsFor(String consumerId, int currentThreads) {
                if (CONSUMER_ROAD.equals(consumerId)) {
                    return Math.max(1, currentThreads / 2);
                }
                return -1; // 对其他消费者无建议
            }
        });

        CruiseSignalsRegistry.register(new CruiseSignals() {
            @Override
            public String ownerId() {
                return "example-cruise";
            }

            @Override
            public boolean cpuProtectionActive() {
                return false;
            }

            @Override
            public int sodiumBuilderThreadLimit() {
                return -1; // CruiseSignalsApi.NO_OPINION
            }

            @Override
            public String resourceStageName() {
                return "NORMAL";
            }
        });

        ChunkyRuntimeRegistry.register(new ChunkyRuntime() {
            @Override
            public String ownerId() {
                return "example-chunky";
            }

            @Override
            public boolean hasActiveTasks() {
                return false;
            }

            @Override
            public boolean reloadSettings() {
                return true;
            }
        });
    }
}
```

---

## 5. 结构占地预留与路网操作（`StructureReservationApi` / `RoadNetworkApi`）

```java
package com.example.structures;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.shiroha233.roadweaver.api.RoadNetworkApi;
import net.shiroha233.roadweaver.api.RoadWeaverApi;
import net.shiroha233.roadweaver.api.incoming.StructureReservationApi;

public final class ExampleStructureIntegration {
    public static void beforePlaceGiantFeature(ServerLevel level, String templatePath, BlockPos center) {
        if (RoadWeaverApi.hasCapability(RoadWeaverApi.CAP_STRUCTURE_RESERVATION)) {
            boolean reserved = StructureReservationApi.reserve(
                    level, templatePath, center, new int[]{0, 0}, -1);
            // reserved == true 表示已成功发布非空占地保护
        }
    }

    public static void onChunkUnload(ServerLevel level, ChunkPos chunk) {
        StructureReservationApi.releaseChunk(level, chunk);
    }

    public static void linkOutposts(ServerLevel level, BlockPos outpostA, BlockPos outpostB) {
        RoadNetworkApi.registerStructureEndpoint(level, outpostA, "example:outpost", false);
        RoadNetworkApi.ensureConnection(level, outpostA, outpostB, false);
    }
}
```

---

## 6. 规划生命周期监听与区域就绪协调（`PlanningLifecycleApi` / `PlanningReadinessApi`）

```java
package com.example.coordinator;

import net.minecraft.server.level.ServerLevel;
import net.shiroha233.roadweaver.api.RoadWeaverApi;
import net.shiroha233.roadweaver.api.incoming.PlanningLifecycleApi;
import net.shiroha233.roadweaver.api.incoming.PlanningLifecycleListener;
import net.shiroha233.roadweaver.api.incoming.PlanningReadinessApi;
import net.shiroha233.roadweaver.api.incoming.ReadinessState;

public final class ExampleCoordinator {
    public static void initLifecycle() {
        PlanningLifecycleApi.addListener(new PlanningLifecycleListener() {
            @Override
            public void onInitialGenerationStart() {
                // 服务端线程触发：进入低抢占模式
            }

            @Override
            public void onInitialGenerationEnd(InitialGenerationSummary summary) {
                // summary.roadsRequested(), summary.roadsBuilt(), summary.roadsFailed(), summary.elapsedMillis()
            }
        });
    }

    public static boolean tryStartChunkyRegion(ServerLevel level, int regionX, int regionZ) {
        if (!RoadWeaverApi.isAvailable()) {
            return true; // 道路不可用时不阻塞
        }
        ReadinessState state = PlanningReadinessApi.requestRegion(level, regionX, regionZ);
        if (state.canStart() || state == ReadinessState.UNKNOWN) {
            PlanningReadinessApi.markRegionDispatched(level, regionX, regionZ);
            return true;
        }
        return !state.shouldWait();
    }
}
```

---

## 7. 只读远景与三维道路地图（`WorldgenPreviewApi` / `RoadOverlayApi`）

```java
package com.example.visuals;

import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.shiroha233.roadweaver.api.outgoing.RoadOverlayApi;
import net.shiroha233.roadweaver.api.outgoing.WorldgenPreviewApi;

public final class ExamplePreviewAndOverlay {
    public static void registerPreviewAndListener() {
        WorldgenPreviewApi.register("example_feature", (world, chunkX, chunkZ) -> {
            if (!(world instanceof ServerLevel)) {
                return WorldgenPreviewApi.Chunk.unavailable();
            }
            var runs = List.of(new WorldgenPreviewApi.Run(8, 8, 64, 65, "minecraft:stone_bricks"));
            return new WorldgenPreviewApi.Chunk(
                    WorldgenPreviewApi.State.READY,
                    WorldgenPreviewApi.Fidelity.GEOMETRY,
                    "rev-1",
                    runs
            );
        });

        WorldgenPreviewApi.addListener((world, chunkX, chunkZ) -> {
            // 仅实际落块完成后到达；在此记录待刷新区块并在自身预算内处理
        });
    }

    public static WorldgenPreviewApi.Chunk peekRoads(ServerLevel level, int chunkX, int chunkZ) {
        return WorldgenPreviewApi.peek("roads", level, chunkX, chunkZ);
    }

    public static RoadOverlayApi.Snapshot peekOverlay(ServerLevel level, ServerPlayer player,
                                                       int minX, int minZ, int maxX, int maxZ) {
        if (!RoadOverlayApi.isAllowed(player)) {
            return RoadOverlayApi.Snapshot.unavailable();
        }
        return RoadOverlayApi.peek(level, minX, minZ, maxX, maxZ, 4096);
    }
}
```
