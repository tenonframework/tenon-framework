# Tenon Framework

## 基本介绍

Tenon 是基于 **Guice 7**、**Undertow / Tomcat** 与 **Jakarta RESTful Web Services 4.0** 的轻量级 Java 应用框架。从单一 `config.yml` 扫描并装配组件，在可插拔嵌入式 HTTP 服务上提供 JAX-RS 风格路由，扩展能力通过 SPI 按需接入。

- Java 17 编译基线（`--release 17`），推荐 Java 25 运行
- 单一启动入口：`App.start(Main.class, args)`
- 配置优先级明确：测试属性 → 命令行参数 → JVM 系统属性 → 环境变量 → 配置文件原值
- 完整文档（英文默认，中文位于 `/zh/`）：[docs/zh/index.md](docs/zh/index.md)，`docs/` 下为 VitePress 文档站

## 功能特性

**Web 层** — 可插拔 Undertow / Tomcat 服务端 SPI，控制器直接在容器工作线程执行，JAX-RS 4.0 注解路由与参数绑定，`Request` / `Response` / `Context`，过滤器 / 拦截器链与 `PathMatcher` 路径规则，文件上传，`RawBody` / `StreamBody` 下载（RFC 5987 中文文件名），可配置的 Jackson 序列化，优雅停机。

**IOC / AOP** — Guice 7 + JSR-330，类路径扫描，`@Bean` 工厂方法，四种条件装配（`@ConditionalOnProperty`、`@ConditionalOnBean`、`@ConditionalOnMissingBean`、`@ConditionalOnExpression`），`@Value` / `@PostConstruct` / `@PreDestroy`，无需 javaagent 的方法拦截式 AOP，`@Transactional` 与 `@RequiresRole`。

**配置体系** — `config.yml` 与 `config-<app.env>.yml` 深度合并（profile 缺失直接启动报错），支持外部 `-Dconfig.path` / `--config.path`、`${xx}`、`${xx:default}` 与嵌套占位符；支持环境变量、命令行参数、JVM 系统属性及 `@TenonTest(properties = ...)` 覆盖。

**按需扩展**（通过 `TenonModuleProvider` SPI 自注册） — CORS、国际化消息包、带本地化消息的 Jakarta Bean Validation、静态资源映射、Apache Shiro 3 认证与 YAML 过滤链、OpenAPI 3.1 接口文档生成（`tenon-doc-swagger`，配置位于 `doc.swagger.*`，自动合并运行期动态路由）与内嵌 Swagger UI 在线调试（`tenon-doc-swagger-ui`，`doc.swagger-ui.*`）、MyBatis + HikariCP 多数据源（注解与 XML Mapper 并存），RPC（`tenon-rpc` + `tenon-rpc-grpc` + `tenon-rpc-registry-etcd`）：客户端代理、超时、重试、`ThreadValue` 元数据传播、内嵌 gRPC Netty 服务端与基于 etcd 的服务注册发现，以及运行时插件（`tenon-plugin`，配置位于 `plugin.*`）。

**运行时插件** — `tenon-plugin` 从独立的 `plugins/` 目录（或运行期指定路径）把 jar 加载进每个插件独立的 `PluginClassLoader`（默认 parent-first，可按包前缀开启 child-first），提供完整生命周期（`load` / `unload` / `reload`）、在途调用排空、受管线程与线程池、JDBC 驱动注销与 `PluginLeakReport` 泄漏报告。插件可把 JAX-RS 控制器注册为以插件 id 归属的动态路由，卸载时自动注销并刷新 `/v3/api-docs`。参见[运行时插件文档](docs/zh/guide/plugins.md)与 `examples/example-plugin`。

**数据对象** — `tenon-data` 提供不可变的 `PageRequest`、`Page<T>`、`QueryResult<T>`、`Sort` / `Order` 与无状态的 `Paging` 算法；`tenon-data-mybatis` 另提供 `PageQuery` 分页助手与基于白名单的 `OrderBy` 片段生成。

**运行时状态** — `ThreadValue<T>` 统一承载请求级状态：Java 25 反射使用 `ScopedValue`，Java 17–24 降级 `ThreadLocal`，并为每个请求建立结构化作用域。

**测试支持** — `@TenonTest` + JUnit 5 `TenonExtension`、Guice 注入、`@Stub` Mockito mock、真实嵌入式 HTTP 测试服务 `TenonHttpServer`，以及单测试级配置覆盖。

## 快速开始

### 运行环境

| 项目 | 要求 |
| --- | --- |
| JDK | 17+ 编译；推荐 Java 25 运行（17 / 21 亦支持） |
| HTTP 工作线程 | `server.undertow.worker-threads` / `server.tomcat.max-threads` |
| Maven | 3.8+ |
| 端口 | `config.yml` 中的 `app.port`（示例为 8080） |

### 最小应用

只需一个依赖，其余为传递依赖：

```xml
<dependency>
    <groupId>org.tenonframework</groupId>
    <artifactId>tenon-app</artifactId>
    <version>1.0.0</version>
</dependency>
```

`src/main/resources/config.yml`：

```yaml
app:
  name: hello
  port: 8080
```

`src/main/java/com/example/HelloApplication.java`：

```java
package com.example;

import org.tenonframework.app.App;

public class HelloApplication {
    public static void main(String[] args) {
        App.start(HelloApplication.class, args); // 扫描 com.example 并启动服务
    }
}
```

`src/main/java/com/example/controller/HelloController.java`：

```java
package com.example.controller;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import org.tenonframework.web.mark.Controller;

@Controller
@Path("/hello")
public class HelloController {
    @GET
    public String hello() {
        return "hello tenon";
    }
}
```

### 运行

```bash
# 在 IDE 中直接运行 HelloApplication.main
# 打可执行 jar：参照 examples/example-mvc/pom.xml 配置 tenon-maven-plugin
mvn clean package
java -jar target/hello-1.0.0.jar
curl http://localhost:8080/hello
```

响应为 JSON 字符串 `"hello tenon"` —— 除 `RawBody` / `StreamBody` 外，返回值统一按 JSON 序列化。

可运行示例位于 `examples/`：`example-mvc`（Controller / Service / 拦截器）、`example-data-mybatis`（多数据源）、`example-maven-plugin`（打包插件：layered 与 external 布局）、`example-plugin`（运行时插件：独立类加载器、动态路由与卸载泄漏报告）、`example-swagger`（OpenAPI 3.1 + Swagger UI）、`example-websocket`、`example-test-case`（集中回归测试）。配置项、注解与 API 明细见[参考手册](docs/zh/reference/config.md)。

## 前后端实战项目：tenon-admin

[tenon-admin](https://github.com/tenonframework/tenon-admin) 是基于 Tenon Framework 构建的独立前后端后台管理实战项目，可作为在真实应用中组合框架各模块的完整参考。

- **后端**（`backend/`）：Tenon Framework、Apache Shiro 3、MyBatis、HikariCP，默认 MySQL，也支持免配置的内存 H2（`-Dapp.env=h2`）
- **前端**（`frontend/`）：Vue 3、TypeScript、Vite、Pinia、vue-router、shadcn-vue、vue-i18n
- **核心能力**：基于数据库的 RBAC（用户 / 角色 / 资源）、由 `sys_resources` 动态生成 Shiro URL 过滤链、方法级 `PermissionGuard` 与前端按钮级权限控制、树形角色授权、中英双语（默认英文）

## 测试

所有回归测试集中在 `examples/example-test-case`，使用共享的 `src/test/resources/config.yml` 合并各示例应用的配置。

```bash
mvn test                                  # 全 Reactor
mvn -pl examples/example-test-case test   # 只跑示例测试模块
```

- `@TenonTest` + `TenonExtension` 启动真实 `AppContext`，依赖由 Guice 注入，`@Stub` 字段替换为 Mockito mock。
- `TenonHttpServer` 在随机端口启动嵌入式服务，用于 HTTP 级断言；`ServerFactory.create(ServerOptions)` / `startAsync()` / `boundPort()` / `stop()` 可直接管理生命周期。
- `@TenonTest(properties = {"app.port=19090"})` 在单个测试中覆盖 `config.yml`，结束后自动恢复。
- 覆盖 IOC / AOP、配置覆盖、CORS、国际化、参数校验、静态资源、上传下载、Shiro 过滤链、MyBatis 注解与 XML Mapper，以及 `ThreadValue` 两种后端；JDK 25（`scoped-value`）与 JDK 17（`thread-local`）下均通过。

## 构建

```bash
export JAVA_HOME=/path/to/jdk17   # 编译固定为 --release 17
mvn clean install
```

模块按依赖顺序构建。可运行示例在 `mvn package` 时由 `tenon-maven-plugin` 将主构件替换为自包含可执行 jar（原始瘦 jar 以 `*-original.jar` 附加）；依赖 jar 嵌套保留各自的 `META-INF/services`，同时生成 `target/tenon-layers/` 分层目录与 Dockerfile 供 Docker 分层构建。配置 `<layout>external</layout>` 则生成可执行 jar 与同级 `lib/` 目录，由 `TenonLauncher` 在启动时动态加载。

```bash
java -jar examples/example-mvc/target/example-mvc-1.0.0.jar
java -jar examples/example-data-mybatis/target/example-data-mybatis-1.0.0.jar
```

文档站（VitePress 1.6.4）：

```bash
cd docs
npm install
npm run docs:build      # 产物：docs/.vitepress/dist
npm run docs:dev        # 本地开发服务
```
