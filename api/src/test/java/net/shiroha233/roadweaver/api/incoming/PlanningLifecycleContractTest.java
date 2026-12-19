package net.shiroha233.roadweaver.api.incoming;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import net.shiroha233.roadweaver.api.RoadWeaverApi;
import net.shiroha233.roadweaver.api.RoadWeaverBackend;

/** 在补注册回调内切换会话，确定性重现旧批次误清空新订阅。 */
public final class PlanningLifecycleContractTest {
    public static void main(String[] args) {
        var delivered = new ArrayList<String>();
        var replaceOnce = new AtomicBoolean(true);
        var cancelled = new PlanningLifecycleListener() {
            @Override public void onInitialGenerationStart() { delivered.add("cancelled"); }
        };
        var next = new PlanningLifecycleListener() {
            @Override public void onInitialGenerationStart() { delivered.add("next"); }
        };
        var first = new PlanningLifecycleListener() {
            @Override public void onInitialGenerationStart() {
                delivered.add("first");
                if (replaceOnce.getAndSet(false)) {
                    PlanningLifecycleApi.removeListener(cancelled);
                    RoadWeaverApi.installBackend(null);
                    PlanningLifecycleApi.addListener(next);
                }
            }
        };
        RoadWeaverBackend backend = (RoadWeaverBackend) Proxy.newProxyInstance(
                RoadWeaverBackend.class.getClassLoader(), new Class<?>[]{RoadWeaverBackend.class},
                (proxy, method, arguments) -> {
                    if (method.getName().equals("addLifecycleListener")) {
                        ((PlanningLifecycleListener) arguments[0]).onInitialGenerationStart();
                    }
                    return null;
                });
        PlanningLifecycleApi.addListener(first);
        PlanningLifecycleApi.addListener(cancelled);
        RoadWeaverApi.installBackend(backend);
        if (!delivered.equals(List.of("first")) || PlanningLifecycleApi.pendingCount() != 2) {
            throw new AssertionError("撤销的订阅被补注册或新会话的订阅丢失");
        }
        RoadWeaverApi.installBackend(backend);
        RoadWeaverApi.installBackend(backend);
        if (!delivered.equals(List.of("first", "first", "next")) || PlanningLifecycleApi.pendingCount() != 0) {
            throw new AssertionError("新订阅应在下一次注入时恰好交付一次");
        }
        PlanningLifecycleApi.removeListener(first);
        PlanningLifecycleApi.removeListener(next);
        RoadWeaverApi.installBackend(null);
        System.out.println("LIFECYCLE-CONTRACT PASS");
    }
}
