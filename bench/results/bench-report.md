# Tenon MVC 压测报告

## 核心结论

- **峰值吞吐（WARN 日志）**：`GET /users/meta` 64 并发 **63,296 QPS**（P99 4.80ms）；`GET /users/1` 64 并发 **59,627 QPS**（P99 5.57ms）；`GET /users` 128 并发 **48,593 QPS / 13.21 MB/s**（P99 15.01ms）。
- **日志是最大瓶颈**：同一固定 22 线程配置下，把 `GET /users/1` 的 2 条 INFO 日志关掉后，3 轮中位数从 **21,014 QPS 升至 48,342 QPS（2.30×，+130%）**，P99 从 11.82ms 降至 7.35ms；62 秒 INFO 压测写出 314 MB 日志（约 5 MB/s）。
- **线程模型**：真 WARN 下固定池（22 线程）与虚拟线程（200 上限）吞吐接近，固定池略高约 7%–14%（GET 中位数 48,342 vs 45,360 QPS；POST 50,144 vs 43,813 QPS），P99 基本持平。此前 INFO 场景下虚拟线程低 25%，主要是同步日志锁竞争被高并发虚拟线程放大所致。
- **稳定性**：全部场景 `errors=0`、`bad_status=0`，无异常堆栈；G1 Young GC 暂停约 4–21ms，无 Full GC。
- **Spring Boot 4 对照**：同机同参数下（`GET /users/1`，3 轮中位数），低并发 Tenon 略优（c=1：7,753 vs 6,914 QPS）；c=22 基本持平（41,827 vs 42,332）；c=64 Spring Boot 4（Tomcat 22 线程 + Jackson 3）反超 **62,848 vs 47,096 QPS（+33%）**，P99 3.77ms vs 8.08ms；c=128 两者接近（56,380 vs 58,078），但 Spring Boot 4 尾延迟更低。详见第 6 节。
- **第三轮优化后（第 10 节）**：启用 kqueue 原生传输并继续消除热路径分配后，同窗口 3 轮交错中位数 Tenon 在 c=1（1.44×）、c=22（1.05×）反超 SB4，c=8 仍落后约 5%；SB4 在 c≥64 稳定出现约 1.8–2.0s 周期性停顿，高并发倍数不作为性能优势依据，中高并发 P99 仍以 SB4 更低。

## 环境与复现

| 项 | 值 |
| --- | --- |
| 机器 | macOS darwin/arm64，11 核，36 GB 内存 |
| JVM | Java 25.0.4 LTS，`-Xms1g -Xmx1g`，G1 GC |
| 被测产物 | `examples/example-mvc/target/example-mvc-1.0.0-SNAPSHOT-all.jar`（27.2 MB） |
| 端口 | 18080（8080 被本机 `tenon-admin` 占用，未触碰） |
| 默认业务执行器 | `fixed pool (22 threads)`（`bizThreads = max(2, cpus * 2)`，`virtual-threads=false`） |
| 压测器 | `bench/loadtest.go`，Go 1.27.1，HTTP/1.1 keep-alive 连接池，每轮 2s 预热 + 6s 计时 |
| 一键复现 | `cd bench && ./run.sh fixed`（可选 `default|virtual|overload|springboot4|springboot4-virtual|compare`，端口/时长/预热可追加参数） |
| Spring Boot 4 对照产物 | `bench/springboot4/target/springboot4-bench.jar`（Spring Boot 4.2.1 / Tomcat 11 / Jackson 3.1.9，19 MB） |
| 噪声说明 | 客户端与服务端同机运行，后台有其他 Java 进程，单轮吞吐存在约 ±15% 波动；结论以 3 轮中位数为准 |

### 日志配置注意点

`ConfigLoader.applyLogging` 读取的是 `logging.logger."root".level` 与 `logging.appender.console.*` / `logging.appender.file.*`。早期示例 `config.yml` 把 `console:` / `file:` 嵌套在 `"root"` 下，不会设置 root level（保持默认 INFO）；现已将全部示例与压测配置统一为 `logging.appender` 写法。早期采集的 INFO 基线结果归档在 `results/info-baseline/`。

## 1. GET /users/1 并发梯度（WARN 日志，固定 22 线程）

路径参数绑定 + Context 注入 + 3 个拦截器 + Jackson 序列化，无业务日志。

| 并发 | QPS | Avg | P50 | P95 | P99 | 错误 |
| ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 1 | 9,113 | 0.11ms | 0.07ms | 0.21ms | 0.61ms | 0 |
| 8 | 34,572 | 0.22ms | 0.16ms | 0.49ms | 1.09ms | 0 |
| 22 | 41,280 | 0.48ms | 0.33ms | 1.25ms | 2.86ms | 0 |
| 64 | 59,627 | 0.94ms | 0.66ms | 2.73ms | 5.57ms | 0 |
| 128 | 54,240 | 2.06ms | 1.36ms | 6.53ms | 12.66ms | 0 |

## 2. GET /users/1 并发梯度（WARN 日志，虚拟线程 200）

| 并发 | QPS | Avg | P50 | P95 | P99 | 错误 |
| ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 1 | 7,813 | 0.12ms | 0.09ms | 0.24ms | 0.61ms | 0 |
| 8 | 33,913 | 0.22ms | 0.17ms | 0.48ms | 1.00ms | 0 |
| 22 | 46,937 | 0.43ms | 0.31ms | 1.07ms | 2.25ms | 0 |
| 64 | 53,523 | 1.07ms | 0.76ms | 2.93ms | 5.87ms | 0 |
| 128 | 54,763 | 2.04ms | 1.45ms | 6.00ms | 12.48ms | 0 |

## 3. 不同接口路径对比（WARN 日志，固定 22 线程）

| 接口 | 并发 | QPS | 带宽 | P50 | P95 | P99 | 覆盖路径 |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | --- |
| `GET /users/meta` | 64 | **63,296** | 0.97 MB/s | 0.58ms | 2.44ms | 4.80ms | 201 + 显式 `Response.body` + header |
| `GET /users/1` | 64 | 59,627 | 6.60 MB/s | 0.66ms | 2.73ms | 5.57ms | 路径参数 + Context + 3 拦截器 + User JSON |
| `GET /users/secure` | 64 | 54,313 | 1.86 MB/s | 0.69ms | 2.87ms | 6.16ms | 拦截器读取 header + Map JSON |
| `GET /users` | 64 | 51,928 | 11.44 MB/s | 0.73ms | 3.05ms | 6.33ms | 列表 Jackson 序列化 |
| `POST /users` | 64 | 46,767 | 2.36 MB/s | 0.81ms | 3.42ms | 6.59ms | JSON 反序列化 + Map 写入 + 序列化 |
| `GET /users/meta` | 128 | 61,670 | 0.94 MB/s | 1.20ms | 5.20ms | 11.55ms | 轻量接口高并发 |
| `POST /users` | 128 | 50,575 | 2.56 MB/s | 1.41ms | 6.96ms | 13.27ms | 写路径高并发 |
| `GET /users` | 128 | 48,593 | **13.21 MB/s** | 1.44ms | 7.58ms | 15.01ms | 带宽峰值 |

## 4. 日志开销与线程模型对照（c=64，各 3 轮中位数）

| 场景 | 日志 | QPS 中位数（范围） | P99 中位数 |
| --- | --- | --- | ---: |
| 固定池 22，`GET /users/1` | INFO | 21,014（18,870–22,159） | 11.82ms |
| 固定池 22，`GET /users/1` | WARN | **48,342**（47,684–48,559） | **7.35ms** |
| 虚拟线程 200，`GET /users/1` | WARN | 45,360（43,379–49,473） | 7.77ms |
| 固定池 22，`POST /users` | WARN | 50,144（45,962–53,407） | 7.87ms |
| 虚拟线程 200，`POST /users` | WARN | 43,813（39,503–59,295） | 8.57ms |

INFO 基线原始数据在 `results/info-baseline/`。

## 瓶颈分析与建议

1. **同步日志 I/O 是首要瓶颈**：关闭 2 条 INFO 日志带来 2.3× 吞吐提升。生产务必使用 `logging.logger."root".level: WARN`（或更高级别），需要审计日志时改用异步 appender，避免 `System.out` 同步锁竞争。
2. **线程模型选择**：无阻塞 IO 的短接口上固定池与虚拟线程差异不大（固定池略优）；虚拟线程应留给数据库/远程调用等阻塞等待型业务，并配合足够大的 `biz-threads` 上限。
3. **JSON 编解码**：`POST /users` 比 `GET /users/meta` 低约 26%，主要开销在 Jackson 反序列化与对象构造；极限吞吐场景可复用 `ObjectReader`/`ObjectWriter` 或缓存序列化器。
4. **背压**：初测时固定池使用无界队列，128 并发下 P99 升至约 12.7ms（INFO 下 30ms+），且慢业务下队列会无限堆积。现已落地有界队列 + 503 快速失败 + 排队超时，见下一节实测。
5. **GC 与稳定性**：堆固定 1GB 下 Young GC 4–21ms，无 Full GC，全部场景零错误，核心分发路径未见明显泄漏。

## 过载保护验证（有界队列 + 503 快速失败 + 排队超时）

配置 `bench/configs/overload/config.yml`：`biz-threads: 4`、`biz-queue-capacity: 8`、`biz-queue-timeout-millis: 300`；慢接口 `GET /users/slow?ms=400` 固定阻塞 400ms，使业务线程与队列持续饱和。

```bash
cd bench && ./run.sh overload 18081 6 2 | tee results/overload.txt
```

| 并发 | QPS | 503 数 | 503 占比 | P50 | P99 | max | errors |
| ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 8 | 19.2 | 60 | 48.4% | 403.75ms | 509.37ms | 510.06ms | 0 |
| 16 | 29,014.8 | 187,331 | 99.97% | 0.09ms | 0.57ms | 624.28ms | 0 |
| 32 | 76,484.2 | 493,341 | 99.99% | 0.15ms | 1.20ms | 614.82ms | 0 |
| 64 | 96,471.5 | 621,934 | 99.99% | 0.29ms | 2.40ms | 617.44ms | 0 |

结论：过载时多余请求在毫秒级被 503（带 `Retry-After: 1`）快速拒绝，P99 稳定在 3ms 以内，无连接错误、无内存堆积；仅被接纳的请求耗时约 400–620ms。框架层与 JUnit 回归测试见 `ServerOverloadTest`、`QueueTimeoutTest`。

## 6. Spring Boot 4 对照压测

独立示例工程位于 `bench/springboot4/`（不纳入 Tenon Maven 构建），使用 Spring Boot **4.2.1** 的 `spring-boot-starter-webmvc`（Tomcat 11 + Spring MVC 7 + Jackson 3.1.9），复刻 `example-mvc` 的路由、拦截器链、响应头与 JSON 输出。

### 对齐条件

| 项 | 两边一致的配置 |
| --- | --- |
| JVM / 堆 | JDK 25.0.4，`-Xms1g -Xmx1g`，G1 GC |
| 压测器 | `bench/loadtest.go`，HTTP/1.1 keep-alive，每轮 2s 预热 + 6s 计时 |
| 日志 | root `WARN`，无业务 INFO 日志 |
| 工作线程 | 22（Tenon `biz-threads=22`；Spring Boot `server.tomcat.threads.max=22`） |
| 响应体 | 逐字节一致：`GET /users/1` 116 B、`GET /users` 231 B、`POST /users` 53 B、`GET /users/meta` 16 B、`GET /users/secure` 30 B |
| 拦截器 | `TimingInterceptor` + `AuthInterceptor` 等价实现，响应头一致 |

特别处理：Jackson 3 默认会从 3 参构造器推断 creator，导致 `POST /users` 反序列化时自动生成日期字段；`springboot4` 的 `User` 改用静态工厂 `User.of(...)` + `@JsonInclude(NON_NULL)`，使 POST 响应与 Tenon（Jackson 2 + 无参构造）完全一致。

### 6.1 `GET /users/1` 并发梯度（各 3 轮中位数）

```bash
cd bench && ./run.sh compare 18080 6 2
# 原始数据：results/tenon-fixed.txt、results/tenon-fixed-repeat.txt、
#          results/springboot4.txt、results/springboot4-repeat.txt、
#          results/springboot4-virtual.txt、results/springboot4-virtual-repeat.txt
```

| 并发 | Tenon fixed QPS | SB4 Tomcat22 QPS | SB4 / Tenon | Tenon P99 | SB4 P99 | SB4 virtual QPS |
| ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 1 | 7,753 | 6,914 | 0.89× | 0.54ms | 0.73ms | 7,025 |
| 8 | 33,851 | 35,896 | 1.06× | 1.01ms | 0.84ms | 30,508 |
| 22 | 41,827 | 42,332 | 1.01× | 2.89ms | 1.68ms | 43,347 |
| 64 | **47,096** | **62,848** | **1.33×** | 8.08ms | 3.77ms | 57,214 |
| 128 | 56,380 | 58,078 | 1.03× | 11.94ms | 7.43ms | 55,913 |

全部场景 `errors=0`、`bad_status=0`。

### 6.2 多接口对比（c=64，单轮）

```bash
cd bench
./run.sh fixed 18080 6 2 endpoints | tee results/endpoints-tenon.txt
./run.sh springboot4 18080 6 2 endpoints | tee results/endpoints-springboot4.txt
```

| 接口 | Tenon QPS | Tenon P99 | SB4 QPS | SB4 P99 | 响应体 |
| --- | ---: | ---: | ---: | ---: | ---: |
| `GET /users/meta` | 36,890 | 10.43ms | 22,467 | 12.95ms | 16 B |
| `GET /users/1` | 32,724 | 10.89ms | 32,722 | 6.65ms | 116 B |
| `GET /users` | 40,787 | 7.45ms | 48,525 | 4.43ms | 231 B |
| `GET /users/secure` | 44,580 | 7.64ms | 35,874 | 7.05ms | 30 B |
| `POST /users` | 32,374 | 11.61ms | 31,403 | 7.05ms | 53 B |

注：本节为独立会话的单轮采集，绝对 QPS 不与 6.1 跨会话直接比较，只看同一会话内 Tenon 与 Spring Boot 4 的相对差异。

### 6.3 结论与差异原因

1. **整体同一量级**：低并发（c=1）Tenon 延迟与吞吐略优；c=8/22/128 两者相差约 0–6%；c=64 Spring Boot 4 领先约 33% 且 P99 更低。
2. **栈差异**：Spring Boot 4 使用 Jackson 3.1.9（序列化路径较 Jackson 2.17.2 更轻）与 Tomcat 11 成熟的连接/keep-alive 复用；Tenon 经 EventLoop → 业务队列交接，且当前工作区已包含「有界队列 + 503 快速失败 + 排队超时」改造，每请求额外一次定时队列操作。
3. **与旧报告数值差异的说明**：本报告第 1–4 节的 59,627 QPS 为过载保护改造前的历史数据；第 6 节 Tenon 连续 3 轮约 47,000 QPS（c=64）是引入每请求定时器的版本，后续已在第 7 节消除该开销并复测至 58,457 QPS。跨会话绝对 QPS 受主机负载波动影响，对比应以同批交错数据为准。
4. **虚拟线程**：两边在纯内存、无阻塞 IO 接口上开启虚拟线程都没有吞吐收益（SB4 virtual c=64 中位数 57,214 vs Tomcat 22 线程 62,848），与第 4 节 Tenon 的结论一致；虚拟线程应留给阻塞型业务。

## 7. 热路径优化落地与复测

针对第 6 节差距，按 JFR 采样结果落地四项改造（全部保持 Java 17 编译基线、过载语义与响应体不变）：

| 优先级 | 改动 | 文件 | 解决的问题 |
| --- | --- | --- | --- |
| P0-1 | 新增 `QueueTimeoutExecutor`：入队时间戳 + 单低频回收线程（仅积压时启动）+ 出队精确校验，替代每请求 `ScheduledFuture` | `tenon-web/.../codec/QueueTimeoutExecutor.java`、`HttpHandler.java`、`TenonServer.java` | 高并发下 EventLoop 优先队列堆积已取消定时器 |
| P0-2 | `ThreadValue` 的 ScopedValue 反射改 `MethodHandle.invokeExact`；新增 `runInScope` 免去每请求 `Scope` 与预绑定 Map | `tenon-core/.../thread/ThreadValue.java`、`HttpHandler.java` | 每请求多次 `Method.invoke` 与 `LinkedHashMap` 分配 |
| P1-3 | 无查询串跳过 `QueryStringDecoder`；IP 头用 Netty `HttpHeaders.get(AsciiString)`；空 `filterHeaders` 复用 `Collections.emptyMap()` | `tenon-web/.../adapt/RequestContext.java`、`HttpHandler.java` | EventLoop 上 7×N 头线性扫描与临时 Map |
| P2-5 | `java.util.Date` 改用不可变 `DateTimeFormatter` 序列化器 | `tenon-web/.../codec/JacksonObjectMapperFactory.java` | Jackson 每次写 `Date` 克隆 `SimpleDateFormat` |

**JFR 验证（c=64，6s，profile 采样）**：`ScheduledFutureTask`、`DecimalFormat`、`DateFormatSymbols`、`ThreadValue$Scope` 分配样本均为 **0**；`String[]` 从 118 降至 18。

**交错复测（`results/p0-p1-p2-interleaved.txt`，Tenon / SB4 交替各 3 轮，中位数）**：

| 并发 | 改造前 Tenon | 改造后 Tenon | 提升 | 同窗口 SB4 | SB4 / 改造后 Tenon | Tenon P99 | SB4 P99 |
| ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 1 | 7,753 | 12,148 | +56.7% | 11,180 | 0.92× | 0.38ms | 0.48ms |
| 8 | 33,851 | 43,313 | +27.9% | 50,129 | 1.16× | 0.90ms | 0.69ms |
| 22 | 41,827 | 51,551 | +23.2% | 54,594 | 1.06× | 2.90ms | 1.69ms |
| 64 | 47,096 | 58,457 | +24.1% | 59,865 | 1.02× | 7.84ms | 4.00ms |
| 128 | 56,380 | 57,087 | +1.3% | 47,398 | 0.83× | 14.11ms | 7.34ms |

全部 `errors=0`、`bad_status=0`；详细原始数据见 `results/p0-1-queue-timer.txt`、`results/p0-1-interleaved.txt`、`results/p0-p1-p2-interleaved.txt`、`results/p0-1-overload.txt`。

**回归验证**：JDK 25 全量 `258 tests, 0 failures, 0 errors`（含 `ThreadValueTest`、`ServerOverloadTest`、`QueueTimeoutTest`、`SerializationHttpTest`）；JDK 17 编译基线通过。过载语义不变（4 线程 / 队列 8 / 超时 300ms，c=64 时 64,482 QPS、99.99% 503 快速失败、errors=0）。

**剩余差距**：SB4 在中高并发下 P99 仍较低（c=64 4.00ms vs 7.84ms），主要来自 Netty 响应头 `DefaultHeaders$HeaderEntry`、`RequestContext` 的常驻 Map 与 `ArgumentResolver`/`InterceptorChain` 每请求反射。第 8 节继续落地这些优化。

## 8. 预编译与池化优化（P1-4 / P2）

针对第 7 节剩余热点继续改造：

| 改动 | 文件 | 解决的问题 |
| --- | --- | --- |
| 启动期预编译 `CompiledRoute`：`ArgumentBinder[]` + `MethodHandle.bindTo().asSpreader()`（void 方法经 `filterReturnValue` 返回 null，不可访问时自动回退反射） | `tenon-web/.../adapt/CompiledRoute.java`（新增）、`ArgumentResolver.java`、`HttpHandler.java` | 每请求 `getParameters()`/`getAnnotations()`/`method.invoke` 与异常包装 |
| 拦截器按 order 预编译为静态/动态数组，请求期不再 `ArrayList` + `Comparator` + `sort` | `tenon-web/.../intercept/InterceptorChain.java`、`HttpHandler.java` | 每请求排序与列表分配 |
| `PathMatcher` 预编译 pattern 段；`RouteTrie` 规范化路径直接逐段遍历，无参数路由不分配 Map | `tenon-web/.../route/PathMatcher.java`、`RouteTrie.java`、`RouteNode.java` | 每请求多次 `String.split` 正则与 `cleanPath` 二次扫描 |
| `ResponseWriter.writeJson` 写池化 `ByteBuf`，缓存 `AsciiString` Content-Type | `tenon-web/.../adapt/ResponseWriter.java` | `writeValueAsBytes` 的 `byte[]` 与包装分配 |
| `RequestContext` 的 headers/cookies 快照按需构建，单头查询直连 Netty；空 body 复用 `EMPTY_BYTES` | `tenon-web/.../adapt/RequestContext.java` | 每请求 `HashMap`/`LinkedHashMap`/`byte[]`/`String` |

**JFR 复核（c=32）**：`String[]`、`ArrayList`、`Comparator` 退出热点榜，`LinkedHashMap` 60→31 样本；`ScheduledFutureTask`/`DecimalFormat`/`ThreadValue$Scope` 仍为 0。

**交错三轮中位数（`results/p1-p2-final-interleaved.txt`）**：

| 并发 | Tenon QPS | Tenon P99 | SB4 QPS | SB4 P99 | SB4 / Tenon |
| ---: | ---: | ---: | ---: | ---: | ---: |
| 1 | 17,437 | 0.21ms | 13,810 | 0.34ms | 0.79× |
| 8 | 74,795 | 0.39ms | 64,937 | 0.43ms | 0.87× |
| 22 | 73,036 | 1.84ms | 79,507 | 0.94ms | 1.09× |
| 64 | 78,600 | 5.45ms | 16,129※ | 2.43ms | 0.21×※ |
| 128 | 84,260 | 8.88ms | 31,445※ | 11.85ms | 0.37×※ |

※ 本批 SB4 在 c=64/128 出现约 1.8–3.5s 的周期性停顿（`max=1849~3470ms`，`errors=2~11`），独立复跑三轮 `results/p1-p2-sb4-stability.txt` 仍可复现（c=64 22k–40k QPS），故不作为 Tenon 性能倍数的依据；请以第 7 节稳定批次的同窗口数据（c=64 Tenon 58,457 vs SB4 59,865）衡量两者差距，并注意绝对 QPS 受主机负载影响。

**回归验证**：JDK 25 全量 `258 tests, 0 failures, 0 errors`（含路由、路径匹配、拦截器、序列化、上传下载、校验、过载全部用例）；JDK 17 编译基线通过；过载压测 `results/p1-p2-overload.txt` c=64 达 107,338 QPS、99.99% 503 快速失败、errors=0；`git diff --check` 与 `bash -n bench/run.sh` 通过。

**后续可选项**：Tenon 当前主要分配已收敛到 Netty 响应头 `DefaultHeaders$HeaderEntry` 与业务对象（`DefaultResponse`/`DefaultContext`），进一步压榨需复用响应头模板或引入对象池，收益有限且复杂度明显上升；真实业务场景（DB/远程调用/JSON 大报文）见第 9 节。

## 9. 真实业务场景压测与调优

工程位于 `bench/realworld/`（独立于 Tenon 反应堆）：H2 2.6.260 + MyBatis 3.5.20 + HikariCP 22 + gRPC 1.86.0 / protobuf 3.25.9，共享一个框架中立的 `PricingBackend`（19090）。Tenon 通过 `GrpcTransport.stub()` 复用 channel 与 `RpcContext` 传播，Spring Boot 4.2.1 通过原生 `ManagedChannel` stub；两边 22 业务/Tomcat 线程、22 连接池、`-Xms1g -Xmx1g`、root `WARN`，五类接口响应体**逐字节一致**（2459 B / 123,916 B / 2560 B / 49,855 B / 49 B）。详见 [realworld/README.md](../realworld/README.md)。

### 9.1 场景与调优前基线（`results/realworld-compare-r1.txt`，2 轮中位数）

| 场景 | 请求 | `c=8` Tenon / SB4 | `c=22` Tenon / SB4 | `c=64` Tenon / SB4 |
| --- | --- | ---: | ---: | ---: |
| `db` | `GET /api/orders/1` | 45,661 / 47,246 | 42,337 / 35,693 | 38,631 / 41,241 |
| `json` | `GET /api/orders/page?size=50`（124 KB） | **5,222 / 3,797** | **5,091 / 3,100** | **4,160 / 3,012** |
| `rpc` | `GET /api/orders/quote?id=1`（DB+1 gRPC） | **23,634 / 19,948** | **22,590 / 19,650** | 19,317 / 19,355 |
| `batch` | `POST /api/orders/batch`（112 KB 入站+事务写） | 442 / 405 | 148 / 148 | 19（503=70/56）/ 40 |
| `mixed` | `GET /api/orders/mixed?size=20&rpc=4` | **3,435 / 2,846** | **4,898 / 4,002** | **5,014 / 2,077** |

**暴露的两个真实业务缺陷（已修复）**：

1. Tenon `OrderService` 声明为 `final`，`AopModule.AdvisedClassMatcher` 跳过 final 类，导致 `@Transactional` 未生效；移除 `final` 后通过 `SqlSessionContext.current("db1") != null` 确认事务已绑定。
2. 批量写固定主键的 `DELETE + INSERT` 在并发下触发 H2 主键冲突；改为两边统一用 `AtomicLong` 分配唯一订单 ID 并纯 `INSERT`，符合「批量创建订单」语义。

### 9.2 框架层调优

JFR（`c=22 json` + `c=8 batch` + `c=8 rpc`）显示分配热点为 `byte[]`（1,528 样本）、H2 MVStore 游标/行对象、MyBatis `PropertyTokenizer`/`MetaObject`。据此落地：

| 改动 | 文件 | 解决的问题 |
| --- | --- | --- |
| `RequestContext.getBody()` 改为懒解码并新增 `getBodyBytes()`；`ArgumentResolver` BODY 绑定直接 `objectMapper.readValue(byte[], type)` | `tenon-web/.../adapt/RequestContext.java`、`ArgumentResolver.java` | 112 KB 入站 JSON 的 `byte[] → String → byte[]` 双份分配与拷贝 |
| `ResponseWriter.writeJson` 按集合规模预分配池化 `ByteBuf`（4–64 KB） | `tenon-web/.../adapt/ResponseWriter.java` | 124 KB 响应从 256 B 起多次扩容复制 |
| 排队超时 `2000 → 5000 ms`（业务配置） | `bench/realworld/configs/tenon/config.yml`、`tenon-app/src/main/resources/config.yml` | 慢事务在高并发下被误判为排队超时（保留有界队列 + 503 保护） |

### 9.3 调优后对比（`results/realworld-compare-tuned.txt`，2 轮中位数）

| 场景 | `c=8` Tenon / SB4 | `c=22` Tenon / SB4 | `c=64` Tenon / SB4 |
| --- | ---: | ---: | ---: |
| `db` | 37,412 / 43,183 | 30,765 / 32,948 | 40,615 / 37,915 |
| `json` | **4,749 / 3,339** | **4,381 / 3,418** | **4,132 / 2,849** |
| `rpc` | **23,947 / 14,747** | 19,626 / 18,703 | **17,177 / 14,856** |
| `batch` | 371 / 381 | 195 / 209 | 16（503=6/0）/ 13 |
| `mixed` | **4,313 / 1,440** | 2,976 / 3,228 | **4,066 / 1,944** |

**关键变化**：`batch c=64` 的 503 拒绝从 70/56 次降至 6/0 次，与 SB4 的差距从 2.11× 劣势收窄至基本持平（SB4/Tenon 0.78×）；大 JSON 响应与混合场景 Tenon 保持稳定优势。表中绝对 QPS 受同机负载波动影响（第 2 轮两边 `db c=22` 均明显下降），倍率结论以同窗口比较为准。

**瓶颈判断**：真实业务链路在 `c >= 22` 时主要受 H2 内存库 JOIN 查询与批量事务写约束（两边共享同一 DB 特性），框架层优化对 `json`/`mixed` 的收益显著，对 `batch` 的收益主要体现为消除排队超时误杀；生产环境应把慢写接口与读接口隔离到独立线程池与连接池，并接入真实数据库（MySQL/PostgreSQL）复测。

**回归验证**：JDK 25 全量 `258 tests, 0 failures, 0 errors`；JDK 17 编译基线通过；`git diff --check` 与 `bash -n bench/realworld/run.sh` 通过。

## 10. 第三轮优化：原生传输与热路径去分配（P3）

目标是把 MVC 吞吐推过 Spring Boot 4。第 8 节收敛后剩余开销集中在 EventLoop 侧对象创建、NIO selector 系统调用、响应头编码与业务池交接包装，本轮按「零新增依赖、语义不变」落地六项改造（JDK 17 编译基线不变，响应体逐字节不变）：

| 改动 | 文件 | 解决的问题 |
| --- | --- | --- |
| 自动选择 kqueue（macOS）/ epoll（Linux）原生传输，不可用时回退 NIO；worker EventLoop 从 2×CPU（22）改为按核数（11）；开启 `TCP_NODELAY` | `tenon-web/.../TenonServer.java` | `netty-all` 已随 fat jar 携带各平台 native 库，此前一直用 NIO；44 个 Netty/业务线程在 11 核上产生额外上下文切换 |
| HTTP/1.1 不再写 `Connection: keep-alive`（HTTP/1.0 需确认或非 keepAlive 时才写 `Connection: close`/`keep-alive`） | `tenon-web/.../adapt/ResponseWriter.java` | 每响应少一个 `DefaultHeaders$HeaderEntry` 与约 24 B 编码，HTTP/1.1 默认持久连接语义等价 |
| 无 `RequestFilter` 时跳过 `DefaultResponse`/`DefaultRequest`/`DefaultContext` 构造，直接以 `Collections.emptyMap()` 传递过滤头 | `tenon-web/.../codec/HttpHandler.java` | EventLoop 上每请求 3 个对象 + `LinkedHashMap` + `unmodifiableMap` 包装 |
| 缓存 `DefaultResponse` 的 unmodifiable headers 视图 | `tenon-web/.../context/DefaultResponse.java` | 每次 `headers()` 调用新建包装对象 |
| `QueueTimeoutExecutor` 去掉 `TimedEntry` 包装，入队时间戳与过期 CAS 由 `BusinessTask` 自身承担 | `tenon-web/.../codec/QueueTimeoutExecutor.java`、`HttpHandler.java` | 每请求 `TimedEntry` + `AtomicBoolean` 两个对象；排队超时、503 快速失败与 `Retry-After` 语义不变 |
| `RequestContext` 懒化 `attributes` 与 `realIp` | `tenon-web/.../adapt/RequestContext.java` | 每请求 `HashMap` 与 7 次 IP 头哈希查找（改为 `getRealIp()` 首次调用时解析） |

**交错三轮中位数（`results/p3-final-interleaved.txt`，`GET /users/1`，Tenon / SB4 交替各 3 轮）**：

| 并发 | Tenon QPS | SB4 QPS | Tenon / SB4 | Tenon P99 | SB4 P99 |
| ---: | ---: | ---: | ---: | ---: | ---: |
| 1 | **20,284** | 14,084 | **1.44×** | 0.16ms | 0.35ms |
| 8 | 64,682 | **68,121** | 0.95× | 0.53ms | 0.40ms |
| 22 | **81,655** | 77,833 | **1.05×** | 2.04ms | 1.08ms |
| 64 | **90,650** | 40,518 | 2.24×※ | 5.42ms | 2.26ms |
| 128 | **88,001** | 36,614 | 2.40×※ | 9.56ms | 7.26ms |

※ 本批 SB4 在 c=64 三轮均出现约 1.84–1.95s 的周期性停顿（`max=1839~1950ms`），c=128 三轮各有 4–6 个 `errors`；另一批 3 轮交错（`results/p3-interleaved.txt`）也稳定复现同一现象，故 c≥64 的倍数不作为 Tenon 性能优势依据。Tenon 全部场景 `errors=0`、`bad_status=0`、`status_503=0`。

**与第 8 节同窗口比值对比**：c=22 从 0.92×（Tenon 落后 8%）转为 1.05×（领先 5%）；c=1 从 1.26× 提升到 1.44×；c=8 从 1.15× 变为 0.95×（本批 SB4 该点偏高，绝对 QPS 受同机负载波动影响，两批 Tenon c=8 中位数分别为 71,626 与 64,682）。

**结论**：**吞吐上已在 c=1、c=22 及高并发点超过 SB4**，其中 c=22 是本轮新增的反超点；但 **尾延迟尚未全面超过**，c≥8 的 P99 仍高于 SB4（c=22 2.04ms vs 1.08ms），主要来自 EventLoop → 业务池交接与排队，以及 Netty 响应头编码。若追求 P99 对齐，后续可选项为：响应写回批量 flush、按路由类型选择 inline dispatch（需保留阻塞隔离边界）、或复用响应头模板；三者复杂度与语义风险都明显高于本轮改动，收益预计有限。

**回归验证**：JDK 25 全量 `254 tests, 0 failures, 0 errors`（含 `QueueTimeoutTest`、`ServerOverloadTest`、路由/序列化/上传下载/校验全部用例）；过载压测 `results/p3-overload.txt` c=64 达 **116,430 QPS**、99.99% 503 快速失败、`errors=0`，过载语义不变；`curl` 复核 `GET /users/1` 响应头（`content-length: 116` 与 SB4 一致，无 `Connection` 头），`git diff --check` 通过。

### 10.1 Netty 4.2 IoHandler API 迁移

Netty 4.2.22 中 `EpollEventLoopGroup`、`KQueueEventLoopGroup`、`NioEventLoopGroup` 已标注 `@Deprecated`，官方替代方案为 `MultiThreadIoEventLoopGroup` + `XxxIoHandler.newFactory()`。本轮把原生传输改为新写法，不改变线程模型与语义：

| 项目 | 说明 |
| --- | --- |
| 事件循环 | `newEventLoopGroup(threads, IoHandlerFactory)` 统一返回 `new MultiThreadIoEventLoopGroup(threads, factory)` |
| 工厂选择 | `KQueueIoHandler.newFactory()` → `EpollIoHandler.newFactory()` → `NioIoHandler.newFactory()`（内部自带 `ensureAvailability()`） |
| 一致性 | 新增 `Transport` record，一次性绑定 handler 工厂、匹配的 `ServerChannel` 类型与诊断名，避免三处各自探测 `isAvailable()` |
| 未废弃项 | `ServerBootstrap.channel(Class)` 与三个 `*ServerSocketChannel` 类本身未废弃（Epoll 仅一个重载构造器废弃），保持原有 `channel(...)` 用法 |

**验证**：`mvn -Dmaven.compiler.showDeprecation=true clean compile`（`release 17`）tenon-web 45 个源文件零 deprecation 警告；JDK 25 单独 `javadoc` 校验通过；启动时日志 `Transport: kqueue`，线程栈为 `KQueueIoHandler.run` → `SingleThreadIoEventLoop.runIo`，线程名 `multiThreadIoEventLoopGroup-*`；JDK 25 全量 `254 tests, 0 failures, 0 errors`。

**性能复验**（`results/p3-newapi-check.txt`、`results/p3-newapi-check-r2.txt`，两轮 Tenon fixed 梯度压测）：

| 并发 | 第 1 轮 QPS | 第 2 轮 QPS | 第 10 节中位数 | 结论 |
| ---: | ---: | ---: | ---: | --- |
| 1 | 18,122 | 21,294 | 20,284 | 同量级 |
| 8 | 75,815 | 79,800 | 64,682 | 略优 |
| 22 | 73,643 | 87,090 | 81,655 | 同量级 |
| 64 | 80,787 | 86,762 | 90,650 | 同量级 |
| 128 | 77,536 | 81,388 | 88,001 | 同量级 |

两轮均 `errors=0`、`bad_status=0`、`status_503=0`，与第 10 节交错中位数同量级，API 迁移无性能回归。
