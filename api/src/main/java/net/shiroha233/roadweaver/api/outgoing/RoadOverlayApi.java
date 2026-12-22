package net.shiroha233.roadweaver.api.outgoing;

import java.util.List;
import java.util.Objects;

/**
 * 地图观察已发布道路中心线的三维施工坐标。
 * 提供方在模组初始化时注册到进程结束，世界切换通过每次查询的世界句柄隔离。
 */
public final class RoadOverlayApi {
    public enum State { UNAVAILABLE, EMPTY, READY }
    public enum Kind { ROAD, BRIDGE, TUNNEL, CROSSING }
    public record Point(int x,int y,int z) {}
    public record Line(Kind kind,List<Point> points) {
        public Line {Objects.requireNonNull(kind);points=List.copyOf(points);}
    }
    public record Snapshot(State state,long revision,boolean truncated,List<Line> lines) {
        public Snapshot {Objects.requireNonNull(state);lines=List.copyOf(lines);}
        public static Snapshot unavailable(){return new Snapshot(State.UNAVAILABLE,0,false,List.of());}
    }
    @FunctionalInterface public interface Provider {
        /** 查询现有计划并返回非空快照；顶点超预算时明确标记截断，查询过程禁止加载存档或区块。 */
        Snapshot peek(Object world,int minX,int minZ,int maxX,int maxZ,int maxVertices);
    }
    private static volatile Provider provider;
    private static volatile java.util.function.Predicate<Object> permission=player->false;
    private RoadOverlayApi() {}
    /** 同一提供方可刷新权限；替换提供方会抛异常，注册失败保留已有配置。 */
    public static synchronized void register(Provider next,java.util.function.Predicate<Object> mayView) {
        Objects.requireNonNull(next);
        if(provider!=null&&provider!=next)throw new IllegalStateException("道路地图提供方重复注册");
        permission=Objects.requireNonNull(mayView);provider=next;
    }
    /** 地图消费者复用道路服务端权限；权限查询失败时由调用方处理。 */
    public static boolean isAllowed(Object serverPlayer){return provider!=null&&permission.test(serverPlayer);}
    /** 未注册时返回不可用；已注册提供方的异常向调用方传播。 */
    public static Snapshot peek(Object world,int minX,int minZ,int maxX,int maxZ,int maxVertices) {
        if(maxVertices<2)throw new IllegalArgumentException("地图预算必须容纳一条线段");
        var current=provider;
        return current==null?Snapshot.unavailable():current.peek(world,minX,minZ,maxX,maxZ,maxVertices);
    }
}
