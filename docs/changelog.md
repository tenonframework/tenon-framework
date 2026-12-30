---
title: Changelog
description: Release notes for Tenon Framework, newest first.
---

# Changelog

All notable releases are listed here, newest first. Version numbers follow [Semantic Versioning](https://semver.org/).
When a new version ships, add a `## <version>` section at the top and link the related guides.

::: info Version line
Releases are grouped by version; capabilities added within the same version line are consolidated into that version's section. The `1.0.0` entry corresponds to the `v1.0.0` tag.
:::

## 1.1.0

**2026-12-30** · target tag `v1.1.0` · first feature release after `1.0.0`.

Six new framework modules (`tenon-dependencies`, `tenon-plugin`, `tenon-loader`, `tenon-maven-plugin`, `tenon-doc-swagger`, `tenon-doc-swagger-ui`) and three new examples (`example-plugin`, `example-swagger`, `example-maven-plugin`).

### Platform BOM (`tenon-dependencies`)

- New `tenon-dependencies` platform BOM: managed versions for all 28 `org.tenonframework` modules plus the 38-entry verified third-party baseline (Guice, Jackson, Undertow/Tomcat, gRPC, MyBatis, Shiro, Swagger, JUnit and more).
- Upstream BOMs (`netty-bom`, `grpc-bom`, `jackson-bom`) are intentionally not imported here, so an importing application gets a bounded 66-entry contract; they remain in `tenon-parent` for internal reactor builds.
- `tenon-parent` inherits `tenon-dependencies`, making the BOM the single source of truth for version properties and managed entries; the BOM itself does not inherit `tenon-parent` or its build plugins, keeping consumer projects clean. `tools/check-dependencies-bom.py` guards this structure in CI.
- `tools/generate-template-project.sh` and the quick start now import `tenon-dependencies`; importing `tenon-parent` as before still works.

### Runtime plugin framework (`tenon-plugin`)

- `org.tenonframework.plugin.Plugin` SPI discovered via `ServiceLoader`, with manifest attributes `Tenon-Plugin-Id`, `Tenon-Plugin-Version` and `Tenon-Plugin-Requires`; API version `1.0`.
- One `PluginClassLoader` per plugin, parent-first by default with optional `childFirstPackages` child-first prefixes; parent is the host TCCL created by `TenonLauncher`.
- Full lifecycle (`LOADED → RUNNING → STOPPING → STOPPED → UNLOADED`, `FAILED` on error): in-flight call draining, `beginStop(timeout)`, TCCL switching via `withPlugin`, cleanup hooks, managed thread factories / executors, shutdown hooks and JDBC `TrackedDriver` deregistration, reported by `PluginLeakReport`.
- New top-level `plugin` config section: `enabled`, `dir`, `auto-start`, `unload-timeout`, `child-first-packages`, overridable with `-Dplugin.dir` / `PLUGIN_DIR`. The runtime is **off by default** and requires `plugin.enabled: true` before any jar in `plugins/` is loaded. The legacy nested `tenon.plugin` section is not read.
- `App` wires `PluginManager` and `DynamicRouteRegistry` into Guice, exposes host services and a controller registrar, and closes the manager on shutdown. Plugin jars stay in a separate `plugins/` directory so they never join the host classpath.

### Dynamic routes and Swagger refresh

- `DynamicRouteRegistry` and `DynamicRoutes` maintain owner-partitioned routes with volatile snapshot rebuilds of the route trie; `Server.registerRoutes` / `unregisterRoutes` drive them.
- Static routes take priority and route conflicts throw `IllegalStateException`; HEAD falls back to GET.
- `RequestDispatcher` switches and restores the TCCL around dynamic invocations; `SwaggerDocsFilter` invalidates its cache by `DynamicRouteRegistry.revision()` and merges dynamic routes.

### OpenAPI 3.1 and embedded Swagger UI

- New `tenon-doc-swagger` / `tenon-doc-swagger-ui` modules auto-wired through `TenonModuleProvider`. Both endpoints are **off by default** and require `doc.swagger.enabled: true` / `doc.swagger-ui.enabled: true`.
- `doc.swagger.*` controls the document endpoint (`/v3/api-docs`), json / yaml output, OpenAPI metadata, servers, include / exclude paths, tags and security schemes; `doc.swagger-ui.*` controls the embedded UI path, title, cache and `try-it-out`.
- OpenAPI 3.1 documents are generated from JAX-RS routes plus Swagger annotations, with POJOs registered into `components.schemas`.

### Layered executable jars (`tenon-loader`, `tenon-maven-plugin`)

- `TenonLauncher` and `TenonClassLoader` boot either a layered jar (`BOOT-INF/lib`) or an external `lib/` layout; `repackage` / `layers` goals produce a directory artifact plus Dockerfile, with no `*-all.jar` and jar names based on `${project.build.finalName}`.
- Plugin support is layout-independent; both layouts end up with the same host classloader as TCCL.

### Examples, tooling and docs

- New `example-swagger` (OpenAPI 3.1 + Swagger UI), `example-maven-plugin` (packaging layouts) and `example-plugin` (runtime plugins, migrated out of `example-maven-plugin`).
- `tools/generate-template-project.sh`: interactive generator for a minimal Tenon Maven project.
- Bilingual guides for [runtime plugins](/guide/plugins), [build and packaging](/guide/build), [Swagger](/guide/extensions/swagger) and [Swagger UI](/guide/extensions/swagger-ui); [configuration keys](/reference/config) gains a `plugin` section; getting-started now imports the platform BOM and declares an explicit container provider; this changelog page and its nav entry are new.
- `tenon-admin` full-stack example documented in the READMEs and example guide.

### Tests and CI

- `PluginManagerTest`, `DynamicRoutesHttpTest`, `SwaggerDocsFilterTest`, `SwaggerUiFilterTest` and `PluginConfigLoaderTest` cover loading, unloading, GC, reload, JDBC cleanup, child-first loading and dynamic route / docs refresh.
- The `db3` test datasource now uses H2, so CI no longer needs a MySQL service.

### Upgrade notes

No breaking changes from `1.0.0`: all new modules are opt-in dependencies and the `plugin` config section is additive (the plugin runtime, the OpenAPI document endpoint and the embedded Swagger UI are all disabled by default and must be enabled explicitly). `tenon-plugin` and the `Plugin` SPI ship for the first time in this release, so there is no installed-plugin compatibility burden. To produce layered jars, declare `tenon-maven-plugin` explicitly; see [Build and run](/guide/build). For new projects, import `tenon-dependencies` as the platform BOM (see [Quick start](/guide/getting-started)); if your application already has a platform BOM, declare it first in `dependencyManagement`.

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
