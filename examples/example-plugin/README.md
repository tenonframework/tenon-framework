# example-plugin

A runnable example for `tenon-plugin`: the host uses `PluginManager` to load, invoke, unload and
reload standalone plugin jars at runtime, while each jar is isolated in its own
`PluginClassLoader`. Plugins can contribute JAX-RS controllers as dynamic routes; unloading removes
those routes and returns a `PluginLeakReport`.

The application listens on port `8088` and serves a plugin console at `/index.html`.

## Layout

```text
pom.xml                                      tenon-app + tenon-plugin; layered (default) / external
src/main/java/com/example/pluginhost/
  Main.java                                  App.start(Main.class, args)
  GreeterApi.java                            host API interface shared with plugins
  controller/PluginController.java           PluginManager endpoints (list / load / unload / reload / greet)
src/main/resources/
  config.yml                                 top-level plugin section, app.port 8088 and web.static
  static/index.html                          plugin console served by tenon-web-static
plugins/
  build.sh                                   javac + jar build script with plugin manifest
  src/com/example/plugin/GreeterPlugin.java  sample Plugin + GreeterApi implementation
  src/com/example/plugin/controller/GreeterController.java  dynamic controller from the plugin
  META-INF/services/org.tenonframework.plugin.Plugin    plugin SPI descriptor
```

The plugin runtime is independent of the packaging layout. `tenon-plugin` is a regular dependency:
`BOOT-INF/lib` with the default `layered` layout, or `target/tenon-external/lib` after
`-Dtenon.layout=external`. `plugins/build.sh` discovers whichever layout was built as the compile
classpath for the standalone plugin jar; set `PLUGIN_LIB=/path/to/jars` to override it.

Plugin jars are never copied into `lib/`: in the external layout every jar in `lib/` joins the host
class path at startup and therefore cannot be unloaded. They live in the dedicated `plugins/`
directory managed by `PluginManager`.

## Configuration

`tenon-app` reads the top-level `plugin` section during `App.start`:

```yaml
plugin:
  enabled: true         # opt-in: the runtime is disabled by default
  dir: plugins          # relative to the working directory; override with -Dplugin.dir=... or PLUGIN_DIR
  auto-start: true      # load every *.jar in dir at startup
  unload-timeout: 10000 # milliseconds to wait for in-flight calls while unloading
```

`App` binds `PluginManager` into Guice, so `PluginController` can inject it directly. See the
[runtime plugins guide](../../docs/guide/plugins.md) for lifecycle, class loading and leak-report
details.

## Build and run

From the repository root:

```bash
# 1) Package the host (default layered layout; -Dtenon.layout=external switches to lib/)
mvn clean package -pl examples/example-plugin -am -DskipTests

# 2) Build the standalone plugin jar (build.sh adapts to either layout, or set PLUGIN_LIB)
./examples/example-plugin/plugins/build.sh          # default 1.0.0
./examples/example-plugin/plugins/build.sh 1.1.0    # new version for the reload demo

# 3) Start the application (the default plugins directory is empty from the repo root)
java -jar examples/example-plugin/target/example-plugin-1.1.0.jar
```

In another terminal, load, invoke, unload and reload **while the server is running**:

```bash
JAR="$(pwd)/examples/example-plugin/target/greeter-plugin.jar"

# Load and start (returns PluginInfo: version, state, class, class loader, controller count)
curl -X POST "http://localhost:8088/api/plugins/load?jar=$JAR"

# Invoke through the host API (withPlugin counts in-flight calls and switches TCCL)
curl "http://localhost:8088/api/plugins/greeter/greet?name=Tenon"
# {"id":"greeter","message":"Hello, Tenon! (from greeter-plugin v1.0.0, ...)","inFlightCalls":0}

# The dynamic controller contributed by the plugin
curl "http://localhost:8088/api/plugin/greeter/greet?name=Tenon"

# Unload: drains in-flight calls, runs cleanups, removes routes/drivers/threads, returns a leak report
curl -X POST "http://localhost:8088/api/plugins/greeter/unload"
# {"id":"greeter","clean":true,"threads":[],"failedCleanups":[],"deregisteredDrivers":[]}

# Dynamic route is gone after unload
curl -i "http://localhost:8088/api/plugin/greeter/greet"

# Load again, replace the jar (e.g. ./plugins/build.sh 1.1.0) and reload to pick up the new version
curl -X POST "http://localhost:8088/api/plugins/load?jar=$JAR"
curl -X POST "http://localhost:8088/api/plugins/greeter/reload"
```

To auto-load at startup, put the jar in `plugins/` or point the runtime at a directory:

```bash
mkdir -p /tmp/tenon-plugins && cp examples/example-plugin/target/greeter-plugin.jar /tmp/tenon-plugins/
java -Dplugin.dir=/tmp/tenon-plugins \
  -jar examples/example-plugin/target/example-plugin-1.1.0.jar
curl http://localhost:8088/api/plugins      # greeter is already running
```

The page at <http://localhost:8088/index.html> also exposes load, list, invoke, unload and reload
buttons.

> **Warning — local demonstration only:** `POST /api/plugins/load` loads arbitrary jars and is
> equivalent to executing code from them; never expose it beyond a trusted local environment.

Unlike the earlier `TenonLauncher.loadLibrary` approach, `PluginManager` plugins own an isolated
class loader: unloading closes the `PluginClassLoader` and drops manager references so it can be
garbage collected; controllers, managed executors, cleanup callbacks, shutdown hooks and JDBC
drivers registered by the plugin are released on unload, and leftovers are reported in
`PluginLeakReport`. Reload loads the replacement jar in a fresh class loader, so old classes do
not linger. Already loaded classes are still never replaced in place: unload (`unload` or
`reload`) first.

## Related docs

- [Runtime plugins](../../docs/guide/plugins.md)
- [Example projects](../../docs/guide/examples.md)
