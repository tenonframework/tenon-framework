# 远程调用（RPC 与 gRPC）

Tenon 提供两层远程调用模块：

- `tenon-rpc`：与传输协议无关的客户端代理、超时、重试、`ThreadValue` 元数据传播与 `ServiceRegistry` SPI。
- `tenon-rpc-grpc`：基于 gRPC Java 1.86 的 gRPC 传输实现与内嵌 Netty gRPC 服务端。
- `tenon-rpc-registry-etcd`：可选的 etcd v3 注册中心，支持租约保活、Watch 监听与定期收敛。

两个模块均通过 `TenonModuleProvider` SPI 自动装配。只要 classpath 中存在 `tenon-rpc-grpc`，且应用里有 `@RpcService` 组件，启动时会绑定 gRPC 传输并启动服务端。

## 依赖

```xml
<dependency>
    <groupId>org.tenonframework</groupId>
    <artifactId>tenon-rpc-grpc</artifactId>
</dependency>
```

`tenon-rpc-grpc` 已依赖 `tenon-rpc`，只需声明这一个坐标。

## 定义远程接口

```java
@Remote("example.Greeter")
public interface Greeter {
    String greet(GreetingRequest request);

    void notifyMessage(String message);

    @RemoteMethod(name = "Ping", timeoutMillis = 2000, retries = 0)
    String ping();
}
```

- `@Remote.value()` 指定服务名，留空时使用接口全限定名；`group`、`version` 供需要分组/版本的传输使用。
- `@RemoteMethod` 可覆盖远程方法名、单次调用超时与重试次数；`name` 留空时使用 Java 方法名。

## 实现服务端

```java
@RpcService
public class GreeterImpl implements Greeter {
    @Override
    public String greet(GreetingRequest request) {
        return "Hello " + request.name();
    }
    // ...
}
```

`ContextRefreshedEvent` 发布时扫描 `@RpcService` 组件并注册到内嵌 gRPC 服务端。方法匹配支持精确名称、`@RemoteMethod(name = ...)`，以及 gRPC 风格首字母大写名称（`sayHello` 同时匹配 `SayHello`）。

## 调用远程服务

在任意 Tenon 组件中声明 `@Remote` 接口类型的字段，代理会自动注入：

```java
@Component
public class GreetingController {
    private Greeter greeter; // 由 RpcModule 自动注入

    public String hello() {
        return greeter.greet(new GreetingRequest("Tenon", 25));
    }
}
```

也可通过代码获取：

```java
Greeter greeter = appContext.getBean(RpcClientRegistry.class).get(Greeter.class);
```

## 配置

```yaml
rpc:
  enabled: true
  timeout-millis: 3000
  retries: 2
  retry-delay-millis: 100
  retry-on: [timeout, connect, unavailable]
  propagation:
    enabled: true
    prefix: x-tenon-
  grpc:
    enabled: true
    server-enabled: true
    server-host: 0.0.0.0
    server-port: 50051
    client-target: localhost:50051
    advertise-host: 127.0.0.1
    registry-enabled: true
    discovery-enabled: true
    max-inbound-message-size: 4194304
    use-tls: false
    shutdown-timeout-seconds: 5
    server-executor: virtual
    server-executor-threads: 0
    compression: none
  etcd:
    enabled: true
    endpoints: [http://127.0.0.1:2379]
    prefix: /tenon/rpc
    ttl-seconds: 15
    connect-timeout-millis: 3000
    refresh-interval-seconds: 5
```

| 配置项 | 默认值 | 说明 |
| --- | --- | --- |
| `rpc.enabled` | `true` | 为 `false` 时禁止创建客户端代理 |
| `rpc.timeout-millis` | `3000` | 默认调用截止时间 |
| `rpc.retries` | `2` | 首次尝试之外的重试次数 |
| `rpc.retry-delay-millis` | `100` | 重试固定间隔 |
| `rpc.retry-on` | `[timeout, connect, unavailable]` | 允许重试的失败类别；`all` 表示全部可重试失败 |
| `rpc.propagation.enabled` | `true` | 是否启用 `RpcContext` 元数据传播 |
| `rpc.propagation.prefix` | `x-tenon-` | 元数据传输时的键前缀 |
| `rpc.grpc.enabled` | `true` | 是否启用 gRPC 传输 |
| `rpc.grpc.server-enabled` | `true` | 上下文刷新时是否启动内嵌 gRPC 服务端 |
| `rpc.grpc.server-host` / `server-port` | `0.0.0.0` / `50051` | 服务端监听地址 |
| `rpc.grpc.client-target` | `localhost:50051` | 未启用注册中心时的 `ManagedChannelBuilder.forTarget` 目标 |
| `rpc.grpc.advertise-host` | 自动探测 | 注册到注册中心的主机名（留空时自动选择非回环本地地址） |
| `rpc.grpc.registry-enabled` | `true` | 绑定 `ServiceRegistry` 时是否发布 `@RpcService` 实例 |
| `rpc.grpc.discovery-enabled` | `true` | 绑定 `ServiceRegistry` 时是否通过它解析调用目标 |
| `rpc.grpc.max-inbound-message-size` | `4194304` | gRPC 最大消息大小 |
| `rpc.grpc.use-tls` | `false` | 客户端通道是否使用 TLS |
| `rpc.grpc.shutdown-timeout-seconds` | `5` | 优雅停机等待秒数 |
| `rpc.grpc.server-executor` | `virtual` | 业务执行器：`virtual`（虚拟线程）、`fixed`（有界线程池）、`direct`（直接在 Netty EventLoop 执行，不推荐） |
| `rpc.grpc.server-executor-threads` | `0` | `fixed` 及 Java 17–24 降级模式的最大线程数；`0` 表示自动取 `max(16, cpus * 2)` |
| `rpc.grpc.compression` | `none` | 消息压缩：`none` 或 `gzip`（客户端请求与服务端响应双向生效） |
| `rpc.etcd.enabled` | `true` | 模块在 classpath 中时是否绑定 etcd 注册中心 |
| `rpc.etcd.endpoints` | `[http://127.0.0.1:2379]` | etcd v3 客户端地址列表 |
| `rpc.etcd.prefix` | `/tenon/rpc` | 服务实例键前缀 |
| `rpc.etcd.ttl-seconds` | `15` | 租约 TTL，后台自动续约 |
| `rpc.etcd.connect-timeout-millis` | `3000` | etcd 连接与操作超时 |
| `rpc.etcd.refresh-interval-seconds` | `5` | 本地缓存定期收敛间隔 |

所有标量叶子均支持 `${key}` 占位符、`config-<app.env>.yml` profile 与外部参数覆盖。

## 基于 etcd 的服务注册与发现

在服务提供方与消费方 classpath 中加入 `tenon-rpc-registry-etcd`：

```xml
<dependency>
    <groupId>org.tenonframework</groupId>
    <artifactId>tenon-rpc-registry-etcd</artifactId>
</dependency>
```

- `ContextRefreshedEvent` 发布时，`GrpcServerLifecycle` 将每个 `@RpcService` 以 `ServiceInstance` 形式注册到 `<prefix>/<service>/<host>:<port>`，值为包含 `group`、`version` 与元数据的 JSON。每个实例独占 etcd 租约并后台自动续约，应用退出时删除键并撤销租约。
- 每次调用时，`GrpcTransport` 调用 `ServiceRegistry.discover(service, group, version)`，为每个 `host:port` 缓存一个 `ManagedChannel`，并在每次尝试（含重试）时轮询选择目标；无可用实例时抛出可重试的 `UNAVAILABLE` `RpcException`。
- 缓存通过前缀 `Get` 初始化、前缀 `Watch` 增量更新、定时任务定期收敛，既能感知服务上下线与租约过期，又不会在每次 RPC 调用时访问 etcd。
- 若客户端只需要静态地址，可设置 `rpc.grpc.discovery-enabled: false`；若服务端不需要注册，可设置 `rpc.grpc.registry-enabled: false` 或 `rpc.etcd.enabled: false`。

完整可运行示例见 `examples/example-grpc-api`（共享契约）、`examples/example-grpc-server` 与 `examples/example-grpc-client`（各含中英文 README）。

## Protobuf（.proto）服务

除 JSON 信封协议外，`tenon-rpc-grpc` 也支持标准 protobuf 生成的 gRPC 服务，两者共用同一个内置服务器、端口、业务执行器、压缩、注册中心与停机生命周期：

1. 使用 `protobuf-maven-plugin` 编译 `.proto` 文件（见 `examples/example-proto-api/pom.xml`），`protoc` 3.25.9 与 `protoc-gen-grpc-java` 1.86.0 与框架依赖版本对齐。
2. 在生成的 `*ImplBase` 子类上标注 `@Component`（或在 Guice 中显式绑定）。`GrpcServerLifecycle` 会发现所有 `io.grpc.BindableService` 绑定，以服务全限定名（如 `example.proto.Greeter`）注册，元数据包含 `protocol=proto`。
3. 客户端注入 `GrpcTransport`，通过 `transport.stub(serviceName, MyServiceGrpc::newBlockingStub)` 创建生成的 stub，并照常使用 `withDeadlineAfter(...)` 等标准选项。传输层负责通过 `ServiceRegistry` 发现实例、在每次调用时附加 `RpcContext` 元数据，并遵循 `rpc.grpc.compression` 配置。

`RpcContextServerInterceptor` 会在每个 protobuf 服务回调外层重新绑定 `x-tenon-*` 元数据，因此即便运行在 Java 25 虚拟线程上，生成的服务实现中也可以直接使用 `RpcContext.get(...)`。

完整可运行示例见 `examples/example-proto-api`、`examples/example-proto-server` 与 `examples/example-proto-client`。

## 性能调优

- **独立业务执行器**：默认 `server-executor: virtual`，服务方法不会在 Netty EventLoop 上执行，慢查询或阻塞 IO 不会卡住 HTTP/2 帧处理。Java 17–24 上 `virtual` 自动降级为有界守护线程池（大小 `max(16, cpus * 2)` 或 `server-executor-threads`）；`fixed` 可指定固定线程数；`direct` 仅适合无阻塞基准测试。停机时执行器在 gRPC 服务端排空后关闭。
- **单次 JSON 编码**：参数与结果以原生 JSON 节点（`args` / `result`）嵌入信封，不再二次转义 JSON 字符串，减少分配与包体；旧的 `argsJson` / `resultJson` 信封仍可正常解码并兼容输出。方法分发使用预编译的 `MethodHandle` spreader，`Metadata.Key` 也做了缓存。
- **可选 gzip 压缩**：在服务端与消费端同时设置 `compression: gzip` 可压缩大 payload；gRPC Java 1.86 自带 gzip 解压但不含压缩器，`tenon-rpc-grpc` 注册了 `GzipCompressor` 支持双向压缩。小包低延迟场景建议保持默认 `none`，避免压缩开销大于带宽收益。

## ThreadValue 传播

`RpcContext` 使用 `ThreadValue` 保存逻辑元数据（Java 25 为 Scoped Value，Java 17~24 为 ThreadLocal）：

```java
RpcContext.put("trace-id", "abc-123");
greeter.greet(request);          // 线上以 x-tenon-trace-id 传输
RpcContext.get("trace-id");      // 调用方作用域内仍为 "abc-123"
```

服务端在调用目标方法前通过 `RpcContext.callWith(...)` 重新绑定收到的元数据，因此实现类中可直接 `RpcContext.get("trace-id")`。若要把工作交给手动新建的线程，请使用 `RpcContext.wrap(runnable)` 或 `RpcContext.wrap(callable)` 显式捕获并恢复上下文。

## 超时与重试

- `RpcInvoker` 按 `@RemoteMethod` 覆盖值或全局 `rpc` 配置计算有效超时与重试次数。
- gRPC 通过 `CallOptions.withDeadlineAfter` 原生执行截止时间；未声明 `supportsTimeout() == true` 的自定义传输会在守护线程池上用 `Future` 超时包裹。
- 仅当传输标记失败为 `retryable()` 且状态/类别命中 `rpc.retry-on` 时才会重试。含 `deadline`/`timeout` 的状态归入 `timeout`，`unavailable` 归入 `unavailable`，`connect`/`connection` 归入 `connect`。
- 传输异常统一以 `RpcException` 抛出，携带 `status()` 与 `retryable()`。

## 协议说明

`tenon-rpc-grpc` 使用单一的通用一元方法 `tenon.rpc.RpcService/Invoke`，在 Netty HTTP/2 上传输 JSON 信封（`service`、`method`、`args`、`result`、`headers`、`errorCode`、`errorMessage`、`retryable`；同时兼容旧版字符串字段 `argsJson` / `resultJson`）。这样无需为每个 `@Remote` 接口生成 protobuf 代码，同时保留标准 gRPC 截止时间、metadata 与传输能力。参数与返回值由 Jackson 序列化（已注册 `JavaTimeModule`）；泛型集合元素类型与流式 RPC 暂不在此通用信封覆盖范围内。

## 生命周期

`GrpcServerLifecycle` 监听 `ContextRefreshedEvent`，在 Guice 容器就绪后绑定端口；服务端与客户端通道在 `app.shutdown` 阶段通过 `@PreDestroy` 回调关闭。

## 下一步

- [作用域值 ThreadValue](/zh/guide/thread-value)
- [配置体系](/zh/guide/configuration)
- [测试](/zh/guide/testing)
