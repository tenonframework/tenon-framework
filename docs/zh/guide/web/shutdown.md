# 优雅停机

## 容器工作线程

`RequestDispatcher` 直接在容器的工作线程上执行，没有独立业务线程池、业务队列、并发信号量或准入计数；并发能力由容器自身控制：

```yaml
app:
  worker-threads: 8   # Undertow XNIO worker 线程数 / Tomcat maxThreads
```

- `worker-threads` 默认 `max(2, CPU 核数 × 2)`。
- Undertow 使用 `BlockingHandler` 在 XNIO worker 线程执行；Tomcat 在 servlet 工作线程同步执行。
- 每个请求都被 `ThreadValue.runInScope(...)` 与 `RequestScopeContext` 包住，见 [作用域值](/zh/guide/thread-value)。
- 连接数、accept 队列与 socket 超时由容器自身管理；Undertow 的 `SHUTDOWN_TIMEOUT` 与 Tomcat connector 超时限制停机时等待在途交换的时长。

::: tip 小规格机器的取值
`worker-threads` 应结合 CPU 核数、堆大小与下游连接池来定。由于控制器代码在整个请求期间占用容器线程，慢速下游调用会直接降低可用并发。4 核 8G 的主机上，默认 8（混合 I/O 型可到 16）是合理的起点。
:::

## 停机顺序

`Server.stop()`（`AbstractServer`）是**幂等**的，可同时由 shutdown hook 与测试调用：

```text
1. 停止接入新请求
   └─ Undertow GracefulShutdownHandler.shutdown() / Tomcat connector 停止
2. 等待在途请求写回响应
   └─ Undertow awaitShutdown(5000ms) / Tomcat connector 排空
3. 释放容器资源
   └─ Undertow.stop() / Tomcat stop+destroy（doStop）
4. 关闭应用上下文 → 触发 @PreDestroy
```

容器会保持存活直到在途请求完成，保证 handler 仍能把响应写回客户端；`@PreDestroy` 回调仅在排空完成后触发。

## 编程式生命周期

`Server` 暴露给需要自己管理生命周期的测试与嵌入式场景：

```java
Server server = ServerFactory.create(ServerOptions.builder()
        .port(port)
        .appContext(configurableAppContext)
        .webConfig(webConfig)
        .build());
server.startAsync();
int actualPort = server.boundPort();
// ...
server.stop();
```

`ServerFactory` 使用 classpath 上唯一的 provider 依赖，多个 provider 同时存在时默认使用 Undertow，详见[可插拔服务端 SPI](/zh/guide/web/server)。

## 生命周期回调验证

```java
@PreDestroy
public void destroy() { LOG.info("released"); }
```

正常停机（包括 JVM shutdown hook）会触发 `@PreDestroy`；容器关闭是幂等的，销毁注册表按应用上下文隔离。上下文分层见 [应用上下文](/zh/guide/app-context)。

## 常见坑

| 现象 | 原因 |
| --- | --- |
| 停机时响应写不出去 | 自行提前关闭了容器 IO；应调用 `Server.stop()` |
| `@PreDestroy` 没执行 | `kill -9` / `System.exit` 绕过 hook 且未调用 `stop()` |
| 停机卡很久 | 长请求超过了容器的停机等待窗口 |

## 下一步

- [应用上下文](/zh/guide/app-context)
- [测试](/zh/guide/testing)
- [配置项速查](/zh/reference/config)
