# Tenon Framework

## Overview

Tenon is a lightweight Java application framework built on **Guice 7**, **Undertow / Tomcat** and **Jakarta RESTful Web Services 4.0**. It scans and wires components from a single `config.yml`, serves JAX-RS style routes on a pluggable embedded HTTP server, and keeps integrations behind an SPI so every extension is opt-in.

- Java 17 compile baseline (`--release 17`), Java 25 recommended runtime
- One bootstrap entry point: `App.start(Main.class, args)`
- Explicit configuration precedence: test properties → CLI args → JVM properties → environment variables → file values
- Full documentation (English default, 简体中文 under `/zh/`): [docs/index.md](docs/index.md), a VitePress site under `docs/`

## Features

**Web layer** — pluggable Undertow / Tomcat server SPI running controllers directly on container worker threads, JAX-RS 4.0 annotated routing and argument binding, `Request` / `Response` / `Context`, filter and interceptor chains with `PathMatcher` path rules, multipart upload, `RawBody` / `StreamBody` downloads with RFC 5987 file names, configurable Jackson serialization, graceful shutdown.

**IOC / AOP** — Guice 7 + JSR-330, classpath scanning, `@Bean` factory methods, four conditional wiring strategies (`@ConditionalOnProperty`, `@ConditionalOnBean`, `@ConditionalOnMissingBean`, `@ConditionalOnExpression`), `@Value` / `@PostConstruct` / `@PreDestroy`, method-interceptor AOP without a javaagent, `@Transactional` and `@RequiresRole`.

**Configuration** — `config.yml` deep-merged with `config-<app.env>.yml` (missing profile fails startup), external `-Dconfig.path` / `--config.path`, `${xx}`, `${xx:default}` and nested placeholders; overrides from environment variables, CLI arguments, JVM properties and `@TenonTest(properties = ...)`.

**Opt-in extensions** (registered through the `TenonModuleProvider` SPI) — CORS, i18n message bundles, Jakarta Bean Validation with localized messages, static resource mapping, Apache Shiro 3 authentication / YAML filter chains, OpenAPI 3.1 documentation generation (`tenon-doc-swagger`, configured under `doc.swagger.*`, including routes contributed at runtime) and embedded Swagger UI for interactive debugging (`tenon-doc-swagger-ui`, `doc.swagger-ui.*`), MyBatis with HikariCP multi-datasource and annotation + XML mappers, RPC (`tenon-rpc` + `tenon-rpc-grpc` + `tenon-rpc-registry-etcd`) with proxies, deadlines, retries, `ThreadValue` metadata propagation, an embedded gRPC Netty server and etcd-based service discovery, and runtime plugins (`tenon-plugin`, `plugin.*`).

**Runtime plugins** — `tenon-plugin` loads jars from a dedicated `plugins/` directory (or at runtime) into per-plugin `PluginClassLoader`s (parent-first by default, optional child-first package prefixes), with a full lifecycle (`load` / `unload` / `reload`), in-flight call draining, managed threads/executors, JDBC driver deregistration and a `PluginLeakReport`. Plugins can expose JAX-RS controllers as dynamic routes owned by the plugin id; unloading removes the routes and refreshes `/v3/api-docs`. See the [runtime plugins guide](docs/guide/plugins.md) and `examples/example-plugin`.

**Data objects** — `tenon-data` provides immutable `PageRequest`, `Page<T>`, `QueryResult<T>`, `Sort`/`Order` and the stateless `Paging` algorithms; `tenon-data-mybatis` adds a `PageQuery` helper and whitelist-based `OrderBy` fragment generation.

**Runtime state** — `ThreadValue<T>` holds all request-scoped framework state: a reflective `ScopedValue` on Java 25, falling back to `ThreadLocal` on Java 17–24, with structured scopes around each request.

**Testing** — `@TenonTest` with the JUnit 5 `TenonExtension`, Guice injection, `@Stub` Mockito mocks, `TenonHttpServer` for real embedded HTTP tests, and per-test property overrides.

## Quick start

### Runtime environment

| Item | Requirement |
| --- | --- |
| JDK | 17+ to compile; Java 25 recommended at runtime (17 / 21 also supported) |
| HTTP worker threads | `server.undertow.worker-threads` / `server.tomcat.max-threads` |
| Maven | 3.8+ |
| Port | `app.port` in `config.yml` (example: 8080) |

### Minimal application

Add one dependency (the rest is transitive):

```xml
<dependency>
    <groupId>org.tenonframework</groupId>
    <artifactId>tenon-app</artifactId>
    <version>1.0.0</version>
</dependency>
```

`src/main/resources/config.yml`:

```yaml
app:
  name: hello
  port: 8080
```

`src/main/java/com/example/HelloApplication.java`:

```java
package com.example;

import org.tenonframework.app.App;

public class HelloApplication {
    public static void main(String[] args) {
        App.start(HelloApplication.class, args); // scans com.example and starts the server
    }
}
```

`src/main/java/com/example/controller/HelloController.java`:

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

### Run

```bash
# From an IDE, run HelloApplication.main directly.
# For an executable jar, copy the tenon-maven-plugin block from examples/example-mvc/pom.xml:
mvn clean package
java -jar target/hello-1.0.0.jar
curl http://localhost:8080/hello
```

The response is the JSON string `"hello tenon"` — every return value other than `RawBody` / `StreamBody` is serialized as JSON.

Runnable examples live in `examples/`: `example-mvc` (controller / service / interceptors), `example-data-mybatis` (multi-datasource), `example-maven-plugin` (packaging plugin: layered and external layouts), `example-plugin` (runtime plugins: isolated class loaders, dynamic routes and unload leak reports), `example-swagger` (OpenAPI 3.1 + Swagger UI), `example-websocket`, `example-test-case` (regression tests). Configuration keys, annotations and API details are in the [reference docs](docs/reference/config.md).

## Full-stack example: tenon-admin

[tenon-admin](https://github.com/tenonframework/tenon-admin) is a separate full-stack administration console built on Tenon Framework — a practical end-to-end reference for composing the framework's modules in a real application.

- **Backend** (`backend/`): Tenon Framework, Apache Shiro 3, MyBatis, HikariCP, MySQL (default) or zero-setup in-memory H2 (`-Dapp.env=h2`)
- **Frontend** (`frontend/`): Vue 3, TypeScript, Vite, Pinia, vue-router, shadcn-vue, vue-i18n
- **Features**: database-driven RBAC (users / roles / resources), dynamic Shiro URL filter chains generated from `sys_resources`, method-level `PermissionGuard` checks plus frontend button-level permission control, tree-based role authorization, bilingual i18n (English by default)


## Testing

All regression tests are centralized in `examples/example-test-case`, using a shared `src/test/resources/config.yml` merged from the example applications.

```bash
mvn test                                  # full reactor
mvn -pl examples/example-test-case test   # example test module only
```

- `@TenonTest` + `TenonExtension` boots a real `AppContext`; dependencies are injected by Guice and `@Stub` fields become Mockito mocks.
- `TenonHttpServer` starts an embedded server on a random port for HTTP-level assertions; `ServerFactory.create(ServerOptions)` / `startAsync()` / `boundPort()` / `stop()` manage the lifecycle directly.
- `@TenonTest(properties = {"app.port=19090"})` overrides `config.yml` for one test and restores it afterwards.
- Coverage includes IOC / AOP, configuration overrides, CORS, i18n, validation, static resources, uploads and downloads, Shiro chains, MyBatis annotation + XML mappers and both `ThreadValue` backends. The suite passes on JDK 25 (`scoped-value`) and JDK 17 (`thread-local`).

## Build

```bash
export JAVA_HOME=/path/to/jdk17   # compilation is fixed at --release 17
mvn clean install
```

Modules are built in dependency order. For runnable examples, `mvn package` uses `tenon-maven-plugin` to replace the primary artifact with a self-contained executable jar (the original thin jar is attached as `*-original.jar`); nested dependency jars keep their own `META-INF/services` descriptors, and `target/tenon-layers/` plus a Dockerfile are generated for layered Docker builds. Setting `<layout>external</layout>` instead writes the executable jar plus a sibling `lib/` directory that `TenonLauncher` loads dynamically at startup.

```bash
java -jar examples/example-mvc/target/example-mvc-1.0.0.jar
java -jar examples/example-data-mybatis/target/example-data-mybatis-1.0.0.jar
```

Documentation site (VitePress 1.6.4):

```bash
cd docs
npm install
npm run docs:build      # output: docs/.vitepress/dist
npm run docs:dev        # local dev server
```
