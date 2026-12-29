/* 文件职责：我们暴露给别的 mod 的河流就绪订阅：注册/通知/注销监听器。 */
package net.shiroha233.roadweaver.api.incoming;

import java.util.ArrayList;
import java.util.List;

/**
 * 河流就绪事件总线，由河流模组发布，长城等消费方订阅。
 *
 * <p>注册表由独立公共 API 提供，不依赖道路后端。已就绪时登记的监听器会补发当前
 * 通知，避免消费方初始化较晚而错过事件。每次发布和重置独立换代，尚未认领的旧通知
 * 随之失效。回调在锁外执行，消费方需为耗时或异步工作校验自己的世界句柄。</p>
 */
public final class RiverReadinessApi {

    private static final Object LOCK = new Object();
    private static final List<Subscription> LISTENERS = new ArrayList<>();
    private static final System.Logger LOGGER = System.getLogger(RiverReadinessApi.class.getName());

    /** 非 {@code null} 表示已经有提供方报告过就绪；用于给晚订阅者补发。 */
    private static volatile String readyProviderId;

    /** 每次发布或重置均换代，已截取但尚未认领的旧回调随之失效。 */
    private static long generation;

    private RiverReadinessApi() {
    }

    /**
     * 注册监听器。若河流已经就绪，<b>立即以当前提供方 id 补发一次</b>。
     * 同一实例在注销前重复登记沿用原订阅，避免重复补发。
     *
     * @return {@code true} 表示已接受；{@code false} 仅当传入 {@code null}
     */
    public static boolean addListener(RiverReadinessListener listener) {
        if (listener == null) {
            return false;
        }
        Subscription subscription;
        String provider;
        long publishedGeneration;
        synchronized (LOCK) {
            if (findInstance(listener) != null) return true;
            subscription = new Subscription(listener);
            LISTENERS.add(subscription);
            provider = readyProviderId;
            publishedGeneration = generation;
        }
        if (provider != null) {
            notifyOne(subscription, provider, publishedGeneration);
        }
        return true;
    }

    private static Subscription findInstance(RiverReadinessListener listener) {
        for (Subscription subscription : LISTENERS) {
            if (subscription.listener == listener) return subscription;
        }
        return null;
    }

    /** 优先注销同一实例，未找到时兼容旧调用方，注销首个 equals 匹配项。 */
    public static void removeListener(RiverReadinessListener listener) {
        if (listener == null) {
            return;
        }
        synchronized (LOCK) {
            Subscription match = findInstance(listener);
            if (match == null) {
                match = LISTENERS.stream()
                        .filter(subscription -> listener.equals(subscription.listener))
                        .findFirst().orElse(null);
            }
            if (match == null) return;
            match.active = false;
            LISTENERS.remove(match);
        }
    }

    /** 河流是否已就绪（至少有一个提供方报告过，且此后没有 {@link #reset()}）。 */
    public static boolean isReady() {
        return readyProviderId != null;
    }

    /** 最近一次报告就绪的提供方 id；未就绪时为 {@code null}。 */
    public static String readyProviderId() {
        return readyProviderId;
    }

    /** 当前监听器数量（诊断用）。 */
    public static int listenerCount() {
        synchronized (LOCK) {
            return LISTENERS.size();
        }
    }

    /**
     * 广播「河流已就绪」。<b>由提供方经
     * {@link net.shiroha233.roadweaver.api.outgoing.RiverReadinessBroadcast} 调用</b>，
     * 消费方不要直接调。
     *
     * <p><b>每次都广播，不做幂等抑制</b>：一个存档里河流可能因为退出重进而再次就绪，
     * 消费者（长城）自身按存档幂等，重复通知无害；反过来做抑制会让「第二个存档」
     * 永远收不到事件。</p>
     *
     * @return 本次被成功通知的监听器数量
     */
    public static int markReady(String providerId) {
        String id = (providerId == null || providerId.isEmpty()) ? "unknown" : providerId;
        List<Subscription> subscriptions;
        long publishedGeneration;
        synchronized (LOCK) {
            readyProviderId = id;
            publishedGeneration = ++generation;
            subscriptions = List.copyOf(LISTENERS);
        }
        int notified = 0;
        for (Subscription subscription : subscriptions) {
            if (notifyOne(subscription, id, publishedGeneration)) {
                notified++;
            }
        }
        return notified;
    }

    /**
     * 世界卸载或测试重置时清除就绪状态，保留跨世界订阅。
     *
     * <p>只清状态，不发新通知。已截取而尚未认领的旧通知作废，已经认领并开始执行的
     * 回调允许结束；调用者仍需按自己的世界句柄校验耗时或异步工作。</p>
     */
    public static void reset() {
        synchronized (LOCK) {
            readyProviderId = null;
            generation++;
        }
    }

    /** 清空监听器。仅测试用。 */
    public static void clearListenersForTest() {
        synchronized (LOCK) {
            for (Subscription subscription : LISTENERS) subscription.active = false;
            LISTENERS.clear();
            readyProviderId = null;
            generation++;
        }
    }

    private static boolean notifyOne(Subscription subscription, String providerId, long publishedGeneration) {
        synchronized (LOCK) {
            if (!subscription.active || generation != publishedGeneration
                    || subscription.notifiedGeneration == publishedGeneration) return false;
            subscription.notifiedGeneration = publishedGeneration;
        }
        try {
            // 外部回调在锁外执行，允许其中注销、重置或转交其他线程。
            subscription.listener.onRiversReady(providerId);
            return true;
        } catch (RuntimeException | LinkageError failure) {
            LOGGER.log(System.Logger.Level.WARNING, "河流就绪监听器执行失败，继续通知其他订阅方", failure);
            return false;
        }
    }

    private static final class Subscription {
        final RiverReadinessListener listener;
        boolean active = true;
        long notifiedGeneration = Long.MIN_VALUE;

        Subscription(RiverReadinessListener listener) {
            this.listener = listener;
        }
    }
}
