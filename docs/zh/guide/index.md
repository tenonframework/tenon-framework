# 框架简介

Tenon 是一个基于 **Guice 7** 和 **Netty 4** 的轻量级 Java 应用框架，提供 JAX-RS 风格路由、小型 IOC 容器、Guice 方法拦截式 AOP、多数据源 MyBatis 集成和嵌入式 HTTP 服务器。

## 设计取向

| 取向 | 具体做法 |
| --- | --- |
| 单一配置源 | 一切从 classpath 的 `config.yml` 启动，无需 XML 或 Java 配置类堆砌 |
| 显式优先级 | 测试属性 > main 参数 > JVM 系统属性 > 环境变量 > 文件值 |
| 按需装配 | 可选模块通过 `TenonModuleProvider` SPI 自动发现，加依赖即生效，不加依赖零影响 |
| 明确的职责分层 | Netty 事件循环只做协议与前置过滤，控制器调用在独立业务线程池 |
| 可预测的生命周期 | 只读 `AppContext` 暴露给业务代码，`ConfigurableAppContext` 只由启动层持有 |
| 无状态泄漏 | 请求级状态统一走 `ThreadValue`，Java 25 使用结构化作用域 |

## 运行环境

| 项目 | 要求 |
| --- | --- |
| 编译基线 | Java 17（`--release 17`），Maven 3.8+ |
| 推荐运行时 | Java 25 |
| 兼容运行时 | Java 17 / 21（虚拟线程需关闭） |
| 虚拟线程 | Java 21+，通过 `app.virtual-threads: true` 开启 |
| 核心依赖 | Guice 7.0.0、Netty 4.2.22.Final、Jackson 2.17.2、Jakarta RESTful Web Services 4.0 |

## 一次请求的生命周期

```text
Netty event loop
  └─ HttpServerCodec / HttpObjectAggregator / ChunkedWriteHandler
       └─ RequestFilter 链（order 升序，可短路；CORS / i18n / 静态资源在此）
            └─ 路由匹配 RouteTrie
                 └─ 投递到业务线程池（Semaphore 限流）
                      └─ ThreadValue.scope() 建立结构化作用域
                           ├─ 参数解析（路径/查询/表单/JSON/上传文件/Context）
                           ├─ ArgumentValidator 链（JSR-303）
                           ├─ Interceptor.beforeHandle（升序，可短路）
                           ├─ Controller 方法（Guice AOP 在此生效）
                           ├─ Interceptor.afterHandle（降序）
                           └─ Interceptor.finalProcess（finally，降序）
                 └─ ResponseWriter 写出（JSON / RawBody / StreamBody）
```

关键区别：`RequestFilter` 在**事件循环**上、路由匹配**之前**执行，能看到所有请求；`Interceptor` 在**业务线程**上、路由匹配**之后**执行，可以拿到 `Route`，Shiro 的 `Subject` 也在这里绑定。

## 下一步

- [快速开始](/zh/guide/getting-started)：搭出第一个可运行的应用
- [架构与模块](/zh/guide/architecture)：了解 23 个 Maven 模块的职责与依赖方向
- [配置体系](/zh/guide/configuration)：把 `config.yml` 写对
- [远程调用](/zh/guide/rpc)：`@Remote` 代理、超时、重试与 gRPC 服务
