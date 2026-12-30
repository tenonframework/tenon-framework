# Runtime plugins (tenon-plugin)

`tenon-plugin` adds runtime pluggability: every plugin jar gets its own `PluginClassLoader` and can be loaded, started, unloaded, replaced and reloaded independently. Unloading drains in-flight calls, runs cleanups and returns a leak report for leftover threads and failed cleanups.

It is independent of packaging: `tenon-loader` keeps only bootstrap and archive layout duties (`layered` / `external`), while `tenon-plugin` is a regular dependency living in `BOOT-INF/lib` or the external `lib/` directory, whose host `TenonClassLoader` is the parent of every plugin class loader.

## Quick start

### 1. Configure the plugin directory

`tenon-app` reads the top-level `plugin` section during `App.start`:

```yaml
plugin:
  enabled: true            # opt-in: disabled by default; when false no PluginManager is created
  dir: plugins             # relative to the working directory, or absolute
  auto-start: true         # load every *.jar in dir at startup
  unload-timeout: 10000    # milliseconds to wait for in-flight calls while unloading
  child-first-packages: [] # exceptions: package prefixes loaded child-first
```

Scalar leaves take part in the usual external override mechanism, so `-Dplugin.dir=/opt/app/plugins` or the environment variable `PLUGIN_DIR` overrides the directory. A missing directory is not an error at startup; it simply yields no plugins.

The runtime is **disabled by default** (`enabled: false`): without an explicit `plugin.enabled: true`, no `PluginManager` is created and no jar in `plugins/` is ever instantiated or executed. Set `enabled: true` to opt in, then use `auto-start` to decide whether jars are loaded at startup or on demand.

When enabled, `App` binds `PluginManager` and `DynamicRouteRegistry` into Guice, so controllers and other beans can `@Inject PluginManager` directly.

### 2. Write a plugin

A plugin only compiles against the `tenon-plugin` API supplied by the host. Implement `Plugin`:

```java
package com.example.plugin;

import org.tenonframework.plugin.PluginContext;
import org.tenonframework.plugin.Plugin;

public final class GreeterPlugin implements Plugin {

    @Override
    public String id() {
        return "greeter";
    }

    @Override
    public String version() {
        return "1.0.0";
    }

    @Override
    public String description() {
        return "Sample plugin";
    }

    @Override
    public void start(PluginContext context) {
        context.registerController(new GreeterController());
        context.newExecutor("worker", 1).submit(() -> { /* background work */ });
        context.onCleanup(() -> { /* release plugin-owned resources */ });
    }

    @Override
    public void stop() {
    }
}
```

The plugin jar must contain:

- `META-INF/services/org.tenonframework.plugin.Plugin` naming the implementation class (exactly one provider per jar);
- manifest attributes:

```text
Tenon-Plugin-Id: greeter
Tenon-Plugin-Version: 1.0.0
Tenon-Plugin-Requires: 1.0
```

When present, `Tenon-Plugin-Id` must match `id()`; `Tenon-Plugin-Version` overrides `version()`; `Tenon-Plugin-Requires` is checked against the plugin API major version (currently `1.0`) and incompatible jars are rejected before loading.

### 3. Load, invoke, unload and reload at runtime

Common `PluginManager` operations:

```java
PluginManager plugins; // injected

PluginInfo info = plugins.load(Path.of("/opt/app/plugins/greeter.jar")); // load and start
plugins.loadAll();                        // load every *.jar in the directory, bad jars are logged and skipped
plugins.list();                           // snapshots of loaded plugins
plugins.isRunning("greeter");
plugins.inFlightCalls("greeter");

String message = plugins.withPlugin("greeter",
        plugin -> ((GreeterApi) plugin).greet("Tenon")); // counted in flight, TCCL switched

PluginLeakReport report = plugins.unload("greeter");   // drain, cleanup, unregister routes and drivers
plugins.reload("greeter");                             // unload then load again from the same path
plugins.close();                                       // unload all (called automatically on App shutdown)
```

A failed `load` rolls back completely: registered controllers are unregistered, `stop()` and cleanup callbacks run, JVM shutdown hooks are removed, JDBC drivers deregistered, managed threads interrupted and the class loader closed.

## Class loading strategy

Loading is **parent-first** by default: a plugin class delegates to the host class loader (`TenonClassLoader`) first and is read from the plugin jar only when the host does not have it. Therefore:

- host API interfaces (such as `GreeterApi` above) are the same `Class` in host and plugin, so casts and callbacks work naturally;
- plugin jars should contain only their own implementation and resources, never duplicates of framework or host classes;
- plugin-only classes do not leak to the host (the host loader cannot `Class.forName` them).

When a dependency genuinely needs a different version from the host, enable child-first for individual package prefixes:

```yaml
plugin:
  child-first-packages:
    - com.acme.thirdparty
```

Classes matching a prefix are looked up in the plugin jar before the parent. **This breaks class identity with the host for those packages**, so use it sparingly.

Class loader isolation is not a security sandbox: plugin code runs with full host process privileges.

## Lifecycle and unloading

States:

```text
LOADED → RUNNING → STOPPING → STOPPED → UNLOADED
             ↘ FAILED (load or start failed; already rolled back)
```

`unload(id)` performs:

1. Transition to `STOPPING`: new `withPlugin` calls are rejected and in-flight calls are awaited (timing out above `unload-timeout` restores `RUNNING`);
2. Unregister the plugin's dynamic routes through `PluginControllerRegistrar`;
3. Run `stop()` with the plugin class loader as TCCL;
4. Run cleanup callbacks in reverse order (`registerCleanup` / `onCleanup`; managed executors register `shutdownNow`);
5. Remove JVM shutdown hooks added by the plugin;
6. Deregister JDBC drivers registered through `context.registerDriver(...)` (via a host-visible wrapper);
7. Interrupt managed threads, wait briefly for them to exit, then collect threads that are still alive while referencing the plugin class loader;
8. Close the `PluginClassLoader` and drop all manager references so the loader can be garbage collected.

The returned `PluginLeakReport` exposes `getThreads()`, `getFailedCleanups()`, `getDeregisteredDrivers()` and `isClean()`. If a thread still references the plugin class loader or any cleanup failed, `isClean()` is `false` and the plugin is leaking resources.

## PluginContext capabilities

| Method | Purpose |
| --- | --- |
| `getBean(Class<T>)` | Resolve a bean from the host application context (`App` installs the resolver) |
| `registerController(Object)` | Register a JAX-RS controller instance, mapped by the host to dynamic routes |
| `registerCleanup(AutoCloseable)` / `onCleanup(Runnable)` | Run in reverse order on unload (failures appear in the leak report) |
| `newThreadFactory(name[, daemon])` | Tracked thread factory with plugin-prefixed names and plugin TCCL |
| `newExecutor(name[, threads])` | Managed executor, automatically shut down on unload |
| `addShutdownHook(name, Runnable)` | Register a JVM shutdown hook that is removed on unload |
| `registerDriver(Driver)` | Register a JDBC driver, deregistered from `DriverManager` on unload |
| `call(Callable<T>)` | Execute a callback with the plugin TCCL |

## Dynamic routes and controller extensions

Controllers registered by plugins flow through the host routing layer:

- `Server.registerRoutes(owner, controllers...)` scans controller instances into routes owned by `owner` (the plugin id). Registering the same owner again replaces its routes wholesale, so old routes disappear;
- Route conflicts with static routes or with other owners (same method and path) raise `IllegalStateException("Route already registered: ...")`, which fails plugin startup and triggers rollback;
- `Server.unregisterRoutes(owner)` removes every route of that owner; the path returns 404 after unload;
- Requests match static routes first and dynamic routes second. Dynamic controllers are invoked with the plugin class loader temporarily installed as TCCL, restored afterwards.

Route snapshots are published to `DynamicRouteRegistry` with a monotonically increasing `revision`. The `tenon-doc-swagger` filter watches that revision: it regenerates the OpenAPI document and merges `registry.routes()` whenever plugins come and go, so plugin endpoints appear in `/v3/api-docs` after load and vanish after unload. `App` binds a shared `DynamicRouteRegistry`; when constructing `ServerOptions` manually, pass the same instance through `dynamicRouteRegistry(registry)` to keep Swagger in sync.

## Runnable example

`examples/example-plugin` demonstrates the whole flow: the host exposes management endpoints under `/api/plugins` through `PluginManager`, and the sample plugin in `plugins/` implements `Plugin` plus the host interface `GreeterApi`, registering the dynamic controller `/api/plugin/greeter/greet` in `start`:

```bash
mvn clean package -pl examples/example-plugin -am -DskipTests
./examples/example-plugin/plugins/build.sh          # builds target/greeter-plugin.jar
java -jar examples/example-plugin/target/example-plugin-1.1.0.jar

curl -X POST "http://localhost:8088/api/plugins/load?jar=$PWD/examples/example-plugin/target/greeter-plugin.jar"
curl "http://localhost:8088/api/plugins/greeter/greet?name=Tenon"  # invoked via host API
curl "http://localhost:8088/api/plugin/greeter/greet?name=Tenon"   # plugin dynamic route
curl -X POST "http://localhost:8088/api/plugins/greeter/unload"    # leak report
curl -i "http://localhost:8088/api/plugin/greeter/greet"           # 404 after unload
```

`./examples/example-plugin/plugins/build.sh 1.1.0` builds a new version; overwrite the jar and call `POST /api/plugins/greeter/reload` (or `load` then `reload`) to pick it up without restarting.

### Layout independence

The example defaults to `layered`, but the plugin runtime works with either layout: `TenonLauncher`
installs the same host `TenonClassLoader` as TCCL in both cases, and `App` uses it as the parent of
every `PluginClassLoader`. Rebuild with `-Dtenon.layout=external` to keep dependencies in
`target/tenon-external/lib` and start
`java -jar examples/example-plugin/target/tenon-external/example-plugin-1.1.0.jar` instead.

`plugins/build.sh` only needs the API jars at compile time, so it detects the active layout
automatically (external `lib/`, or `BOOT-INF/lib` extracted from the executable jar); set
`PLUGIN_LIB=/path/to/jars` to override. **Never put a plugin jar into the external `lib/`**:
`TenonLauncher` adds every jar in that directory to the host class path, so the plugin would be
loaded by `TenonClassLoader` and could not be unloaded independently.

## Relation to `tenon-loader`

- `tenon-loader` depends only on the JDK and handles archive bootstrap, classpath indexes and external `lib/` loading; it knows nothing about plugins;
- `tenon-plugin` is a regular dependency packaged with the application (`BOOT-INF/lib` or external `lib/`), parented by the host `TenonClassLoader`;
- plugin jars do not go into `lib/`; they live in the dedicated `plugins/` directory (default) managed by `PluginManager`. A jar in `lib/` is just a regular dependency and cannot be unloaded independently.
