/* 文件职责：定义长城和巨构走廊在区域就绪检查前后的可选规划契约。 */
package net.shiroha233.roadweaver.api.incoming;

import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ServerLevel;

/**
 * 由支持走廊预检的道路后端实现。调用者在服务端线程发起，按先后顺序轮询完成状态。
 * chunks 为只读的原版区块坐标（低 32 位 X，高 32 位 Z），按实际选区传递。
 * current 失效后应停止追加工作，异步失败向调用者报告。
 */
public interface CorridorPlanning {
    /** 在道路分区预检前，先补齐选区内包括无路地带在内的河流板块。 */
    CompletableFuture<Void> prewarmCorridor(ServerLevel level, long[] chunks, BooleanSupplier current);

    /** 道路分区预检后，分段核对两侧村庄。wall 标识沿长城群系选区。 */
    CompletableFuture<Void> connectCorridorVillages(ServerLevel level, long[] chunks, boolean wall, BooleanSupplier current);
}
