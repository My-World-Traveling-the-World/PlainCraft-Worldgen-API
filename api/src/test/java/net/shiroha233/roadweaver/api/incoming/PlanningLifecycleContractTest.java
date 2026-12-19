package net.shiroha233.roadweaver.api.incoming;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import net.shiroha233.roadweaver.api.RoadWeaverApi;
import net.shiroha233.roadweaver.api.RoadWeaverBackend;

/** 在补注册回调内切换会话，确定性重现旧批次误清空新订阅。 */
public final class PlanningLifecycleContractTest {
    public static void main(String[] args) {
        var first = new PlanningLifecycleListener() {};
        var cancelled = new PlanningLifecycleListener() {};
        var next = new PlanningLifecycleListener() {};
        var delivered = new ArrayList<PlanningLifecycleListener>();
        RoadWeaverBackend backend = (RoadWeaverBackend) Proxy.newProxyInstance(
                RoadWeaverBackend.class.getClassLoader(), new Class<?>[]{RoadWeaverBackend.class},
                (proxy, method, arguments) -> {
                    if (method.getName().equals("addLifecycleListener")) {
                        var listener = (PlanningLifecycleListener) arguments[0];
                        delivered.add(listener);
                        if (listener == first) {
                            PlanningLifecycleApi.removeListener(cancelled);
                            RoadWeaverApi.installBackend(null);
                            PlanningLifecycleApi.addListener(next);
                        }
                    }
                    return null;
                });
        PlanningLifecycleApi.addListener(first);
        PlanningLifecycleApi.addListener(cancelled);
        RoadWeaverApi.installBackend(backend);
        if (!delivered.equals(List.of(first)) || PlanningLifecycleApi.pendingCount() != 1) {
            throw new AssertionError("撤销的订阅被补注册或新会话的订阅丢失");
        }
        RoadWeaverApi.installBackend(backend);
        RoadWeaverApi.installBackend(backend);
        if (!delivered.equals(List.of(first, next)) || PlanningLifecycleApi.pendingCount() != 0) {
            throw new AssertionError("新订阅应在下一次注入时恰好交付一次");
        }
        System.out.println("LIFECYCLE-CONTRACT PASS");
    }
}
