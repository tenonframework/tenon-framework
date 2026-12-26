# 优雅停机与并发控制

## 业务线程池

`TenonServer` 把协议处理留在 Netty 事件循环，把控制器调用投递到独立业务线程池：

```yaml
app:
  biz-threads: 8                 # 业务并发数 / 固定池大小
  virtual-threads: false         # Java 21+ 可设 true，改用虚拟线程
  biz-queue-capacity: 100        # 有界业务队列容量
  biz-queue-timeout-millis: 2000 # 最长排队等待毫秒数；0 表示不限制
```

- `biz-threads` 默认 `max(2, CPU 核数 × 2)`（4 核机器上为 8）。
- `virtual-threads: false` 时是 `ThreadPoolExecutor` + `bizThreads` 个平台线程 + **有界** `ArrayBlockingQueue` + `AbortPolicy`；默认队列容量为 `max(100, bizThreads × 10)`。
- `virtual-threads: true` 时由 `new Semaphore(bizThreads, true)` 限制并发，事件循环通过非阻塞 `tryAcquire()` 申请许可，不会阻塞等待。
- 过载时快速失败返回 **HTTP 503**（`{"error":"server overloaded"}` + `Retry-After: 1`）；队列满或许可耗尽即拒绝。排队时间超过 `biz-queue-timeout-millis` 的任务由事件循环定时任务从队列摘除并返回 503（`{"error":"request queue timeout"}`），同时释放已聚合的请求体；配 `0` 可关闭排队超时。
- 客户端已断开的请求在执行前被跳过，避免无效业务处理。
- 停机阶段 `accepting=false`，新请求返回 503。
- 每个业务任务都被 `ThreadValue.scope().run(...)` 包住，见 [作用域值](/zh/guide/thread-value)。

::: tip 小规格机器的取值
`biz-threads` 应结合 CPU 核数、堆大小与下游连接池来定。4 核 8G 的主机上，默认 8（混合 I/O 型可到 16）比大的固定池更稳妥；`biz-queue-capacity` 要小到能限制排队请求体占用的内存，`biz-queue-timeout-millis` 应低于客户端超时，让慢请求及时被快速拒绝而不是无限堆积。
:::

## 停机顺序

`TenonServer.stop()` 按固定顺序执行，且**幂等**，可同时由 shutdown hook 与测试调用：

```text
1. accepting=false          原子拒绝新请求（HTTP 503）
2. 关闭监听 channel
3. 等待在途业务任务排空    awaitTermination(drain-timeout-seconds)
   └─ 超时后 shutdownNow()，再等 force-timeout-seconds
4. 停止 Netty event loops   shutdownGracefully(quietPeriod, timeout)
5. 关闭应用上下文          触发 @PreDestroy
```

::: tip 为什么 event loop 最后停
保留事件循环直到业务池排空，才能保证在途 handler 仍能把响应写回客户端。只有超过排空宽限期后才会强制中断任务。
:::

## 可配置超时

`app.shutdown` 下四个值，单位都是**秒**：

```yaml
app:
  shutdown:
    drain-timeout-seconds: 30       # shutdown() 后 awaitTermination
    force-timeout-seconds: 5        # shutdownNow() 后再 awaitTermination
    netty-quiet-period-seconds: 0   # shutdownGracefully quietPeriod
    netty-timeout-seconds: 10       # shutdownGracefully timeout
```

| 键 | 默认值 | 对应调用 |
| --- | --- | --- |
| `drain-timeout-seconds` | 30 | `ExecutorService.awaitTermination` before `shutdownNow()` |
| `force-timeout-seconds` | 5 | `awaitTermination` after `shutdownNow()` |
| `netty-quiet-period-seconds` | 0 | `shutdownGracefully(quietPeriod, ...)` |
| `netty-timeout-seconds` | 10 | `shutdownGracefully(..., timeout, ...)` |

kebab-case 与 camelCase（如 `drainTimeoutSeconds`）都接受，也能被同名环境变量、系统属性、CLI 参数或 `@TenonTest(properties)` 覆盖。

## 编程式生命周期

`TenonServer` 暴露给需要自己管理生命周期的测试与嵌入式场景：

```java
TenonServer server = new TenonServer(port, configurableAppContext, webConfig, shutdownConfig, false);
server.startAsync();
int actualPort = server.boundPort();
// ...
server.stop();
```

构造重载支持显式传入 `MultipartConfig`、`SerializationConfig`、`ShutdownConfig` 等；单 `drainTimeoutSeconds` 的旧构造器已标记 `@Deprecated`，推荐传完整 `ShutdownConfig`。

## 生命周期回调验证

```java
@PreDestroy
public void destroy() { LOG.info("released"); }
```

正常停机（包括 JVM shutdown hook）会触发 `@PreDestroy`；容器关闭是幂等的，销毁注册表按应用上下文隔离。上下文分层见 [应用上下文](/zh/guide/app-context)。

## 常见坑

| 现象 | 原因 |
| --- | --- |
| 停机时响应写不出去 | 自行提前关闭了 event loop；应使用 `TenonServer.stop()` 的完整顺序 |
| `@PreDestroy` 没执行 | `kill -9` / `System.exit` 绕过 hook 且未调用 `stop()` |
| 停机卡很久 | `drain-timeout-seconds` 过大且有长任务；按 SLA 调小并配好 `force-timeout-seconds` |
| 虚拟线程开启失败 | 运行时低于 Java 21 |

## 下一步

- [应用上下文](/zh/guide/app-context)
- [测试](/zh/guide/testing)
- [配置项速查](/zh/reference/config)
