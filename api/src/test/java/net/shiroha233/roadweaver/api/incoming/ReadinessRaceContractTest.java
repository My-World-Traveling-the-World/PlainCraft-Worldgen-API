package net.shiroha233.roadweaver.api.incoming;

import java.lang.reflect.Proxy;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import net.shiroha233.roadweaver.api.RoadWeaverApi;
import net.shiroha233.roadweaver.api.RoadWeaverBackend;
import net.shiroha233.roadweaver.api.outgoing.GreatWallReadiness;
import net.shiroha233.roadweaver.api.outgoing.GreatWallReadinessRegistry;

/** 用显式屏障交错注册、撤销和换代，无需游戏实例或概率性睡眠。 */
public final class ReadinessRaceContractTest {
    public static void main(String[] args) throws Exception {
        riverResetInvalidatesUnstartedCallbacks();
        riverRemovalInvalidatesUnstartedCallbacks();
        riverReentrantPublicationSupersedesTheOldSnapshot();
        riverLateSubscriptionAndRepeatedPublicationsRemainSupported();
        riverListenerFailureDoesNotStopOtherSubscribers();
        lifecycleRemovalCannotLeakAnInflightRegistration();
        lifecycleReplacementRetiresTheOldRegistration();
        lifecycleReaddingTheSameListenerSurvivesOldCleanup();
        lifecycleFailedPartialRegistrationIsRemoved();
        committedWallStartupRequiresAnExplicitHealthyCurrentProvider();
        System.out.println("READINESS-RACE-CONTRACT PASS tests=10");
    }

    private static void committedWallStartupRequiresAnExplicitHealthyCurrentProvider() {
        var ready = new AtomicBoolean(true);
        var failed = new AtomicBoolean(false);
        class LegacyProvider implements GreatWallReadiness {
            public String ownerId() { return "commit-contract"; }
            public boolean isReady() { return ready.get(); }
            public boolean isTerminalFailure() { return failed.get(); }
            public boolean awaitReady(long timeout) { return isReady(); }
            public String progressSignature() { return "prepared"; }
        }
        var old = GreatWallReadinessRegistry.get();
        if (old != null) throw new AssertionError("契约开始前不应有长城提供方");
        try {
            require(!GreatWallReadinessApi.isStartupCommitted(), "未请求启动不能伪造提交完成");
            GreatWallReadinessRegistry.register(new LegacyProvider());
            require(!GreatWallReadinessApi.isStartupCommitted(), "旧实现的默认方法须保留宽限");
            GreatWallReadinessRegistry.register(new LegacyProvider() {
                @Override public boolean isStartupCommitted() { return true; }
            });
            require(GreatWallReadinessApi.isStartupCommitted(), "显式发布且就绪后应允许道路直接继续");
            ready.set(false);
            require(!GreatWallReadinessApi.isStartupCommitted(), "保护尚未恢复不能放行");
            ready.set(true);
            failed.set(true);
            require(!GreatWallReadinessApi.isStartupCommitted(), "失败优先于提交标记");
            failed.set(false);
            GreatWallReadinessRegistry.register(new LegacyProvider() {
                @Override public boolean isStartupCommitted() { throw new LinkageError("预期的旧接口不匹配"); }
            });
            require(!GreatWallReadinessApi.isStartupCommitted(), "不匹配的提供方不能凭异常获得提交凭据");
        } finally {
            GreatWallReadinessRegistry.unregister("commit-contract");
        }
    }

    private static void riverResetInvalidatesUnstartedCallbacks() throws Exception {
        RiverReadinessApi.clearListenersForTest();
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var received = new CopyOnWriteArrayList<String>();
        RiverReadinessApi.addListener(id -> {
            entered.countDown();
            await(release);
        });
        RiverReadinessApi.addListener(received::add);
        var publication = start(() -> RiverReadinessApi.markReady("old-world"));
        try {
            await(entered);
            RiverReadinessApi.reset();
        } finally {
            release.countDown();
            publication.finish();
        }
        require(received.isEmpty(), "reset 返回后仍交付尚未开始的旧世界通知");
        require(!RiverReadinessApi.isReady(), "reset 后仍显示已就绪");
        RiverReadinessApi.markReady("new-world");
        require(received.equals(List.of("new-world")), "跨世界订阅未保留");
        RiverReadinessApi.clearListenersForTest();
    }

    private static void riverRemovalInvalidatesUnstartedCallbacks() {
        RiverReadinessApi.clearListenersForTest();
        var received = new CopyOnWriteArrayList<String>();
        RiverReadinessListener removed = received::add;
        RiverReadinessApi.addListener(id -> RiverReadinessApi.removeListener(removed));
        RiverReadinessApi.addListener(removed);
        RiverReadinessApi.markReady("streams");
        require(received.isEmpty(), "前一监听器撤销后仍收到旧广播快照");
        RiverReadinessApi.clearListenersForTest();
    }

    private static void riverReentrantPublicationSupersedesTheOldSnapshot() {
        RiverReadinessApi.clearListenersForTest();
        var publishAgain = new AtomicBoolean(true);
        var received = new CopyOnWriteArrayList<String>();
        RiverReadinessApi.addListener(id -> {
            if (publishAgain.getAndSet(false)) {
                RiverReadinessApi.reset();
                RiverReadinessApi.markReady("new-world");
            }
        });
        RiverReadinessApi.addListener(received::add);
        RiverReadinessApi.markReady("old-world");
        require(received.equals(List.of("new-world")), "重入换世界后仍交付旧广播快照");
        RiverReadinessApi.clearListenersForTest();
    }

    private static void riverLateSubscriptionAndRepeatedPublicationsRemainSupported() {
        RiverReadinessApi.clearListenersForTest();
        RiverReadinessApi.markReady("streams");
        var received = new CopyOnWriteArrayList<String>();
        RiverReadinessApi.addListener(received::add);
        RiverReadinessApi.markReady("streams");
        RiverReadinessApi.markReady("streams");
        require(received.equals(List.of("streams", "streams", "streams")), "补发或独立重复广播丢失");
        RiverReadinessApi.clearListenersForTest();
    }

    private static void riverListenerFailureDoesNotStopOtherSubscribers() {
        RiverReadinessApi.clearListenersForTest();
        RiverReadinessApi.addListener(id -> { throw new IllegalStateException("预期的监听器失败"); });
        var received = new CopyOnWriteArrayList<String>();
        RiverReadinessApi.addListener(received::add);
        require(RiverReadinessApi.markReady("streams") == 1, "异常监听器改变成功通知计数");
        require(received.equals(List.of("streams")), "异常监听器阻止后续回调");
        RiverReadinessApi.clearListenersForTest();
    }

    private static void lifecycleRemovalCannotLeakAnInflightRegistration() throws Exception {
        resetLifecycle();
        var backend = new TestBackend(true);
        var listener = new PlanningLifecycleListener() {};
        RoadWeaverApi.installBackend(backend.proxy);
        var registration = start(() -> PlanningLifecycleApi.addListener(listener));
        try {
            await(backend.entered);
            PlanningLifecycleApi.removeListener(listener);
        } finally {
            backend.release.countDown();
            registration.finish();
        }
        require(backend.listeners.isEmpty(), "撤销与在途注册交错后旧后端永久保留监听器");
        resetLifecycle();
    }

    private static void lifecycleReplacementRetiresTheOldRegistration() throws Exception {
        resetLifecycle();
        var oldBackend = new TestBackend(true);
        var newBackend = new TestBackend(false);
        var received = new CopyOnWriteArrayList<String>();
        var listener = new PlanningLifecycleListener() {
            @Override public void onInitialGenerationStart() { received.add("start"); }
        };
        RoadWeaverApi.installBackend(oldBackend.proxy);
        var registration = start(() -> PlanningLifecycleApi.addListener(listener));
        try {
            await(oldBackend.entered);
            RoadWeaverApi.installBackend(newBackend.proxy);
        } finally {
            oldBackend.release.countDown();
            registration.finish();
        }
        require(oldBackend.listeners.isEmpty(), "换代后旧后端仍持有监听器");
        require(newBackend.listeners.size() == 1, "换代后有效监听器没有恰好交付一次");
        for (var subscribed : newBackend.listeners) subscribed.onInitialGenerationStart();
        require(received.equals(List.of("start")), "新后端事件未交付");
        PlanningLifecycleApi.removeListener(listener);
        require(newBackend.listeners.isEmpty(), "新后端注销未生效");
        resetLifecycle();
    }

    private static void lifecycleReaddingTheSameListenerSurvivesOldCleanup() throws Exception {
        resetLifecycle();
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var pauseOnce = new AtomicBoolean(true);
        var listeners = new CopyOnWriteArrayList<PlanningLifecycleListener>();
        RoadWeaverBackend backend = (RoadWeaverBackend) Proxy.newProxyInstance(
                RoadWeaverBackend.class.getClassLoader(), new Class<?>[]{RoadWeaverBackend.class},
                (instance, method, arguments) -> {
                    if (method.getName().equals("addLifecycleListener")) {
                        if (pauseOnce.getAndSet(false)) {
                            entered.countDown();
                            await(release);
                        }
                        listeners.add((PlanningLifecycleListener) arguments[0]);
                    } else if (method.getName().equals("removeLifecycleListener")) {
                        listeners.remove(arguments[0]);
                    }
                    return null;
                });
        RoadWeaverApi.installBackend(backend);
        var listener = new PlanningLifecycleListener() {};
        var registration = start(() -> PlanningLifecycleApi.addListener(listener));
        try {
            await(entered);
            PlanningLifecycleApi.removeListener(listener);
            require(PlanningLifecycleApi.addListener(listener), "重加监听器被拒绝");
        } finally {
            release.countDown();
            registration.finish();
        }
        require(listeners.size() == 1, "旧注册的补撤销误删了重加的新订阅");
        PlanningLifecycleApi.removeListener(listener);
        require(listeners.isEmpty(), "重加的监听器不能撤销");
        resetLifecycle();
    }

    private static void lifecycleFailedPartialRegistrationIsRemoved() {
        resetLifecycle();
        var listeners = new CopyOnWriteArrayList<PlanningLifecycleListener>();
        RoadWeaverBackend backend = (RoadWeaverBackend) Proxy.newProxyInstance(
                RoadWeaverBackend.class.getClassLoader(), new Class<?>[]{RoadWeaverBackend.class},
                (instance, method, arguments) -> {
                    if (method.getName().equals("addLifecycleListener")) {
                        listeners.add((PlanningLifecycleListener) arguments[0]);
                        throw new IllegalStateException("预期的部分注册失败");
                    } else if (method.getName().equals("removeLifecycleListener")) {
                        listeners.remove(arguments[0]);
                    }
                    return null;
                });
        RoadWeaverApi.installBackend(backend);
        require(!PlanningLifecycleApi.addListener(new PlanningLifecycleListener() {}), "后端注册失败未报告");
        require(listeners.isEmpty(), "部分成功后抛异常留下监听器");
        require(PlanningLifecycleApi.pendingCount() == 0, "失败订阅仍在等待后端");
        resetLifecycle();
    }

    private static void resetLifecycle() {
        RoadWeaverApi.installBackend(null);
        PlanningLifecycleApi.clearPendingForTest();
    }

    private static final class TestBackend {
        final List<PlanningLifecycleListener> listeners = new CopyOnWriteArrayList<>();
        final CountDownLatch entered = new CountDownLatch(1);
        final CountDownLatch release;
        final RoadWeaverBackend proxy;

        TestBackend(boolean pauseRegistration) {
            release = new CountDownLatch(pauseRegistration ? 1 : 0);
            proxy = (RoadWeaverBackend) Proxy.newProxyInstance(
                    RoadWeaverBackend.class.getClassLoader(), new Class<?>[]{RoadWeaverBackend.class},
                    (instance, method, arguments) -> {
                        if (method.getName().equals("addLifecycleListener")) {
                            entered.countDown();
                            await(release);
                            listeners.add((PlanningLifecycleListener) arguments[0]);
                        } else if (method.getName().equals("removeLifecycleListener")) {
                            listeners.remove(arguments[0]);
                        }
                        return null;
                    });
        }
    }

    private static Worker start(Runnable action) {
        var failure = new AtomicReference<Throwable>();
        var thread = new Thread(() -> {
            try {
                action.run();
            } catch (Throwable thrown) {
                failure.set(thrown);
            }
        }, "readiness-contract-worker");
        thread.setDaemon(true);
        thread.start();
        return new Worker(thread, failure);
    }

    private record Worker(Thread thread, AtomicReference<Throwable> failure) {
        void finish() throws InterruptedException {
            thread.join(TimeUnit.SECONDS.toMillis(10));
            require(!thread.isAlive(), "并发契约工作线程未结束，疑似锁内调用后端");
            if (failure.get() != null) throw new AssertionError("并发工作线程失败", failure.get());
        }
    }

    private static void await(CountDownLatch latch) {
        try {
            require(latch.await(10, TimeUnit.SECONDS), "未到达预定并发屏障");
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new AssertionError(interrupted);
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
