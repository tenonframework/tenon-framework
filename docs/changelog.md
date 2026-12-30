---
title: Changelog
description: Release notes for Tenon Framework, newest first.
---

# Changelog

All notable releases are listed here, newest first. Version numbers follow [Semantic Versioning](https://semver.org/).
When a new version ships, add a `## <version>` section at the top and link the related guides.

::: info Version line
`1.0.0` is the current version line. Capabilities added on the same version line are consolidated into the section below.
:::

## 1.0.0

**Released 2026-12-28** · tag `v1.0.0` · first stable release, published to Maven Central as `org.tenonframework:*`.

### Core

- Guice 7 based IOC: classpath scanning, `@Bean` factory methods, four conditional wiring strategies, lifecycle callbacks.
- Pure method-interceptor AOP (no javaagent): transactions, logging, roles and custom annotation aspects.
- `AppContext` with environment, events, message sources and JNDI templates.
- `config.yml` deep-merged with `config-<app.env>.yml`, external `-Dconfig.path` / `--config.path`, `${placeholders}`, defaults, nested placeholders, plus overrides from environment variables, JVM properties, CLI args and test properties.
- `ThreadValue` scoped values: `ScopedValue` on Java 25, automatic `ThreadLocal` fallback on Java 17–24, so request state never leaks across pooled container threads.
- Logback backend driven by YAML levels and rolling appenders.

### Web layer

- JAX-RS 4.0 style MVC: annotated routing, argument binding, `Request` / `Response` / `Context`, filter and interceptor chains, `PathMatcher`.
- File upload / download, JSON serialization and graceful shutdown.
- Pluggable `Server` SPI with Undertow and Tomcat providers, including WebSocket variants; container worker threads run the shared MVC dispatcher directly.

### Opt-in extensions (SPI auto-wiring)

- CORS, i18n, Validator, static resources, Shiro security.
- MyBatis multi-datasource with HikariCP and transaction management.
- OpenAPI 3.1 document generation plus embedded Swagger UI.
- gRPC transport, `@RpcService` embedded server and etcd v3 service registry; `RpcContext` metadata propagation.

### Runtime plugins

- Independent `tenon-plugin` module with one `PluginClassLoader` per plugin, parent-first by default and optional child-first package prefixes.
- Full lifecycle with in-flight call draining, timeout control, cleanup hooks, JDBC driver deregistration and `PluginLeakReport`.
- Plugin-owned dynamic routes with static-route priority, conflict detection, TCCL switching on dispatch, and Swagger document refresh.

### Build and packaging

- `tenon-loader` plus `tenon-maven-plugin` produce layered executable jars (`BOOT-INF/lib`) or an external `lib/` layout, with a directory artifact and Dockerfile.
- Plugins live in a separate `plugins/` directory so they never join the host classpath.

### Tests, docs and examples

- `tenon-test` with JUnit 5 / TestNG integration, `@Stub` and an HTTP test server.
- Bilingual (English / 简体中文) VitePress documentation site and runnable example projects.

### Requirements and dependency baseline

| Item | Version |
| --- | --- |
| Compile baseline | Java 17 (Java 25 recommended runtime) |
| Guice | 7.0.0 |
| Undertow | 2.4.4.Final (servlet / JSR-356 on 2.3.27.Final) |
| Tomcat | 11.0.30 |
| Jakarta RESTful Web Services | 4.0.0 |
| Jackson | 2.23.1 |
| MyBatis / HikariCP | 3.5.20 / 6.3.3 |
| Shiro | 3.0.2 |
| gRPC | 1.86.0 |
| Swagger Core / Swagger UI | 2.2.56 / 5.36.0 |
| JUnit | 5.10.2 |

### Upgrade notes

First stable release, so there is no migration from a previous version. Import `tenon-parent` as a BOM and declare an explicit server provider, see [Quick start](/guide/getting-started) and [Configuration keys](/reference/config).
