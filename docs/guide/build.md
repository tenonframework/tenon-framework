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

GPG signing runs in the `install` phase, before `deploy`: the Central publishing extension stages artifacts during `deploy`, so signatures created in `deploy` would never reach the uploaded bundle (Central rejects the deployment with "Missing signature"). Publishing to Maven Central therefore needs a usable GPG key; for local builds without one, add `-Dgpg.skip=true`.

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

`mvn package` uses **tenon-maven-plugin** (`repackage` goal) to replace the primary artifact of runnable examples with a self-contained executable jar. See [`examples/example-maven-plugin`](https://github.com/tenonframework/tenon-framework/blob/main/examples/example-maven-plugin/README.md) for a runnable demonstration of every option below. The original thin jar is kept as `target/*.jar.original` and attached under the `original` classifier for downstream modules that need its classes. The default `<layout>layered</layout>` embeds dependencies; `<layout>external</layout>` keeps them in a sibling `lib/` directory instead:

```bash
java -jar examples/example-mvc/target/example-mvc-1.1.0.jar
java -jar examples/example-data-mybatis/target/example-data-mybatis-1.1.0.jar
```

Dependency jars are nested under `BOOT-INF/lib/` and loaded by `tenon-loader`, so each jar keeps its own `META-INF/services` descriptors. Guice AOP, the MyBatis `TenonModuleProvider` and other SPI providers work without descriptor merging. The server binds `app.port` from `config.yml`.

To enable it in your own application (the version is managed by `tenon-parent`):

```xml
<plugin>
    <groupId>org.tenonframework</groupId>
    <artifactId>tenon-maven-plugin</artifactId>
    <executions>
        <execution>
            <goals><goal>repackage</goal></goals>
            <configuration>
                <mainClass>com.example.Main</mainClass> <!-- optional, auto-detected -->
            </configuration>
        </execution>
    </executions>
</plugin>
```

By default the primary artifact is replaced in place. Optional parameters: `<classifier>exec</classifier>` keeps the primary artifact thin and attaches the executable jar under that classifier; `<attachOriginal>false</attachOriginal>` skips attaching the original thin jar; `<originalClassifier>thin</originalClassifier>` changes its classifier from the default `original`.

::: warning Common packaging issue
If startup reports `MissingImplementation` or a module does not activate, check that `repackage` ran and that the extension dependency is declared.
:::

## Docker layered build

In the default layered layout, `repackage` also writes `target/tenon-layers/` containing one directory per layer plus a generated `Dockerfile`. Layers are ordered from least to most volatile so Docker reuses unchanged layers when only application code changes:

| Layer | Content | Invalidated when |
| --- | --- | --- |
| `loader` | `tenon-loader`, manifest, `classpath.idx`, `layers.idx` | main class or classpath index changes |
| `dependencies` | third-party release jars | third-party dependency changes |
| `tenon-framework` | `org.tenonframework:*` release jars | Tenon version changes |
| `snapshot-dependencies` | SNAPSHOT jars | snapshot dependency changes |
| `application` | application classes and resources (`config.yml`, `static/`) | application code or config changes |

Archive entries use fixed timestamps and deterministic ordering, so identical inputs produce identical bytes and preserve Docker cache hits.

```bash
cd target/tenon-layers
docker build -t my-app:1.0.0 .
```

The generated Dockerfile copies each layer into `/app` and runs:

```dockerfile
ENTRYPOINT ["java", "-cp", "/app", "org.tenonframework.loader.TenonLauncher"]
```

`TenonLauncher` reads `Start-Class` from `/app/META-INF/MANIFEST.MF`, installs a context class loader over `BOOT-INF/classes` and `BOOT-INF/lib`, and invokes the application's `main`. No extraction or duplicated jar is needed inside the image. `EXPOSE` defaults to `app.port` from `config.yml` (8080 if absent); override with `-Dtenon.dockerfile.port=9090` or `<dockerfilePort>`.

You can also run `mvn tenon:layers` to regenerate only the layered directory and Dockerfile from an existing executable jar. The goal only supports the layered layout.

## External dependency layout

Set `<layout>external</layout>` (or `-Dtenon.layout=external`) to keep all dependency jars outside the executable jar:

```xml
<plugin>
    <groupId>org.tenonframework</groupId>
    <artifactId>tenon-maven-plugin</artifactId>
    <executions>
        <execution>
            <goals><goal>repackage</goal></goals>
            <configuration>
                <layout>external</layout>
                <mainClass>com.example.Main</mainClass> <!-- optional, auto-detected -->
                <!-- optional, defaults shown -->
                <outputDirectory>${project.build.directory}/tenon-external</outputDirectory>
                <libDirectory>lib</libDirectory>
                <generateDockerfile>true</generateDockerfile>
            </configuration>
        </execution>
    </executions>
</plugin>
```

The executable jar uses `${project.build.finalName}.jar`; set `<build><finalName>run</finalName></build>` when you want the file to be literally `run.jar`. The default output is:

```text
target/tenon-external/
├── example-swagger-1.1.0.jar
└── lib/
    ├── a.jar
    └── b.jar
```

Startup is unchanged: `java -jar target/tenon-external/example-swagger-1.1.0.jar`. The manifest declares `Tenon-Layout: external` and `Tenon-Lib: lib`. `TenonLauncher` resolves the library directory relative to the jar location rather than the working directory, loads jars listed in `BOOT-INF/classpath.idx` in order, and then appends any additional jars found in `lib/` sorted by file name. Dependencies can therefore be replaced or added without repackaging the jar. Override the location with `-Dtenon.lib=/opt/app/lib` or `TENON_LIB`; the build cleans `lib/` before copying so removed dependencies do not linger.

At runtime, application code can add a jar with `TenonLauncher.loadLibrary(Path)`. Only classes and resources not loaded before become visible; already loaded classes, Guice bindings and startup SPI modules are not reloaded, so restart after real dependency upgrades. With `<generateDockerfile>true</generateDockerfile>` the plugin writes a Dockerfile that copies `lib/` before the jar for better layer caching:

```dockerfile
COPY lib/ /app/lib/
COPY example-swagger-1.1.0.jar /app/example-swagger-1.1.0.jar
ENTRYPOINT ["java", "-jar", "/app/example-swagger-1.1.0.jar"]
```

## Packaging options compared

| Option | Output | Pros | Cons |
| --- | --- | --- | --- |
| executable layered jar (default) | executable `*.jar` + `target/tenon-layers/` | One `java -jar` locally, Docker layer cache-friendly, SPI descriptors stay intact | Requires `tenon-maven-plugin` |
| external layout (`layout=external`) | final jar + `lib/` directory | Replace or add dependencies without rebuilding the jar; Docker reuses the `lib/` layer | Directory and jar must be deployed together |
| `jlink` / native image | Trimmed runtime | Small size, fast startup | Reflection, SPI and dynamic proxies need extra configuration |

## Runtime version matrix

| Runtime | `ThreadValue` backend | Notes |
| --- | --- | --- |
| Java 17 | `thread-local` | Minimum runtime baseline |
| Java 21 | `thread-local` | Compatible |
| Java 25 | `scoped-value` | Recommended; request state is structurally isolated |

HTTP worker thread count:

```yaml
server:
  undertow:
    worker-threads: 200   # XNIO workers; default max(4, CPU cores * 2)
  tomcat:
    max-threads: 200      # Tomcat worker threads; default max(4, CPU cores * 2)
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
