# Build and run

## Requirements

| Item | Version |
| --- | --- |
| JDK (compile) | 17, compiler flag `--release 17` |
| JDK (recommended runtime) | 25 |
| Maven | 3.8+ |
| Node (docs site only) | 18+, see the end of this page |

```bash
export JAVA_HOME=/path/to/jdk17
mvn clean install
```

The Maven reactor builds modules in dependency order. Modules under `examples/` are compiled and tested with the reactor, but `tenon-examples` inherits skip flags for `install`, `deploy`, GPG signing, sources/javadoc jars and Central publishing, so only framework artifacts are installed or published.

## Common commands

```bash
# Full build + tests
mvn clean package

# Run only the centralized regression tests
mvn -pl examples/example-test-case test

# Package without tests
mvn clean package -DskipTests

# Full test run on JDK 25 (verifies the ScopedValue backend)
JAVA_HOME=/path/to/jdk25 mvn clean package
```

## Packaging output

`mvn package` uses the **Maven Shade Plugin** to additionally produce a self-contained fat jar `*-all.jar` for runnable examples. The primary artifact remains a thin jar, so inter-module dependencies are unaffected:

```bash
java -jar examples/example-mvc/target/example-mvc-1.0.0-SNAPSHOT-all.jar
java -jar examples/example-data-mybatis/target/example-data-mybatis-1.0.0-SNAPSHOT-all.jar
java -jar examples/example-websocket/target/example-websocket-1.0.0-SNAPSHOT-all.jar
```

Shade merges `META-INF/services` descriptors, so Guice AOP and the MyBatis `TenonModuleProvider` still work inside the fat jar. The server binds `app.port` from `config.yml`.

::: warning Common fat jar issue
If the fat jar fails with `MissingImplementation` or a module does not activate, `META-INF/services` was almost certainly not merged. Make sure you are running `*-all.jar` and that Shade is configured with `ServicesResourceTransformer`.
:::

## Packaging options compared

| Option | Output | Pros | Cons |
| --- | --- | --- | --- |
| fat jar (current) | Single `*-all.jar` | One `java -jar` runs it, simple deployment | Any dependency change re-uploads the whole jar, poor Docker layer cache hit rate |
| thin jar + `lib/` | Main jar + dependency directory | Docker reuses the layer when dependencies are unchanged | Classpath and distribution directory must be maintained |
| `jlink` / native image | Trimmed runtime | Small size, fast startup | Reflection, SPI and dynamic proxies need extra configuration |

If Docker caching matters, copy dependencies into a separate `lib/` directory and only COPY the main jar; the current fat jar wins on zero configuration.

## Runtime version matrix

| Runtime | Virtual threads | `ThreadValue` backend | Notes |
| --- | --- | --- | --- |
| Java 17 | Off | `thread-local` | Minimum runtime baseline |
| Java 21 | Available | `thread-local` | Virtual threads usable |
| Java 25 | Available | `scoped-value` | Recommended; request state is structurally isolated |

Virtual thread switch:

```yaml
app:
  virtual-threads: true   # requires Java 21+
  biz-threads: 200        # business concurrency limit (Semaphore permits, 503 when full)
```

## Runtime arguments

Every configuration key supports external overrides, see [Configuration](/guide/configuration):

```bash
java -jar app.jar --app.port=9090 --app.env=prod
APP_PORT=9090 APP_ENV=prod java -jar app.jar
java -Dapp.port=9090 -jar app.jar
```

Main method arguments accept five forms: `--key=value`, `--key value`, `-Dkey=value`, `-Dkey value` and `key=value`.

## Building the docs site

This site is built with [VitePress](https://vitepress.dev/), source in `docs/`:

```bash
cd docs
npm install
npm run docs:dev       # local development preview
npm run docs:build     # outputs docs/.vitepress/dist
npm run docs:preview   # preview the build output
```

The docs are bilingual: English is the default locale at the root, and the Simplified Chinese translation lives under `docs/zh/`. Locale configuration (navigation, sidebar, search translations, container labels) is in `docs/.vitepress/config.mts`.

## Next steps

- [Configuration](/guide/configuration)
- [Graceful shutdown](/guide/web/shutdown)
- [Testing](/guide/testing)
