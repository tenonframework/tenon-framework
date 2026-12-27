# 可插拔服务端 SPI

Tenon 将容器无关的 MVC 核心与 HTTP 传输层分离。`tenon-web` 负责路由、依赖绑定、序列化、校验以及请求/响应抽象；`tenon-server` 定义 `Server` / `ServerProvider` SPI，并提供共享的 `AbstractServer` 生命周期与 `RequestDispatcher` 管线。各 provider 模块把具体 HTTP 容器适配到 `HttpExchange`，并通过 `ServiceLoader<ServerProvider>` 自动注册。

## Provider 列表

| 模块 | provider 名称 | 容器 | 说明 |
| --- | --- | --- | --- |
| `tenon-server-undertow` | `undertow` | Undertow 2.3（XNIO） | 示例默认；BlockingHandler + XNIO worker 线程 |
| `tenon-server-tomcat` | `tomcat` | 内嵌 Tomcat 11（Jakarta Servlet） | 同步 Servlet 桥接到共享 dispatcher |

## 切换服务器

在工程中**只引入一个** provider 依赖即可，无需额外配置：`ServerFactory` 会自动发现 classpath 上唯一的 `ServerProvider`：

```xml
<!-- Undertow（默认） -->
<dependency>
  <groupId>org.tenonframework</groupId>
  <artifactId>tenon-server-undertow</artifactId>
</dependency>
```

把该依赖替换为 `tenon-server-tomcat` 即完成切换，控制器、过滤器、拦截器和业务配置均无需改动。

当 classpath 上同时存在两个 provider（例如测试或迁移阶段），可通过 `app.server` 显式指定：

```yaml
app:
  server: undertow   # undertow | tomcat
```

`app.server` 也支持外部传参（`--app.server=tomcat`、`-Dapp.server=tomcat`、`APP_SERVER=tomcat`），优先级高于「单 provider 自动发现」。若存在多个 provider 且未设置 `app.server`，启动会失败并列出已发现的 provider。

## 一致的行为

所有 provider 共用同一个 `RequestDispatcher`，因此 MVC 行为保持一致：

* JAX-RS 风格路由、路径/查询/请求头/Cookie 绑定、`Context` / `Request` / `Response` 身份与 `ThreadValue` 作用域；
* `RequestFilter` 短路、`InterceptorChain`、`ArgumentResolver`、参数校验与序列化；
* multipart 上传、`RawBody` 下载与 `StreamBody` 流式响应；
* 请求直接在容器工作线程执行；并发、连接上限与 accept 队列由容器自身管理；
* 优雅停机：停止接入 → 等待在途请求写回响应 → 释放容器资源并关闭 `AppContext`。

嵌入式或测试场景可直接调用 `ServerFactory.create(ServerOptions).start()`，返回提供 `name()`、`boundPort()`、`startAsync()`、`stop()` 的 `Server` 句柄。`examples/example-test-case` 中的 `ServerProviderSwitchTest` 对两个 provider 逐一验证了同一套 MVC 契约。
