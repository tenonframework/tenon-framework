# example-plugin

`tenon-plugin` 的可运行示例：宿主通过 `PluginManager` 在运行期加载、调用、卸载并重载独立插件 jar，
每个 jar 由独立的 `PluginClassLoader` 隔离。插件可把 JAX-RS 控制器注册为动态路由；卸载时路由自动
注销并返回 `PluginLeakReport` 泄漏报告。

应用监听 `8088` 端口，并在 `/index.html` 提供插件控制台页面。

## 目录结构

```text
pom.xml                                      依赖 tenon-app + tenon-plugin，默认 layered，可切 external
src/main/java/com/example/pluginhost/
  Main.java                                  App.start(Main.class, args)
  GreeterApi.java                            宿主 API 接口（插件通过 parent-first 共享）
  controller/PluginController.java           基于 PluginManager 的管理接口（列表/加载/卸载/重载/调用）
src/main/resources/
  config.yml                                 顶格 plugin 段、app.port 8088 与 web.static
  static/index.html                          由 tenon-web-static 提供的插件控制台页面
plugins/
  build.sh                                   用 javac + jar 构建示例插件（写入插件 manifest）
  src/com/example/plugin/GreeterPlugin.java  实现 Plugin + GreeterApi 的示例插件
  src/com/example/plugin/controller/GreeterController.java  插件注册的动态控制器
  META-INF/services/org.tenonframework.plugin.Plugin    插件 SPI 描述文件
```

插件运行时与打包布局无关。`tenon-plugin` 是普通依赖：默认 `layered` 布局位于 `BOOT-INF/lib`，
`-Dtenon.layout=external` 时位于 `target/tenon-external/lib`。`plugins/build.sh` 会自动识别当前
产物布局，把它作为编译独立插件 jar 的 classpath；也可用 `PLUGIN_LIB=/path/to/jars` 覆盖。

插件 jar 本身**不会**放入 `lib/`：external 布局下 `lib/` 中的 jar 会在启动时加入宿主类路径，
因而无法独立卸载。插件 jar 位于由 `PluginManager` 管理的独立 `plugins/` 目录。

## 配置

`tenon-app` 在 `App.start` 中自动读取顶格 `plugin` 配置：

```yaml
plugin:
  enabled: true         # 显式开启：运行时默认关闭
  dir: plugins          # 相对工作目录，可用 -Dplugin.dir=... 或 PLUGIN_DIR 覆盖
  auto-start: true      # 启动时加载 dir 下全部 *.jar
  unload-timeout: 10000 # 卸载等待在途调用的毫秒数
```

`App` 会把 `PluginManager` 绑定进 Guice，因此 `PluginController` 可以直接注入。生命周期、类加载与
泄漏报告的细节见[运行时插件文档](../../docs/zh/guide/plugins.md)。

## 构建与运行

在仓库根目录执行：

```bash
# 1) 打包宿主（默认 layered 布局；-Dtenon.layout=external 可切换为 lib/）
mvn clean package -pl examples/example-plugin -am -DskipTests

# 2) 编译独立插件 jar（build.sh 自动适配两种布局，也可用 PLUGIN_LIB 指定）
./examples/example-plugin/plugins/build.sh          # 默认 1.0.0
./examples/example-plugin/plugins/build.sh 1.1.0    # 构建用于重载演示的新版本

# 3) 启动应用（在仓库根目录执行时，默认 plugins 目录为空，便于手动体验运行期加载）
java -jar examples/example-plugin/target/example-plugin-1.1.0.jar
```

在另一个终端里，**服务运行期间**加载、调用、卸载并重载插件：

```bash
JAR="$(pwd)/examples/example-plugin/target/greeter-plugin.jar"

# 加载并启动（返回 PluginInfo：版本、状态、插件类、类加载器、控制器数量）
curl -X POST "http://localhost:8088/api/plugins/load?jar=$JAR"

# 通过宿主接口 GreeterApi 调用（withPlugin 计入在途调用并切换 TCCL）
curl "http://localhost:8088/api/plugins/greeter/greet?name=Tenon"
# {"id":"greeter","message":"Hello, Tenon! (from greeter-plugin v1.0.0, ...)","inFlightCalls":0}

# 插件注册的动态控制器路由
curl "http://localhost:8088/api/plugin/greeter/greet?name=Tenon"

# 卸载：等待在途调用、执行清理、注销路由/驱动/线程，并返回泄漏报告
curl -X POST "http://localhost:8088/api/plugins/greeter/unload"
# {"id":"greeter","clean":true,"threads":[],"failedCleanups":[],"deregisteredDrivers":[]}

# 卸载后动态路由返回 404
curl -i "http://localhost:8088/api/plugin/greeter/greet"

# 重新加载
curl -X POST "http://localhost:8088/api/plugins/load?jar=$JAR"

# 替换 jar 后重载（例如先执行 ./plugins/build.sh 1.1.0 再覆盖 $JAR）
curl -X POST "http://localhost:8088/api/plugins/greeter/reload"
# 新版本号从 manifest 的 Tenon-Plugin-Version 读取
```

若希望启动时自动加载，把 jar 放进工作目录下的 `plugins/`，或指定目录：

```bash
mkdir -p /tmp/tenon-plugins && cp examples/example-plugin/target/greeter-plugin.jar /tmp/tenon-plugins/
java -Dplugin.dir=/tmp/tenon-plugins \
  -jar examples/example-plugin/target/example-plugin-1.1.0.jar
curl http://localhost:8088/api/plugins      # 启动时已加载 greeter
```

<http://localhost:8088/index.html> 页面也提供加载、列表、调用、卸载与重载按钮。

> **警告（仅限本地演示）：** `POST /api/plugins/load` 可加载任意 jar，等同于执行其中的代码，
> 切勿在不受信任的网络环境中暴露。

与早先的 `TenonLauncher.loadLibrary` 方案不同，基于 `PluginManager` 的插件**拥有独立的类加载器**：
- 卸载会关闭 `PluginClassLoader` 并移除管理器引用，类加载器可被 GC 回收；
- 插件注册的控制器、托管线程池、清理回调、shutdown hook 与 JDBC 驱动都会随卸载清理，泄漏会出现在 `PluginLeakReport`；
- 替换 jar 后 `reload` 会以新类加载器重新加载，旧版本类不再残留；
- 仍不支持“原地替换已加载的类”：必须先卸载（`unload` 或 `reload`）。

## 相关文档

- [运行时插件](../../docs/zh/guide/plugins.md)
- [示例工程导览](../../docs/zh/guide/examples.md)
