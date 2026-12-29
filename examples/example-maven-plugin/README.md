# example-maven-plugin

A runnable example for `tenon-maven-plugin`, the packaging plugin that turns a Tenon application
into an executable jar. It demonstrates both packaging layouts, Docker layer output, and how to
inspect the active layout at runtime.

| Layout | Build switch | Output |
| --- | --- | --- |
| `external` (default in this example) | none | `target/tenon-external/example-maven-plugin-1.0.0.jar` + `lib/` |
| `layered` | `-Dtenon.layout=layered` | `target/example-maven-plugin-1.0.0.jar` + `target/tenon-layers/` |

## Requirements

- Java 17+ at runtime (compiled with `--release 17`); Java 25 additionally enables virtual
  threads and the `ThreadValue` `ScopedValue` backend.
- Maven 3.8+ to build.

## Layout

```text
pom.xml                                      tenon-maven-plugin repackage configuration
src/main/java/com/example/mavenplugin/
  Main.java                                  App.start(Main.class, args)
  controller/BuildInfoController.java        GET /api/hello and GET /api/build-info
src/main/resources/
  config.yml                                 app.port 8087 and web.static
  static/index.html                          packaging inspector page served by tenon-web-static
```

## Layered layout

```bash
mvn clean package -pl examples/example-maven-plugin -am -DskipTests -Dtenon.layout=layered
java -jar examples/example-maven-plugin/target/example-maven-plugin-1.0.0.jar
```

`repackage` replaces `target/example-maven-plugin-1.0.0.jar` with the executable jar; the thin
jar is kept as `target/example-maven-plugin-1.0.0.jar.original` and attached under the `original`
classifier. It also writes Docker layer directories and a Dockerfile:

```text
target/tenon-layers/
├── Dockerfile
├── loader/                  loader classes, MANIFEST.MF, classpath.idx, layers.idx
├── dependencies/            third-party release jars
├── tenon-framework/         org.tenonframework:* release jars
├── snapshot-dependencies/   SNAPSHOT jars (empty for this example)
└── application/             app classes and config.yml
```

The Dockerfile copies each layer in order so unchanged layers stay cached:

```bash
docker build -t example-maven-plugin:1.0.0 examples/example-maven-plugin/target/tenon-layers
```

You can also regenerate only the layers from an existing jar with `mvn tenon:layers`.

## External layout (default)

The POM sets `<tenon.layout>external</tenon.layout>` so dependencies live in a sibling `lib/` directory by default:

```bash
mvn clean package -pl examples/example-maven-plugin -am -DskipTests \
  -Dtenon.generateDockerfile=true
```

```text
target/tenon-external/
├── Dockerfile
├── example-maven-plugin-1.0.0.jar   # small executable jar, no dependencies inside
└── lib/                             # every dependency jar
```

Startup is unchanged and works from any working directory:

```bash
java -jar examples/example-maven-plugin/target/tenon-external/example-maven-plugin-1.0.0.jar
```

The jar's manifest declares `Tenon-Layout: external` and `Tenon-Lib: lib`; `TenonLauncher`
resolves `lib/` relative to the jar location, not the current directory. Override the location
with `-Dtenon.lib=/opt/app/lib` or the `TENON_LIB` environment variable. Set
`<build><finalName>run</finalName></build>` if you want the jar to be literally `run.jar`.
The external `Dockerfile` copies `lib/` before the jar to maximize layer caching:

```bash
docker build -t example-maven-plugin:1.0.0 examples/example-maven-plugin/target/tenon-external
```

Build the layered layout with `-Dtenon.layout=layered` and a clean build; `repackage` refuses to
mix layouts in a non-clean build.

## Try it

```bash
curl 'http://localhost:8087/api/hello?name=Tenon'
curl http://localhost:8087/api/build-info
curl http://localhost:8087/index.html
```

Open <http://localhost:8087/index.html> for the packaging inspector page. It is a static file in
`src/main/resources/static/`, served from the classpath by `tenon-web-static` in both layouts, and
renders the result of `/api/build-info` (layout, archive path, class loader and dependencies).

`/api/build-info` reports what the packaged process actually uses: the archive path, layout,
`Start-Class`, class loader, and the dependency names from `BOOT-INF/lib` (layered) or `lib/`
(external). For example, in the external layout it returns `layout: external` and
`libraryDirectory: lib`; in the layered layout it returns `layout: layered` and
`libraryDirectory: BOOT-INF/lib`. Running `Main` directly from an IDE reports `packaged: false`.

## Packaging plugin options

All parameters are optional. The POM sets `mainClass` and pins `layout` to `${tenon.layout}`
(default `external`); the rest are shown here for reference.

| Parameter | Property | Default | Purpose |
| --- | --- | --- | --- |
| `layout` | `tenon.layout` | `layered` | `layered` or `external` |
| `classifier` | `tenon.classifier` | none | Attach the executable jar instead of replacing the primary artifact (e.g. `exec`) |
| `attachOriginal` | `tenon.attachOriginal` | `true` | Attach the thin jar under the original classifier when replacing |
| `originalClassifier` | `tenon.originalClassifier` | `original` | Classifier of the attached thin jar |
| `skip` | `tenon.skip` | `false` | Skip repackaging |
| `generateLayers` | `tenon.generateLayers` | `true` | Write Docker layer directories (layered only) |
| `layersDirectory` | — | `target/tenon-layers` | Layer output directory |
| `outputDirectory` | `tenon.outputDirectory` | `target/tenon-external` | External layout output directory |
| `libDirectory` | `tenon.libDirectory` | `lib` | External library directory name |
| `generateDockerfile` | `tenon.generateDockerfile` | `false` | Write a Dockerfile (external layout) |
| `baseImage` | `tenon.dockerfile.baseImage` | `eclipse-temurin:25-jre` | Base image in the generated Dockerfile |
| `dockerfilePort` | `tenon.dockerfile.port` | auto (`app.port`, else 8080) | `EXPOSE` port in the generated Dockerfile |

## Related docs

- [Build and run](../../docs/guide/build.md)
- [Example projects](../../docs/guide/examples.md)
- [Runtime plugin example](../example-plugin/README.md)
