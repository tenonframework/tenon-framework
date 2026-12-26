# 构建与运行

## 环境要求

| 项目 | 版本 |
| --- | --- |
| JDK（编译） | 17，编译器参数 `--release 17` |
| JDK（推荐运行） | 25 |
| Maven | 3.8+ |
| Node（仅文档站） | 18+，见文末 |

```bash
export JAVA_HOME=/path/to/jdk17
mvn clean install
```

模块由 Maven reactor 按依赖顺序自动构建。`examples/` 下的示例会随 reactor 一起编译和测试，但 `tenon-examples` 统一跳过了 `install`、`deploy`、GPG 签名、sources/javadoc jar 与 Central 发布，因此仅框架模块会被安装或发布。

## 常用命令

```bash
# 全量构建 + 测试
mvn clean package

# 只跑集中式回归测试
mvn -pl examples/example-test-case test

# 跳过测试打包
mvn clean package -DskipTests

# 指定 JDK 25 运行全量测试（验证 ScopedValue 后端）
JAVA_HOME=/path/to/jdk25 mvn clean package
```

## 打包产物

`mvn package` 通过 **Maven Shade Plugin** 额外为可运行示例生成自包含 fat jar `*-all.jar`，主产物仍是 thin jar，所以模块间依赖不受影响：

```bash
java -jar examples/example-mvc/target/example-mvc-1.0.0-SNAPSHOT-all.jar
java -jar examples/example-data-mybatis/target/example-data-mybatis-1.0.0-SNAPSHOT-all.jar
java -jar examples/example-websocket/target/example-websocket-1.0.0-SNAPSHOT-all.jar
```

Shade 会合并 `META-INF/services` 描述符，因此 Guice AOP 与 MyBatis 的 `TenonModuleProvider` 在 fat jar 里仍然生效。服务器绑定 `config.yml` 中的 `app.port`。

::: warning fat jar 常见问题
若 fat jar 启动报 `MissingImplementation` 或模块没生效，基本都是 `META-INF/services` 没被合并。确认用的是 `*-all.jar`，并且 Shade 配置了 `ServicesResourceTransformer`。
:::

## 打包方式对比

| 方式 | 产物 | 优点 | 缺点 |
| --- | --- | --- | --- |
| fat jar（当前） | 单个 `*-all.jar` | 一条 `java -jar` 就能跑，部署简单 | 每次依赖变动整包重传，Docker layer 缓存命中率低 |
| thin jar + `lib/` | 主 jar + 依赖目录 | 依赖不变时 Docker 可复用 layer | 需要维护 classpath 与分发目录 |
| `jlink` / 原生镜像 | 裁剪运行时 | 体积小、启动快 | 反射、SPI、动态代理需额外配置 |

若关注 Docker 缓存，可把依赖拷到独立 `lib/` 目录并只 COPY 主 jar；当前 fat jar 方式胜在零配置。

## 运行时版本矩阵

| 运行时 | 虚拟线程 | `ThreadValue` 后端 | 说明 |
| --- | --- | --- | --- |
| Java 17 | 关闭 | `thread-local` | 最低运行基线 |
| Java 21 | 可开启 | `thread-local` | 虚拟线程可用 |
| Java 25 | 可开启 | `scoped-value` | 推荐，请求状态自动结构化隔离 |

虚拟线程开关：

```yaml
app:
  virtual-threads: true   # 需 Java 21+
  biz-threads: 200        # 业务并发上限（Semaphore 许可数，满时返回 503）
```

## 运行参数

所有配置项都支持外部覆盖，见 [配置体系](/zh/guide/configuration)：

```bash
java -jar app.jar --app.port=9090 --app.env=prod
APP_PORT=9090 APP_ENV=prod java -jar app.jar
java -Dapp.port=9090 -jar app.jar
```

main 方法参数支持 `--key=value`、`--key value`、`-Dkey=value`、`-Dkey value`、`key=value` 五种形式。

## 文档站构建

本站由 [VitePress](https://vitepress.dev/) 构建，源码在 `docs/`：

```bash
cd docs
npm install
npm run docs:dev       # 本地开发预览
npm run docs:build     # 产出 docs/.vitepress/dist
npm run docs:preview   # 预览构建产物
```

文档站为中英双语：根目录是默认英文，简体中文位于 `docs/zh/`。语言配置（导航、侧边栏、搜索文案、容器标签）集中在 `docs/.vitepress/config.mts`。

## 下一步

- [配置体系](/zh/guide/configuration)
- [优雅停机](/zh/guide/web/shutdown)
- [测试](/zh/guide/testing)
