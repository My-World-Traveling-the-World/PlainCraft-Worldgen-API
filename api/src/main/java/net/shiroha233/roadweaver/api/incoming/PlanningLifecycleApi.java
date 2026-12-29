/* 文件职责：我们暴露给别的 mod 的规划生命周期订阅：注册/派发/注销监听器。 */
package net.shiroha233.roadweaver.api.incoming;

import java.util.ArrayList;
import java.util.List;

import net.shiroha233.roadweaver.api.RoadWeaverApi;
import net.shiroha233.roadweaver.api.RoadWeaverBackend;

/**
 * 注册初始生成阶段回调，并在道路后端安装或替换时绑定有效订阅。
 *
 * <p>在模组初始化时登记监听器：</p>
 * <pre>
 * PlanningLifecycleApi.addListener(new PlanningLifecycleListener() {
 *     &#64;Override public void onInitialGenerationStart() { ... }
 *     &#64;Override public void onInitialGenerationEnd(InitialGenerationSummary s) { ... }
 * });
 * </pre>
 *
 * <p>Fabric 对契约前置的依赖不能保证道路后端先于消费方初始化，因此后端缺席时保留
 * 订阅，安装时补注册，卸载时恢复待绑定状态。替换后端会迁移有效订阅，旧绑定随之失效。
 * 外部后端和监听器始终在注册表锁外执行，支持回调中注销或重新绑定。</p>
 */
public final class PlanningLifecycleApi {

    private static final Object LOCK = new Object();
    private static final List<Subscription> SUBSCRIPTIONS = new ArrayList<>();
    private static final System.Logger LOGGER = System.getLogger(PlanningLifecycleApi.class.getName());

    private PlanningLifecycleApi() {
    }

    /**
     * 注册监听器。
     *
     * <p>后端已注入时立即注册；未注入时<b>排队</b>，等 {@link RoadWeaverApi#installBackend}
     * 之后自动补注册。同一实例在注销前重复登记沿用原订阅，排队和绑定期间也适用。</p>
     *
     * @return {@code true} 表示<b>已被接受</b>（立即注册成功，或已排队等待补注册）；
     *         {@code false} 仅当传入 {@code null}，或后端在注册时抛异常
     */
    public static boolean addListener(PlanningLifecycleListener listener) {
        if (listener == null) {
            return false;
        }
        Delivery delivery;
        synchronized (LOCK) {
            if (findInstance(listener) != null) return true;
            Subscription subscription = new Subscription(listener);
            SUBSCRIPTIONS.add(subscription);
            RoadWeaverBackend backend = RoadWeaverApi.backend();
            delivery = backend == null ? null : attach(subscription, backend);
        }
        return delivery == null || deliver(delivery);
    }

    private static Subscription findInstance(PlanningLifecycleListener listener) {
        for (Subscription subscription : SUBSCRIPTIONS) {
            if (subscription.listener == listener) return subscription;
        }
        return null;
    }

    /**
     * 优先注销同一实例，未找到时兼容旧调用方，注销首个 equals 匹配项。
     * 尚未通过绑定有效性检查的回调失效，已经通过的回调允许结束。
     */
    public static void removeListener(PlanningLifecycleListener listener) {
        if (listener == null) {
            return;
        }
        Delivery delivery;
        synchronized (LOCK) {
            Subscription match = findInstance(listener);
            if (match == null) {
                match = SUBSCRIPTIONS.stream()
                        .filter(subscription -> listener.equals(subscription.listener))
                        .findFirst().orElse(null);
            }
            if (match == null) return;
            match.active = false;
            SUBSCRIPTIONS.remove(match);
            delivery = match.delivery;
        }
        if (delivery != null) detach(delivery);
    }

    /**
     * 把排队中的监听器补注册进后端。<b>内部用</b>，由
     * {@link RoadWeaverApi#installBackend} 在后端注入后调用，消费方不要自己调。
     *
     * <p>后端切换时迁移有效订阅，旧后端的代理立即失效。在途注册结束后会补做撤销，
     * 防止注销先于实际注册完成而泄漏。外部后端始终在注册表锁外调用。</p>
     */
    public static void flushPending(RoadWeaverBackend backend) {
        List<Delivery> detached = new ArrayList<>();
        List<Delivery> pending = new ArrayList<>();
        synchronized (LOCK) {
            if (backend != RoadWeaverApi.backend()) return;
            for (Subscription subscription : SUBSCRIPTIONS) {
                Delivery previous = subscription.delivery;
                if (previous != null && previous.backend != backend) {
                    subscription.delivery = null;
                    detached.add(previous);
                }
                if (subscription.delivery == null && backend != null) {
                    pending.add(attach(subscription, backend));
                }
            }
        }
        for (Delivery delivery : detached) detach(delivery);
        for (Delivery delivery : pending) deliver(delivery);
    }

    /**
     * 当前等待后端绑定的监听器数量，不含已绑定或正在注册的项。内部诊断用。
     *
     * <p>正常应为 {@code 0}；若长期大于 0，说明 RoadWeaver 没有注入后端
     * （即道路本体没装），这些回调永远不会触发。</p>
     */
    public static int pendingCount() {
        synchronized (LOCK) {
            int pending = 0;
            for (Subscription subscription : SUBSCRIPTIONS) {
                if (subscription.delivery == null) pending++;
            }
            return pending;
        }
    }

    /** 清空队列。仅测试用。 */
    public static void clearPendingForTest() {
        synchronized (LOCK) {
            SUBSCRIPTIONS.removeIf(subscription -> {
                if (subscription.delivery != null) return false;
                subscription.active = false;
                return true;
            });
        }
    }

    private static Delivery attach(Subscription subscription, RoadWeaverBackend backend) {
        Delivery delivery = new Delivery(subscription, backend);
        subscription.delivery = delivery;
        return delivery;
    }

    private static boolean deliver(Delivery delivery) {
        if (!delivery.isCurrent()) return true;
        try {
            delivery.backend.addLifecycleListener(delivery);
        } catch (RuntimeException | LinkageError failure) {
            boolean failedCurrent;
            synchronized (LOCK) {
                failedCurrent = delivery.subscription.active && delivery.subscription.delivery == delivery
                        && delivery.backend == RoadWeaverApi.backend();
                if (failedCurrent) {
                    delivery.subscription.active = false;
                    SUBSCRIPTIONS.remove(delivery.subscription);
                }
            }
            detach(delivery);
            LOGGER.log(System.Logger.Level.WARNING, "规划生命周期监听器注册失败", failure);
            return !failedCurrent;
        }
        if (!delivery.isCurrent()) detach(delivery);
        return true;
    }

    private static void detach(Delivery delivery) {
        try {
            delivery.backend.removeLifecycleListener(delivery);
        } catch (RuntimeException | LinkageError failure) {
            // 后端拒绝删除时代理仍已失效，不会转发后续事件。
            LOGGER.log(System.Logger.Level.WARNING, "规划生命周期监听器撤销失败，旧代理保持失效", failure);
        }
    }

    private static final class Subscription {
        final PlanningLifecycleListener listener;
        boolean active = true;
        Delivery delivery;

        Subscription(PlanningLifecycleListener listener) {
            this.listener = listener;
        }
    }

    /** 每次后端绑定使用独立代理，使迟到注册与重加同一监听器互不干扰。 */
    private static final class Delivery implements PlanningLifecycleListener {
        final Subscription subscription;
        final RoadWeaverBackend backend;

        Delivery(Subscription subscription, RoadWeaverBackend backend) {
            this.subscription = subscription;
            this.backend = backend;
        }

        boolean isCurrent() {
            synchronized (LOCK) {
                return subscription.active && subscription.delivery == this
                        && backend == RoadWeaverApi.backend();
            }
        }

        @Override
        @Deprecated
        public void onRiversPrewarmed() {
            if (isCurrent()) subscription.listener.onRiversPrewarmed();
        }

        @Override
        public void onInitialGenerationStart() {
            if (isCurrent()) subscription.listener.onInitialGenerationStart();
        }

        @Override
        public void onInitialGenerationEnd(InitialGenerationSummary summary) {
            if (isCurrent()) subscription.listener.onInitialGenerationEnd(summary);
        }
    }
}
