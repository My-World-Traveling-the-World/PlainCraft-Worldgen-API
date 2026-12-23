package net.shiroha233.roadweaver.api.outgoing;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.shiroha233.roadweaver.api.incoming.ChunkyRuntimeApi;
import net.shiroha233.roadweaver.api.incoming.CruiseSignalsApi;
import net.shiroha233.roadweaver.api.incoming.GreatWallReadinessApi;
import net.shiroha233.roadweaver.api.incoming.ReadinessState;

/** 无游戏实例执行公开契约，证明世界隔离、不可变快照及订阅撤销。 */
public final class WorldgenPreviewContractTest {
    private static int checks;

    public static void main(String[] args) {
        previewSnapshotsAndRegistration();
        previewListenerLifecycle();
        overlaySnapshotsAndRegistration();
        loadSnapshotSourcesAreImmutable();
        diagnosticsAndBusySkipBrokenProviders();
        readinessStatesRetainTheirMeaning();
        System.out.println("PREVIEW-CONTRACT PASS checks=" + checks);
    }

    private static void previewSnapshotsAndRegistration() {
        Object currentWorld = new Object();
        Object nextWorld = new Object();
        var writes = new ArrayList<WorldgenPreviewApi.Run>();
        writes.add(new WorldgenPreviewApi.Run(15, 0, -60, -59, "minecraft:air"));
        var snapshot = new WorldgenPreviewApi.Chunk(WorldgenPreviewApi.State.READY,
                WorldgenPreviewApi.Fidelity.BLOCKS, "v1", writes);
        writes.clear();
        require(snapshot.runs().size() == 1, "调用方清表不能改已发布结果");
        expect(UnsupportedOperationException.class, () -> snapshot.runs().clear());

        WorldgenPreviewApi.Provider provider = (world, x, z) -> world == currentWorld
                ? snapshot : WorldgenPreviewApi.Chunk.unavailable();
        WorldgenPreviewApi.register("contract", provider);
        WorldgenPreviewApi.register("contract", provider);
        expect(IllegalStateException.class, () -> WorldgenPreviewApi.register("contract",
                (world, x, z) -> WorldgenPreviewApi.Chunk.unavailable()));
        require(WorldgenPreviewApi.peek("contract", currentWorld, -1, 0) == snapshot,
                "重复或冲突注册改变了原提供方");
        require(WorldgenPreviewApi.peek("contract", nextWorld, -1, 0).state()
                == WorldgenPreviewApi.State.UNAVAILABLE, "跨世界串计划");
        require(WorldgenPreviewApi.peek("missing", currentWorld, 0, 0).state()
                == WorldgenPreviewApi.State.UNAVAILABLE, "未安装不能冒充空计划");

        WorldgenPreviewApi.register("broken-contract", (world, x, z) -> {
            throw new IllegalStateException("契约测试的提供方失败");
        });
        expect(IllegalStateException.class,
                () -> WorldgenPreviewApi.peek("broken-contract", currentWorld, 0, 0));
        WorldgenPreviewApi.register("null-contract", (world, x, z) -> null);
        expect(NullPointerException.class,
                () -> WorldgenPreviewApi.peek("null-contract", currentWorld, 0, 0));
    }

    private static void previewListenerLifecycle() {
        Object world = new Object();
        var received = new ArrayList<Object>();
        WorldgenPreviewApi.Listener listener = (current, x, z) -> received.add(current);
        WorldgenPreviewApi.Listener broken = (current, x, z) -> {
            throw new IllegalStateException("契约测试的完成通知失败");
        };
        WorldgenPreviewApi.Listener incompatible = (current, x, z) -> {
            throw new NoSuchMethodError("契约测试的完成通知版本失配");
        };
        WorldgenPreviewApi.addListener(broken);
        WorldgenPreviewApi.addListener(incompatible);
        WorldgenPreviewApi.addListener(listener);
        WorldgenPreviewApi.addListener(listener);
        try {
            WorldgenPreviewApi.completed(world, 1, 2);
            require(received.equals(List.of(world)), "失败订阅阻断后续通知或同订阅重复通知");
            WorldgenPreviewApi.removeListener(listener);
            WorldgenPreviewApi.removeListener(broken);
            WorldgenPreviewApi.removeListener(incompatible);
            WorldgenPreviewApi.completed(world, 1, 2);
            require(received.size() == 1, "撤销仍通知");
        } finally {
            WorldgenPreviewApi.removeListener(listener);
            WorldgenPreviewApi.removeListener(broken);
            WorldgenPreviewApi.removeListener(incompatible);
        }
    }

    private static void overlaySnapshotsAndRegistration() {
        Object currentWorld = new Object();
        Object nextWorld = new Object();
        require(RoadOverlayApi.peek(currentWorld, 0, 0, 16, 16, 2).state()
                == RoadOverlayApi.State.UNAVAILABLE, "未装道路冒充空地图");
        require(!RoadOverlayApi.isAllowed(currentWorld), "未注册提供方时放行地图权限");
        var points = new ArrayList<RoadOverlayApi.Point>();
        points.add(new RoadOverlayApi.Point(1, 90, 2));
        points.add(new RoadOverlayApi.Point(2, 91, 2));
        var line = new RoadOverlayApi.Line(RoadOverlayApi.Kind.BRIDGE, points);
        points.clear();
        require(line.points().size() == 2, "地图中心线未冻结");
        expect(UnsupportedOperationException.class, () -> line.points().clear());
        var lines = new ArrayList<>(List.of(line));
        var snapshot = new RoadOverlayApi.Snapshot(RoadOverlayApi.State.READY, 7, true, lines);
        lines.clear();
        require(snapshot.lines().equals(List.of(line)), "地图快照未冻结");
        expect(UnsupportedOperationException.class, () -> snapshot.lines().clear());

        RoadOverlayApi.Provider provider = (world, x, z, maxX, maxZ, budget) -> {
            if (world == currentWorld) return snapshot;
            if (world == nextWorld) return RoadOverlayApi.Snapshot.unavailable();
            throw new IllegalStateException("契约测试的地图查询失败");
        };
        Predicate<Object> permission = player -> player == currentWorld;
        RoadOverlayApi.register(provider, permission);
        require(RoadOverlayApi.peek(currentWorld, 0, 0, 16, 16, 2).truncated(), "预算标记未传递");
        require(RoadOverlayApi.peek(nextWorld, 0, 0, 16, 16, 2).state()
                == RoadOverlayApi.State.UNAVAILABLE, "地图接口跨世界");
        require(RoadOverlayApi.isAllowed(currentWorld) && !RoadOverlayApi.isAllowed(nextWorld),
                "地图权限未复用");
        expect(IllegalStateException.class, () -> RoadOverlayApi.register(
                (world, x, z, maxX, maxZ, budget) -> RoadOverlayApi.Snapshot.unavailable(), player -> true));
        require(RoadOverlayApi.peek(currentWorld, 0, 0, 16, 16, 2) == snapshot,
                "冲突注册替换了原提供方");
        require(!RoadOverlayApi.isAllowed(nextWorld), "冲突注册替换了原权限");
        RoadOverlayApi.register(provider, player -> player == nextWorld);
        require(!RoadOverlayApi.isAllowed(currentWorld) && RoadOverlayApi.isAllowed(nextWorld),
                "同提供方不能刷新权限");
        expect(NullPointerException.class, () -> RoadOverlayApi.register(provider, null));
        require(RoadOverlayApi.isAllowed(nextWorld), "无效注册污染了已有权限");
        expect(IllegalStateException.class, () -> RoadOverlayApi.peek(new Object(), 0, 0, 16, 16, 2));
        expect(IllegalArgumentException.class, () -> RoadOverlayApi.peek(currentWorld, 0, 0, 16, 16, 1));
        RoadOverlayApi.register(provider, player -> {
            throw new IllegalStateException("契约测试的权限查询失败");
        });
        expect(IllegalStateException.class, () -> RoadOverlayApi.isAllowed(currentWorld));
        RoadOverlayApi.register(provider, permission);
    }

    private static void loadSnapshotSourcesAreImmutable() {
        var names = new ArrayList<>(List.of("contract"));
        var snapshot = new RoadLoadSnapshot(false, null, -1, -1,
                false, false, false, false, names);
        names.clear();
        require(snapshot.sources().equals(List.of("contract")), "构造参数改变了已发布负载快照");
        expect(UnsupportedOperationException.class, () -> snapshot.sources().clear());
        require(RoadLoadSnapshot.EMPTY.sources().isEmpty(), "空快照出现提供方");
    }

    private static void diagnosticsAndBusySkipBrokenProviders() {
        boolean[] failOwner = {false};
        ChunkyRuntimeRegistry.register(new ChunkyRuntime() {
            @Override
            public String ownerId() {
                if (failOwner[0]) throw new IllegalStateException("owner 读取失败");
                return "contract-chunky";
            }

            @Override
            public boolean hasActiveTasks() {
                return false;
            }

            @Override
            public boolean reloadSettings() {
                return false;
            }
        });
        failOwner[0] = true;
        require(ChunkyRuntimeApi.describe().contains("<failed:"), "Chunky 诊断泄漏 owner 异常");
        ChunkyRuntimeRegistry.unregister("contract-chunky");

        failOwner[0] = false;
        CruiseSignalsRegistry.register(new CruiseSignals() {
            @Override
            public String ownerId() {
                if (failOwner[0]) throw new LinkageError("owner 链接失败");
                return "contract-cruise";
            }

            @Override
            public boolean cpuProtectionActive() {
                return false;
            }

            @Override
            public int sodiumBuilderThreadLimit() {
                return -1;
            }

            @Override
            public String resourceStageName() {
                return null;
            }
        });
        failOwner[0] = true;
        require(CruiseSignalsApi.describe().contains("<failed:"), "巡航诊断泄漏 owner 异常");
        CruiseSignalsRegistry.unregister("contract-cruise");

        failOwner[0] = false;
        GreatWallReadinessRegistry.register(new GreatWallReadiness() {
            @Override
            public String ownerId() {
                if (failOwner[0]) throw new IllegalStateException("owner 读取失败");
                return "contract-wall";
            }

            @Override
            public boolean isReady() {
                return false;
            }

            @Override
            public boolean awaitReady(long timeoutMillis) {
                return false;
            }

            @Override
            public String progressSignature() {
                return null;
            }
        });
        failOwner[0] = true;
        require(GreatWallReadinessApi.describe().contains("<failed:"), "长城诊断泄漏 owner 异常");
        GreatWallReadinessRegistry.unregister("contract-wall");

        RoadLoadSignals broken = new RoadLoadSignals() {
            @Override
            public String ownerId() {
                return "broken-load";
            }

            @Override
            public LoadKind kind() {
                throw new IllegalStateException("类别读取失败");
            }

            @Override
            public boolean busy() {
                throw new IllegalStateException("忙碌读取失败");
            }
        };
        RoadLoadSignals valid = new RoadLoadSignals() {
            @Override
            public String ownerId() {
                return "valid-load";
            }

            @Override
            public LoadKind kind() {
                return LoadKind.PREGENERATION;
            }

            @Override
            public boolean busy() {
                return true;
            }
        };
        var snapshot = new RoadLoadSnapshot(false, null, -1, -1,
                false, false, false, false, List.of());
        require(snapshot.busy(LoadKind.PREGENERATION, List.of(broken, valid)),
                "坏负载源阻断了后续忙碌源");
        require(!snapshot.busy(LoadKind.CRUISE, List.of(broken, valid)),
                "负载类别判断错误");
    }

    private static void readinessStatesRetainTheirMeaning() {
        require(ReadinessState.READY.canStart() && !ReadinessState.READY.shouldWait(), "就绪状态语义漂移");
        require(!ReadinessState.NOT_STARTED.canStart() && !ReadinessState.NOT_STARTED.shouldWait(),
                "未请求状态语义漂移");
        require(!ReadinessState.IN_PROGRESS.canStart() && ReadinessState.IN_PROGRESS.shouldWait(),
                "规划中状态语义漂移");
        require(!ReadinessState.BLOCKED.canStart() && ReadinessState.BLOCKED.shouldWait(), "前置等待状态语义漂移");
        require(!ReadinessState.UNKNOWN.canStart() && !ReadinessState.UNKNOWN.shouldWait(), "未知状态语义漂移");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        checks++;
    }

    private static void expect(Class<? extends Throwable> expected, Runnable action) {
        try {
            action.run();
        } catch (Throwable failure) {
            if (!expected.isInstance(failure)) throw new AssertionError("异常类型错误", failure);
            checks++;
            return;
        }
        throw new AssertionError("应抛出 " + expected.getSimpleName());
    }
}
