# Spring Boot 4 MVC 压测对照基线

独立的 Spring Boot 4 示例工程，使用相同的压测器、JVM、请求负载与并发梯度与 Tenon MVC 对比。刻意放在 Tenon Maven 反应堆之外，保证框架构建不引入任何 Spring 依赖。

## 构建与运行

需要 JDK 17+（本次压测在 JDK 25.0.4 上完成）。

```bash
cd bench/springboot4
mvn package -DskipTests
java -Xms1g -Xmx1g -jar target/springboot4-bench.jar --server.port=18080
```

环境变量（由 `src/main/resources/application.yml` 读取）：

| 变量 | 默认值 | 含义 |
| --- | --- | --- |
| `BENCH_PORT` | `18080` | HTTP 端口 |
| `BENCH_TOMCAT_MAX` | `22` | Tomcat 工作线程数（对齐 Tenon `worker-threads=22`） |
| `BENCH_TOMCAT_MIN` | `22` | Tomcat min-spare 线程数 |
| `BENCH_VIRTUAL` | `false` | `true` 启用 `spring.threads.virtual.enabled`（Tomcat 虚拟线程） |

## 与 Tenon `example-mvc` 的对齐点

| 项 | Tenon | Spring Boot 4 |
| --- | --- | --- |
| 技术栈 | Netty 4.2 + Tenon MVC | Tomcat 11 + Spring MVC 7（`spring-boot-starter-webmvc` 4.2.1） |
| JSON | Jackson 2.17.2 | Jackson 3.1.9（`tools.jackson.core`） |
| 工作线程 | 固定池 22 / 虚拟线程 200 | Tomcat 22 线程 / 虚拟线程 |
| 日志 | root `WARN` | root `WARN` |
| 堆 | `-Xms1g -Xmx1g` | `-Xms1g -Xmx1g` |
| 路由 | `/users`、`/users/{id}`、`/users/meta`、`/users/secure`、`/users/slow` | 完全一致 |
| 拦截器 | `TimingInterceptor` + `AuthInterceptor` | 等价 `HandlerInterceptor` 链 |
| 响应头 | `X-Tenon-Request-Id`、`X-Timing-Cost-Ms`、`X-Interceptor-Trace` | 完全一致 |
| 响应体 | `yyyy-MM-dd HH:mm:ss`（`GMT+8`）、`NON_NULL` | 逐字节一致：`GET /users/1` 116 B、`POST /users` 53 B、`GET /users` 231 B |

Jackson 3 默认从构造器推断属性 creator，会导致 `POST /users` 反序列化时自动生成日期字段；因此 `User` 使用静态工厂 `User.of(...)` 与 `@JsonInclude(NON_NULL)`，使 POST 响应与 Tenon 的 Jackson 2 行为逐字节一致。

## 对比运行

在 `bench/` 下执行：

```bash
./run.sh compare 18080 6 2
# 或单独运行：
./run.sh springboot4 18080 6 2
./run.sh springboot4-virtual 18080 6 2
./run.sh springboot4 18080 6 2 endpoints
```

结果见 [../results/bench-report.md](../results/bench-report.md)。
