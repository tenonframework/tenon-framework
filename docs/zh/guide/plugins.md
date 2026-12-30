# 运行时插件（tenon-plugin）

`tenon-plugin` 提供运行期可插拔能力：每个插件 jar 拥有独立的 `PluginClassLoader`，可独立加载、启动、卸载、替换并重新加载，卸载时探测线程与清理泄漏并输出报告。

它与打包无关：`tenon-loader` 仍只负责可执行归档的引导与布局（`layered` / `external`），`tenon-plugin` 是普通依赖，位于 `BOOT-INF/lib` 或 external 布局的 `lib/` 中，由宿主 `TenonClassLoader` 作为父加载器。

## 快速开始

### 1. 配置插件目录

`tenon-app` 在 `App.start` 中自动读取顶格 `plugin` 配置：

```yaml
plugin:
  enabled: true            # 显式开启：默认关闭，关闭后不创建 PluginManager
  dir: plugins             # 相对工作目录，或绝对路径
  auto-start: true         # 启动时加载 dir 下全部 *.jar
  unload-timeout: 10000    # 卸载等待在途调用的毫秒数
  child-first-packages: [] # 例外：按包前缀改为 child-first
```

所有标量都受外部覆盖机制影响，可用 `-Dplugin.dir=/opt/app/plugins` 或环境变量 `PLUGIN_DIR` 覆盖。目录不存在时启动不报错，只是没有可加载的插件。

插件运行时**默认关闭**（`enabled: false`）：不显式配置 `plugin.enabled: true` 时，不会创建 `PluginManager`，`plugins/` 下的 jar 也不会被实例化或执行。显式开启后，再由 `auto-start` 决定是启动时加载还是按需加载。

开启后，`App` 会把 `PluginManager` 与 `DynamicRouteRegistry` 绑定进 Guice，因此控制器或其他 Bean 可以直接 `@Inject PluginManager`。

### 2. 编写插件

插件只依赖 `tenon-plugin` 的接口（编译期由宿主提供）。实现 `Plugin`：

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
        context.newExecutor("worker", 1).submit(() -> { /* 后台任务 */ });
        context.onCleanup(() -> { /* 释放自己持有的资源 */ });
    }

    @Override
    public void stop() {
    }
}
```

插件 jar 需要包含：

- `META-INF/services/org.tenonframework.plugin.Plugin`，内容为插件实现类的全限定名（每个 jar 只允许一个提供者）；
- manifest 属性：

```text
Tenon-Plugin-Id: greeter
Tenon-Plugin-Version: 1.0.0
Tenon-Plugin-Requires: 1.0
```

`Tenon-Plugin-Id` 若声明必须与 `id()` 一致；`Tenon-Plugin-Version` 存在时覆盖 `version()`；`Tenon-Plugin-Requires` 校验插件 API 主版本（当前 `1.0`），不兼容的插件在加载前被拒绝。

### 3. 运行期加载、调用、卸载与重载

`PluginManager` 的常用操作：

```java
PluginManager plugins; // 通过 @Inject 获得

PluginInfo info = plugins.load(Path.of("/opt/app/plugins/greeter.jar")); // 加载并启动
plugins.loadAll();                        // 加载目录下全部 *.jar，坏 jar 记录日志并跳过
plugins.list();                           // 当前已加载插件快照
plugins.isRunning("greeter");
plugins.inFlightCalls("greeter");

String message = plugins.withPlugin("greeter",
        plugin -> ((GreeterApi) plugin).greet("Tenon")); // 计入在途调用并切换 TCCL

PluginLeakReport report = plugins.unload("greeter");   // 等待在途调用、清理、注销路由与驱动
plugins.reload("greeter");                             // 卸载后从同一路径重新加载（可替换 jar）
plugins.close();                                       // 卸载全部插件（App 关闭时自动调用）
```

`load` 失败会完整回滚：注销已注册控制器、执行 `stop()` 与清理回调、移除 JVM shutdown hook、注销 JDBC 驱动、中断托管线程并关闭类加载器。

## 类加载策略

默认 **parent-first**：插件类加载时先委托父加载器（宿主的 `TenonClassLoader`），只有在宿主找不到时才从插件 jar 加载。因此：

- 宿主 API 接口（如上面的 `GreeterApi`）在插件与宿主中是同一个 `Class`，可以直接强转与互相调用；
- 插件 jar 只应打包自己的实现与资源，不必（也不应）重复打包框架或宿主类；
- 插件独占的类不会泄漏到宿主（宿主类加载器无法 `Class.forName` 到插件类）。

如果某个依赖必须使用与宿主不同的版本，可为指定包前缀开启 child-first：

```yaml
plugin:
  child-first-packages:
    - com.acme.thirdparty
```

匹配前缀的类会先在插件 jar 内查找，找不到再委托父加载器。**这会破坏这些包与宿主共享类的同一性**，仅在确有必要时使用。

插件类加载器隔离不是安全沙箱：插件代码以宿主进程权限运行。

## 生命周期与卸载

状态迁移：

```text
LOADED → RUNNING → STOPPING → STOPPED → UNLOADED
             ↘ FAILED（加载或启动失败，已回滚）
```

`unload(id)` 的步骤：

1. 将状态置为 `STOPPING`，拒绝新的 `withPlugin` 调用，并等待在途调用计数归零（超过 `unload-timeout` 失败并把状态恢复为 `RUNNING`）；
2. 通过 `PluginControllerRegistrar` 注销该插件注册的动态路由；
3. 在插件类加载器的 TCCL 下调用 `stop()`；
4. 逆序执行清理回调（`registerCleanup` / `onCleanup`，托管线程池的 `shutdownNow` 也注册为清理回调）；
5. 移除插件注册的 JVM shutdown hook；
6. 注销 `context.registerDriver(...)` 登记的 JDBC 驱动（通过宿主可见的包装器实现）；
7. 中断托管线程，短暂等待其退出，然后收集仍存活且引用插件类加载器的线程；
8. 关闭 `PluginClassLoader` 并从管理器移除全部引用，使类加载器可被 GC 回收。

返回的 `PluginLeakReport` 包含 `getThreads()`、`getFailedCleanups()`、`getDeregisteredDrivers()` 与 `isClean()`。只要还有线程引用插件类加载器或清理失败，`isClean()` 为 `false`，需要排查插件是否遗漏了资源释放。

## PluginContext 能力

| 方法 | 说明 |
| --- | --- |
| `getBean(Class<T>)` | 从宿主应用上下文获取 Bean（由 `App` 注入解析器） |
| `registerController(Object)` | 注册 JAX-RS 控制器实例，由宿主映射为动态路由 |
| `registerCleanup(AutoCloseable)` / `onCleanup(Runnable)` | 卸载时逆序执行（失败会记录进泄漏报告） |
| `newThreadFactory(name[, daemon])` | 创建带插件前缀、TCCL 指向插件加载器的线程工厂并纳入托管 |
| `newExecutor(name[, threads])` | 创建受管线程池，卸载时自动 `shutdownNow` |
| `addShutdownHook(name, Runnable)` | 注册 JVM shutdown hook，卸载时自动移除 |
| `registerDriver(Driver)` | 注册 JDBC 驱动，卸载时自动从 `DriverManager` 注销 |
| `call(Callable<T>)` | 在插件 TCCL 下执行回调 |

## 动态路由与 Controller 扩展

插件注册的控制器会走宿主路由层：

- `Server.registerRoutes(owner, controllers...)` 扫描控制器实例生成路由，并以 `owner`（插件 id）为分区保存；同 owner 再次注册是整体替换，旧路由同时失效；
- 路由冲突（与静态路由或其他 owner 的路径 + 方法相同）会抛出 `IllegalStateException("Route already registered: ...")`，插件启动随之失败并回滚；
- `Server.unregisterRoutes(owner)` 删除该 owner 的全部路由，卸载后路径返回 404；
- 请求匹配顺序为静态路由优先、动态路由兜底；动态控制器在调用时会临时切换到插件类加载器的 TCCL，调用结束后恢复。

动态路由快照会同步到 `DynamicRouteRegistry`（`revision` 单调递增）。`tenon-doc-swagger` 的文档过滤器会观察该 `revision`：插件加载或卸载后重新生成文档并合并 `registry.routes()`，因此插件注册的接口会自动出现在 `/v3/api-docs` 中、卸载后消失。`App` 已经绑定共享的 `DynamicRouteRegistry`；手动构造 `ServerOptions` 时可通过 `dynamicRouteRegistry(registry)` 传入同一实例以保持 Swagger 联动。

## 可运行示例

`examples/example-plugin` 是完整演示：宿主通过 `PluginManager` 提供 `/api/plugins` 管理接口，示例插件 `plugins/` 实现 `Plugin` 与宿主接口 `GreeterApi`，并在 `start` 中注册动态控制器 `/api/plugin/greeter/greet`：

```bash
mvn clean package -pl examples/example-plugin -am -DskipTests
./examples/example-plugin/plugins/build.sh          # 生成 target/greeter-plugin.jar
java -jar examples/example-plugin/target/example-plugin-1.1.0.jar

curl -X POST "http://localhost:8088/api/plugins/load?jar=$PWD/examples/example-plugin/target/greeter-plugin.jar"
curl "http://localhost:8088/api/plugins/greeter/greet?name=Tenon"  # 通过宿主接口调用
curl "http://localhost:8088/api/plugin/greeter/greet?name=Tenon"   # 插件注册的动态路由
curl -X POST "http://localhost:8088/api/plugins/greeter/unload"    # 返回泄漏报告
curl -i "http://localhost:8088/api/plugin/greeter/greet"           # 卸载后 404
```

`./examples/example-plugin/plugins/build.sh 1.1.0` 可以构建新版本插件；覆盖原 jar 后调用 `POST /api/plugins/greeter/reload`（或先 `load` 再 `reload`）即可加载新版本。

### 与打包布局无关

示例默认 `layered`，但插件运行时对两种布局完全一致：`TenonLauncher` 都会把同一个宿主
`TenonClassLoader` 设为 TCCL，`App` 再以它作为每个 `PluginClassLoader` 的父加载器。加上
`-Dtenon.layout=external` 重新打包可把依赖放到 `target/tenon-external/lib`，此时启动命令改为
`java -jar examples/example-plugin/target/tenon-external/example-plugin-1.1.0.jar`。

`plugins/build.sh` 编译插件只需要 API jar，因此会自动识别当前布局（external 的 `lib/`，或从
可执行 jar 中解压 `BOOT-INF/lib`），也可用 `PLUGIN_LIB=/path/to/jars` 覆盖。**切勿把插件 jar
放进 external 的 `lib/`**：`TenonLauncher` 会把该目录下所有 jar 加入宿主类路径，插件将由
`TenonClassLoader` 直接加载，从而失去独立卸载能力。

## 与 `tenon-loader` 的关系

- `tenon-loader` 保持仅依赖 JDK，负责可执行归档的引导、classpath 索引与外置 `lib/` 加载，不感知插件机制；
- `tenon-plugin` 是普通依赖，随应用进入归档（`BOOT-INF/lib` 或 external `lib/`），父加载器是宿主 `TenonClassLoader`；
- 插件 jar 不放入 `lib/`，而是放在独立的 `plugins/` 目录（默认）中由 `PluginManager` 管理；放在 `lib/` 里会被当作普通依赖，无法独立卸载。
