# 事件与生命周期总线

`PlainCraft Worldgen API` 包含三条核心事件/回调通道。它们各自针对不同的生命周期与初始化顺序问题而设计，切勿混用。

---

## 三条总线对比

| 通道 | 提供方接口 | 订阅方接口 | 载体位置 | 晚订阅补发 | 典型用途 |
| --- | --- | --- | --- | :---: | --- |
| **河流就绪总线** | `RiverReadinessBroadcast` | `RiverReadinessApi` + `RiverReadinessListener` | `api` 模块内置静态内存 | ✅ 立即补发 | 通知长城「河流板块已落地，可以开始预热」 |
| **规划生命周期总线** | `RoadWeaverBackend`（由 RoadWeaver 后端触发） | `PlanningLifecycleApi` + `PlanningLifecycleListener` | 后端未就绪时在 `api` 队列暂存 | ❌ 仅补注册已排队监听器，不补发历史事件 | 通知 Streams「道路初始生成开始/结束」 |
| **施工完工通知** | `WorldgenPreviewApi.completed` | `WorldgenPreviewApi.addListener` + `Listener` | `api` 模块内置 `CopyOnWriteArrayList` | ❌ | 通知远景消费者在自身预算内刷新已落块区块 |

河流就绪和规划生命周期总线均按监听器实例去重。重复传入同一个对象时，`addListener` 返回 `true` 并复用已有订阅，河流晚订阅仅补发一次，规划监听器仅排队或绑定一次。

不同对象即使 `equals` 相等，也能分别订阅。`removeListener` 优先撤销传入对象本身。若该实例没有登记，则按登记顺序撤销首个 `equals` 匹配的订阅。注销后重新登记按新订阅处理。

---

## 1. 河流就绪事件：`RiverReadinessApi` / `RiverReadinessBroadcast`

### 设计动因
早期的 `PlanningLifecycleListener.onRiversPrewarmed()` 由 RoadWeaver 在**结构扫描之后**才触发，而实际时间线上长城必须在河流板块就绪后立刻预热。把「河流就绪」挂在道路后端上会导致两个问题：
1. 触发时机由道路而非真正掌控河流状态的模组决定，时序过晚；
2. 若在道路注入 `RoadWeaverBackend` 之前注册或广播，会受后端状态牵连。

因此，`RiverReadinessApi` 直接驻留在 `api` 模块静态内存中（Fabric 的 `depends` 保证 `roadweaver_api` 先于所有业务模组加载），**完全不经过 `RoadWeaverBackend`**。

### 时序与补发行为

```mermaid
sequenceDiagram
    participant S as "Streams Reflowing (提供方)"
    participant B as "RiverReadinessApi (roadweaver_api)"
    participant G as "PlainCraft Great Wall (订阅方)"

    Note over S,G: 场景 A：长城先初始化，河流后就绪
    G->>B: RiverReadinessApi.addListener(listener)
    B-->>G: 返回 true（等待广播）
    S->>B: RiverReadinessBroadcast.publishReady("streams")
    B->>G: listener.onRiversReady("streams")

    Note over S,G: 场景 B：河流先就绪，长城后订阅（晚订阅）
    S->>B: RiverReadinessBroadcast.publishReady("streams")
    Note right of B: readyProviderId = "streams"
    G->>B: RiverReadinessApi.addListener(listener)
    B->>G: 立即补发 listener.onRiversReady("streams")

    Note over S,B: 停服切换存档
    S->>B: RiverReadinessBroadcast.reset()
    Note right of B: readyProviderId = null（保留已注册 LISTENERS）
```

### 重要约束
1. **重复发布不做幂等抑制**：同一游戏进程切换存档时，河流模组会再次预热并调用 `publishReady("streams")`。如果 API 层做全局一次性抑制，第二个存档将永远收不到事件。因此 API 每次都广播，由消费方自行按世界/会话做幂等。
2. **停服清理状态**：河流模组应在服务器停止（`stopServer`）时调用 `RiverReadinessBroadcast.reset()`，避免前一个存档的 `readyProviderId` 跨存档残留。注意 `reset()` 只清除就绪状态，不会注销监听器（监听器属于模组生命周期）。
3. **异常隔离**：订阅方回调中的 `RuntimeException | LinkageError` 会被 `RiverReadinessApi` 捕获吞掉，不会影响其他监听器或广播方；尽管如此，消费方仍建议在回调体内显式捕获 `Throwable` 并记录日志。

---

## 2. 道路初始生成生命周期：`PlanningLifecycleApi`

### 为什么允许「后端未注入时先排队」
Fabric Loader 的 `depends` 只保证前置模组 `roadweaver_api` 先加载，**不保证 RoadWeaver 自己的 `ModInitializer.onInitialize()` 早于其他消费模组执行**。实测中长城、Streams 等模组可能在 `onInitialize()` 阶段早于 RoadWeaver 调用 `PlanningLifecycleApi.addListener(...)`，此时 `RoadWeaverApi.backend()` 仍为 `null`。

`PlanningLifecycleApi` 对此的处理机制：
1. 若 `RoadWeaverApi.backend() == null`，将监听器加入内部队列（`PENDING`），返回 `true`。
2. 当 RoadWeaver 调用 `RoadWeaverApi.installBackend(instance)` 时，自动调用 `PlanningLifecycleApi.flushPending(instance)`，从队首逐个取出监听器，交给当前后端。
3. 调用 `PlanningLifecycleApi.pendingCount()` 可用于诊断是否因 RoadWeaver 未安装导致监听器长期滞留在队列中。

> [!NOTE]
> 后端检查与入队、出队使用同一把锁。调用后端时已释放队列锁。若处理期间卸载后端，剩余订阅保留至下一次注入。

### 回调与废弃说明
- `onInitialGenerationStart()`：RoadWeaver 开始初始道路生成时在**服务端线程**触发（例如 Streams 据此进入采样加强档）。
- `onInitialGenerationEnd(InitialGenerationSummary summary)`：初始道路生成结束时（无论成败）在**服务端线程**触发，携带 `(roadsRequested, roadsBuilt, roadsFailed, elapsedMillis)`。
- `@Deprecated onRiversPrewarmed()`：**已废弃**。虽然 `roadweaver-next` 为兼容旧监听器仍保留触发，但新代码一律应改用 `RiverReadinessApi`。

---

## 3. 远景施工完工通知：`WorldgenPreviewApi.Listener`

### 触发语义
- `WorldgenPreviewApi.completed(Object world, int chunkX, int chunkZ)` **只能在实际方块施工落地完成后发布**（例如巨树写块完成、长城写入区块完成、道路在区块事务 `release()` 中确认 `completedRoads` 非空后发布）。
- 被拒绝且未写块的候选、或者仅停留在预测/规划层的结果**不得**触发 `completed`。

### 消费者与异常隔离
- 监听器的注册/注销通过 `WorldgenPreviewApi.addListener`（使用 `addIfAbsent` 去重）与 `removeListener` 完成。
- 多个通知可能高频到达同一区块，监听器应自行**合并同区块通知**并在自己的工作预算内刷新，不要在回调线程直接执行重型重绘或同步等待。
- `completed()` 内部会捕获单个监听器的 `RuntimeException | LinkageError` 并输出警告日志，确保可选远景消费者的故障不会撤销或打断真实世界的施工事务。
