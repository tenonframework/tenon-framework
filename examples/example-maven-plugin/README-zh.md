# example-maven-plugin

演示 `tenon-maven-plugin` 打包插件的可运行示例。该插件把 Tenon 应用打包为可执行 jar；本示例覆盖
两种布局、Docker 分层产物，以及运行期如何查看当前生效的打包布局。

| 布局 | 构建开关 | 产物 |
| --- | --- | --- |
| `external`（本示例默认） | 无 | `target/tenon-external/example-maven-plugin-1.0.0.jar` + `lib/` |
| `layered` | `-Dtenon.layout=layered` | `target/example-maven-plugin-1.0.0.jar` + `target/tenon-layers/` |

## 环境要求

- 运行时 Java 17+（编译基线 `--release 17`）；Java 25 额外启用虚拟线程与 `ThreadValue` 的
  `ScopedValue` 后端。
- Maven 3.8+ 用于构建。

## 目录结构

```text
pom.xml                                      tenon-maven-plugin repackage 配置
src/main/java/com/example/mavenplugin/
  Main.java                                  App.start(Main.class, args)
  controller/BuildInfoController.java        GET /api/hello 与 GET /api/build-info
  controller/PluginController.java           基于 PluginManager 的插件管理接口
  plugin/GreeterApi.java                     宿主 API 接口（插件通过 parent-first 共享）
plugins/
  build.sh                                   用 javac + jar 构建示例插件（写入插件 manifest）
  src/com/example/plugin/GreeterPlugin.java  实现 TenonPlugin + GreeterApi 的示例插件
  src/com/example/plugin/controller/GreeterController.java  插件注册的动态控制器
  META-INF/services/org.tenonframework.plugin.TenonPlugin    插件 SPI 描述文件
src/main/resources/
  config.yml                                 app.port 8087 与 web.static
  static/index.html                          由 tenon-web-static 提供的打包信息页面
```

## 分层布局

在仓库根目录执行：

```bash
mvn clean package -pl examples/example-maven-plugin -am -DskipTests -Dtenon.layout=layered
java -jar examples/example-maven-plugin/target/example-maven-plugin-1.0.0.jar
```

`repackage` 会把 `target/example-maven-plugin-1.0.0.jar` 替换为可执行 jar，瘦 jar 保留为
`target/example-maven-plugin-1.0.0.jar.original`，并以 `original` classifier 附加。同时生成
Docker 分层目录与 Dockerfile：

```text
target/tenon-layers/
├── Dockerfile
├── loader/                  loader 类、MANIFEST.MF、classpath.idx、layers.idx
├── dependencies/            第三方 release jar
├── tenon-framework/         org.tenonframework:* release jar
├── snapshot-dependencies/   SNAPSHOT jar（本示例为空）
└── application/             应用类与 config.yml
```

Dockerfile 按从稳定到易变的顺序拷贝各层，未变化的层可以复用缓存：

```bash
docker build -t example-maven-plugin:1.0.0 examples/example-maven-plugin/target/tenon-layers
```

也可以对已有的可执行 jar 单独重新生成分层目录：`mvn tenon:layers`。

## 外置依赖布局（默认）

POM 通过 `<tenon.layout>external</tenon.layout>` 将默认布局设为 external，下方的插件演示可直接使用：

```bash
mvn clean package -pl examples/example-maven-plugin -am -DskipTests \
  -Dtenon.generateDockerfile=true
```

```text
target/tenon-external/
├── Dockerfile
├── example-maven-plugin-1.0.0.jar   # 不含依赖的可执行 jar
└── lib/                             # 全部依赖 jar
```

启动方式不变，且不依赖当前工作目录：

```bash
java -jar examples/example-maven-plugin/target/tenon-external/example-maven-plugin-1.0.0.jar
```

jar 的 manifest 声明 `Tenon-Layout: external` 与 `Tenon-Lib: lib`；`TenonLauncher` 按 jar 所在
目录解析 `lib/` 而不是当前目录。可用 `-Dtenon.lib=/opt/app/lib` 或环境变量 `TENON_LIB` 覆盖。
如需文件名恰好为 `run.jar`，设置 `<build><finalName>run</finalName></build>`。external 布局的
`Dockerfile` 先拷贝 `lib/` 再拷贝 jar，以最大化层缓存：

```bash
docker build -t example-maven-plugin:1.0.0 examples/example-maven-plugin/target/tenon-external
```

切回 layered 布局需加 `-Dtenon.layout=layered` 并执行 clean 构建；非 clean 构建中 `repackage` 不会混合两种布局。

## 体验

```bash
curl 'http://localhost:8087/api/hello?name=Tenon'
curl http://localhost:8087/api/build-info
curl http://localhost:8087/index.html
```

打开 <http://localhost:8087/index.html> 即可查看打包信息页。它是 `src/main/resources/static/`
下的静态文件，由 `tenon-web-static` 从 classpath 提供（两种布局下均可用），并渲染
`/api/build-info` 的结果（布局、归档路径、类加载器与依赖列表）。

`/api/build-info` 展示打包进程实际使用的信息：归档路径、布局、`Start-Class`、类加载器，以及
`BOOT-INF/lib`（layered）或 `lib/`（external）中的依赖名称。例如 external 布局返回
`layout: external`、`libraryDirectory: lib`；layered 布局返回 `layout: layered`、
`libraryDirectory: BOOT-INF/lib`。直接在 IDE 中运行 `Main` 会返回 `packaged: false`。

## 运行期插件（tenon-plugin）

本示例同时演示 `external` 布局作为插件宿主。宿主使用 `tenon-plugin` 的 `PluginManager`：
每个插件 jar 由独立的 `PluginClassLoader` 加载（默认 parent-first，与宿主共享 `TenonPlugin`、
`GreeterApi` 与 JAX-RS 注解），可加载、调用、卸载、替换并重新加载。插件在 `start` 中注册
控制器 `/api/plugin/greeter/greet`，卸载后该路由立即返回 404。示例插件位于 `plugins/`，仅用
`javac` + `jar` 构建，不需要额外 Maven 模块。配置见 `config.yml` 的 `tenon.plugin`：

```yaml
tenon:
  plugin:
    enabled: true
    dir: plugins          # 相对工作目录，可用 -Dtenon.plugin.dir=... 或 TENON_PLUGIN_DIR 覆盖
    auto-start: true      # 启动时加载 dir 下全部 *.jar
    unload-timeout: 10000 # 卸载等待在途调用的毫秒数
```

```bash
# 1) 以 external 布局打包示例（默认）
mvn clean package -pl examples/example-maven-plugin -am -DskipTests

# 2) 基于 target/classes 与 target/tenon-external/lib 编译独立插件 jar
./examples/example-maven-plugin/plugins/build.sh          # 默认 1.0.0
./examples/example-maven-plugin/plugins/build.sh 1.1.0    # 构建用于重载演示的新版本

# 3) 启动应用（在仓库根目录执行时，默认 plugins 目录为空，便于手动体验运行期加载）
java -jar examples/example-maven-plugin/target/tenon-external/example-maven-plugin-1.0.0.jar
```

在另一个终端里，**服务运行期间**加载、调用、卸载并重载插件：

```bash
JAR="$(pwd)/examples/example-maven-plugin/target/greeter-plugin.jar"

# 加载并启动（返回 PluginInfo：版本、状态、插件类、类加载器、控制器数量）
curl -X POST "http://localhost:8087/api/plugins/load?jar=$JAR"

# 通过宿主接口 GreeterApi 调用（withPlugin 计入在途调用并切换 TCCL）
curl "http://localhost:8087/api/plugins/greeter/greet?name=Tenon"
# {"id":"greeter","message":"Hello, Tenon! (from greeter-plugin v1.0.0, ...)","inFlightCalls":0}

# 插件注册的动态控制器路由
curl "http://localhost:8087/api/plugin/greeter/greet?name=Tenon"

# 卸载：等待在途调用、执行清理、注销路由/驱动/线程，并返回泄漏报告
curl -X POST "http://localhost:8087/api/plugins/greeter/unload"
# {"id":"greeter","clean":true,"threads":[],"failedCleanups":[],"deregisteredDrivers":[]}

# 卸载后动态路由返回 404
curl -i "http://localhost:8087/api/plugin/greeter/greet"

# 重新加载
curl -X POST "http://localhost:8087/api/plugins/load?jar=$JAR"

# 替换 jar 后重载（例如先执行 ./plugins/build.sh 1.1.0 再覆盖 $JAR）
curl -X POST "http://localhost:8087/api/plugins/greeter/reload"
# 新版本号从 manifest 的 Tenon-Plugin-Version 读取
```

若希望启动时自动加载，把 jar 放进工作目录下的 `plugins/`，或指定目录：

```bash
mkdir -p /tmp/tenon-plugins && cp examples/example-maven-plugin/target/greeter-plugin.jar /tmp/tenon-plugins/
java -Dtenon.plugin.dir=/tmp/tenon-plugins \
  -jar examples/example-maven-plugin/target/tenon-external/example-maven-plugin-1.0.0.jar
curl http://localhost:8087/api/plugins      # 启动时已加载 greeter
```

<http://localhost:8087/index.html> 页面也提供加载、列表、调用、卸载与重载按钮。

> **警告（仅限本地演示）：** `POST /api/plugins/load` 可加载任意 jar，等同于执行其中的代码，
> 切勿在不受信任的网络环境中暴露。

与早先的 `TenonLauncher.loadLibrary` 方案不同，基于 `PluginManager` 的插件**拥有独立的类加载器**：
- 卸载会关闭 `PluginClassLoader` 并移除管理器引用，类加载器可被 GC 回收；
- 插件注册的控制器、托管线程池、清理回调、shutdown hook 与 JDBC 驱动都会随卸载清理，泄漏会出现在 `PluginLeakReport`；
- 替换 jar 后 `reload` 会以新类加载器重新加载，旧版本类不再残留；
- 仍不支持“原地替换已加载的类”：必须先卸载（`unload` 或 `reload`）。

## 演示的打包插件参数

所有参数均可选。POM 中设置了 `mainClass`，并通过 `${tenon.layout}` 将 `layout` 固定为 `external`（默认值），其余参数在此列出供参考。

| 参数 | 属性 | 默认值 | 作用 |
| --- | --- | --- | --- |
| `layout` | `tenon.layout` | `layered` | `layered` 或 `external` |
| `classifier` | `tenon.classifier` | 无 | 不替换主产物，改为以该 classifier 附加可执行 jar（如 `exec`） |
| `attachOriginal` | `tenon.attachOriginal` | `true` | 替换主产物时是否附加原瘦 jar |
| `originalClassifier` | `tenon.originalClassifier` | `original` | 附加瘦 jar 的 classifier |
| `skip` | `tenon.skip` | `false` | 跳过打包 |
| `generateLayers` | `tenon.generateLayers` | `true` | 是否生成 Docker 分层目录（仅 layered） |
| `layersDirectory` | — | `target/tenon-layers` | 分层输出目录 |
| `outputDirectory` | `tenon.outputDirectory` | `target/tenon-external` | external 布局输出目录 |
| `libDirectory` | `tenon.libDirectory` | `lib` | external 依赖目录名 |
| `generateDockerfile` | `tenon.generateDockerfile` | `false` | 是否生成 Dockerfile（external 布局） |
| `baseImage` | `tenon.dockerfile.baseImage` | `eclipse-temurin:25-jre` | 生成 Dockerfile 的基础镜像 |
| `dockerfilePort` | `tenon.dockerfile.port` | 自动（`app.port`，缺省 8080） | 生成 Dockerfile 的 `EXPOSE` 端口 |

## 相关文档

- [构建与运行](../../docs/zh/guide/build.md)
- [示例工程导览](../../docs/zh/guide/examples.md)
