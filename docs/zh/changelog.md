---
title: 发版日志
description: Tenon Framework 版本发布记录，按时间倒序排列。
---

# 发版日志

这里按时间倒序记录每个正式版本。版本号遵循[语义化版本](https://semver.org/lang/zh-CN/)。
发布新版本时，在最前面新增一个 `## <版本号>` 小节，并补上相关文档链接。

::: info 版本线说明
按版本分组记录，同一版本线上新增的能力统一归入对应小节。`1.0.0` 一节以 `v1.0.0` 标签为准。
:::

## 1.1.0

**2026-12-30** · 目标标签 `v1.1.0` · `1.0.0` 之后首个功能版本。

新增 6 个框架模块（`tenon-dependencies`、`tenon-plugin`、`tenon-loader`、`tenon-maven-plugin`、`tenon-doc-swagger`、`tenon-doc-swagger-ui`）与 3 个示例工程（`example-plugin`、`example-swagger`、`example-maven-plugin`）。

### 平台 BOM（`tenon-dependencies`）

- 新增 `tenon-dependencies` 平台 BOM：统一管理 28 个 `org.tenonframework` 模块与 38 条经过验证的第三方依赖基线（Guice、Jackson、Undertow/Tomcat、gRPC、MyBatis、Shiro、Swagger、JUnit 等）。
- 刻意不 import 上游 BOM（`netty-bom`、`grpc-bom`、`jackson-bom`），让导入方只拿到 66 条有边界的契约；上游 BOM 仍留在 `tenon-parent` 供 reactor 内部构建使用。
- `tenon-parent` 改为继承 `tenon-dependencies`，版本属性与受管依赖条目收敛为单一来源；BOM 自身不继承 `tenon-parent`，避免把 parent 展开后的依赖管理与构建插件带给使用方。`tools/check-dependencies-bom.py` 在 CI 中守护这一结构。
- `tools/generate-template-project.sh` 与快速开始改为导入 `tenon-dependencies`；原先导入 `tenon-parent` 的方式仍然可用。

### 运行时插件框架（`tenon-plugin`）

- `org.tenonframework.plugin.Plugin` SPI 通过 `ServiceLoader` 发现，manifest 属性为 `Tenon-Plugin-Id`、`Tenon-Plugin-Version`、`Tenon-Plugin-Requires`，API 版本 `1.0`。
- 每个插件独立一个 `PluginClassLoader`，默认 parent-first，可通过 `childFirstPackages` 按包前缀配置 child-first；父加载器取 `TenonLauncher` 创建的宿主 TCCL。
- 完整生命周期（`LOADED → RUNNING → STOPPING → STOPPED → UNLOADED`，失败进入 `FAILED`）：在途调用排空、`beginStop(timeout)`、`withPlugin` 切换 TCCL、清理钩子、托管线程工厂 / 线程池、ShutdownHook 与 JDBC `TrackedDriver` 注销，并由 `PluginLeakReport` 输出泄漏报告。
- 新增顶层 `plugin` 配置段：`enabled`、`dir`、`auto-start`、`unload-timeout`、`child-first-packages`，支持 `-Dplugin.dir` / `PLUGIN_DIR` 覆盖；插件运行时**默认关闭**，需显式配置 `plugin.enabled: true` 才会加载 `plugins/` 下的 jar；旧的 `tenon.plugin` 嵌套段不再读取。
- `App` 将 `PluginManager` 与 `DynamicRouteRegistry` 绑定到 Guice，注入宿主服务与 Controller 注册器，停机时关闭 manager。插件 jar 始终放在独立 `plugins/` 目录，不进入宿主 classpath。

### 动态路由与 Swagger 联动

- `DynamicRouteRegistry` 与 `DynamicRoutes` 按 owner 分区维护路由，用 volatile 快照重建路由字典树；由 `Server.registerRoutes` / `unregisterRoutes` 驱动。
- 静态路由优先，路由冲突抛 `IllegalStateException`；HEAD 回退 GET。
- `RequestDispatcher` 在动态调用前后切换并恢复 TCCL；`SwaggerDocsFilter` 依据 `DynamicRouteRegistry.revision()` 失效缓存并合并动态路由。

### OpenAPI 3.1 与内嵌 Swagger UI

- 新增 `tenon-doc-swagger` / `tenon-doc-swagger-ui` 模块，通过 `TenonModuleProvider` 自动装配；两个端点**默认关闭**，需显式配置 `doc.swagger.enabled: true` / `doc.swagger-ui.enabled: true`。
- `doc.swagger.*` 控制文档端点（`/v3/api-docs`）、json / yaml 输出、OpenAPI 元信息、servers、include / exclude 路径、tags 与 security schemes；`doc.swagger-ui.*` 控制内嵌 UI 路径、标题、缓存与 `try-it-out`。
- 从 JAX-RS 路由与 Swagger 注解生成 OpenAPI 3.1 文档，复杂 POJO 注册到 `components.schemas`。

### 分层可执行 jar（`tenon-loader`、`tenon-maven-plugin`）

- `TenonLauncher` 与 `TenonClassLoader` 支持 layered jar（`BOOT-INF/lib`）和 external `lib/` 两种布局；`repackage` / `layers` goal 产出目录产物与 Dockerfile，不生成 `*-all.jar`，jar 名基于 `${project.build.finalName}`。
- 插件能力与打包布局正交，两种布局最终都以同一个宿主类加载器作为 TCCL。

### 示例、工具与文档

- 新增 `example-swagger`（OpenAPI 3.1 + Swagger UI）、`example-maven-plugin`（打包布局）与 `example-plugin`（运行时插件，从 `example-maven-plugin` 独立迁出）。
- `tools/generate-template-project.sh`：交互式生成最小 Tenon Maven 工程骨架。
- 双语新增[运行时插件](/zh/guide/plugins)、[构建与运行](/zh/guide/build)、[Swagger](/zh/guide/extensions/swagger)、[内嵌 Swagger UI](/zh/guide/extensions/swagger-ui)指南；[配置项速查](/zh/reference/config)新增 `plugin` 段；快速开始改为导入平台 BOM 并显式声明容器 provider；文档站新增发版日志页与导航入口。
- `tenon-admin` 全栈示例补充到两份 README 与示例导览。

### 测试与 CI

- `PluginManagerTest`、`DynamicRoutesHttpTest`、`SwaggerDocsFilterTest`、`SwaggerUiFilterTest`、`PluginConfigLoaderTest` 覆盖加载、卸载、GC、reload、JDBC 清理、child-first 加载与动态路由 / 文档刷新。
- 测试数据源 `db3` 改用 H2，CI 不再依赖 MySQL 服务。

### 升级说明

相对 `1.0.0` 无破坏性变更：新增模块均为可选依赖，`plugin` 配置段是增量配置（插件运行时、OpenAPI 文档端点与内嵌 Swagger UI 均默认关闭，需显式开启）。`tenon-plugin` 与 `Plugin` SPI 在本版本首次发布，不存在存量插件的兼容负担。需要产出分层 jar 时显式声明 `tenon-maven-plugin`，参见[构建与运行](/zh/guide/build)。新项目建议导入平台 BOM `tenon-dependencies`（参见[快速开始](/zh/guide/getting-started)）；若业务工程已有平台 BOM，请在 `dependencyManagement` 中把它放在前面。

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
