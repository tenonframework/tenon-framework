---
title: 发版日志
description: Tenon Framework 版本发布记录，按时间倒序排列。
---

# 发版日志

这里按时间倒序记录每个正式版本。版本号遵循[语义化版本](https://semver.org/lang/zh-CN/)。
发布新版本时，在最前面新增一个 `## <版本号>` 小节，并补上相关文档链接。

::: info 版本线说明
`1.0.0` 为当前版本线，同一版本线上新增的能力统一归入下面这一节。
:::

## 1.0.0

**发布于 2026-12-28** · 标签 `v1.0.0` · 首个正式版本，以 `org.tenonframework:*` 发布至 Maven Central。

### 核心能力

- 基于 Guice 7 的 IOC：类路径扫描、`@Bean` 工厂方法、四种条件装配、生命周期回调。
- 纯方法拦截式 AOP（无需 javaagent）：事务、日志、角色与自定义注解切面。
- `AppContext`：环境、事件、消息源与 JNDI 模板。
- `config.yml` 与 `config-<app.env>.yml` 深度合并，支持外部 `-Dconfig.path` / `--config.path`、`${占位符}`、默认值、嵌套占位符，以及环境变量 / JVM 参数 / CLI / 测试属性覆盖。
- `ThreadValue` 作用域值：Java 25 使用 `ScopedValue`，Java 17–24 自动降级 `ThreadLocal`，请求级状态不会在容器线程池间泄漏。
- Logback 后端，YAML 驱动级别与滚动 appender。

### Web 层

- JAX-RS 4.0 风格 MVC：注解路由、参数绑定、`Request` / `Response` / `Context`、过滤器与拦截器链、`PathMatcher`。
- 文件上传 / 下载、JSON 序列化、优雅停机。
- 可插拔 `Server` SPI，提供 Undertow 与 Tomcat provider（含 WebSocket 变体）；容器工作线程直接执行共享 MVC 分发器。

### 按需扩展（SPI 自动装配）

- CORS、i18n、参数校验、静态资源、Shiro 安全。
- MyBatis 多数据源，HikariCP 连接池与事务管理。
- OpenAPI 3.1 文档生成与内嵌 Swagger UI。
- gRPC 传输、`@RpcService` 内嵌服务端、etcd v3 服务注册中心，以及 `RpcContext` 元数据传播。

### 运行时插件

- 独立 `tenon-plugin` 模块，每个插件一个 `PluginClassLoader`，默认 parent-first，可按包前缀配置 child-first。
- 完整生命周期：在途调用排空、超时控制、清理钩子、JDBC 驱动注销与 `PluginLeakReport` 泄漏报告。
- 插件动态路由：静态路由优先、冲突检测、分发时切换 TCCL，并联动刷新 Swagger 文档。

### 构建与打包

- `tenon-loader` 与 `tenon-maven-plugin` 产出 layered 可执行 jar（`BOOT-INF/lib`）或 external `lib/` 布局，附带目录产物与 Dockerfile。
- 插件始终放在独立的 `plugins/` 目录，不进入宿主 classpath。

### 测试、文档与示例

- `tenon-test`：JUnit 5 / TestNG 集成、`@Stub`、HTTP 测试服务器。
- 中英双语 VitePress 文档站与可运行的示例工程。

### 运行要求与依赖基线

| 项目 | 版本 |
| --- | --- |
| 编译基线 | Java 17（推荐运行于 Java 25） |
| Guice | 7.0.0 |
| Undertow | 2.4.4.Final（servlet / JSR-356 为 2.3.27.Final） |
| Tomcat | 11.0.30 |
| Jakarta RESTful Web Services | 4.0.0 |
| Jackson | 2.23.1 |
| MyBatis / HikariCP | 3.5.20 / 6.3.3 |
| Shiro | 3.0.2 |
| gRPC | 1.86.0 |
| Swagger Core / Swagger UI | 2.2.56 / 5.36.0 |
| JUnit | 5.10.2 |

### 升级说明

首个正式版本，无需从历史版本迁移。引入方式：导入 `tenon-parent` BOM，并显式声明一个服务端 provider，参见[快速开始](/zh/guide/getting-started)与[配置项速查](/zh/reference/config)。
