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

`mvn package` 通过 **tenon-maven-plugin**（`repackage` goal）把可运行示例的主产物替换为自包含可执行 jar；原始瘦 jar 保留为 `target/*.jar.original` 并以 `original` classifier 附加，供需要其类的下游模块依赖：

```bash
java -jar examples/example-mvc/target/example-mvc-1.0.0.jar
java -jar examples/example-data-mybatis/target/example-data-mybatis-1.0.0.jar
```

依赖 jar 以嵌套形式放在 `BOOT-INF/lib/` 并由 `tenon-loader` 加载，每个 jar 保留各自的 `META-INF/services` 描述符，无需合并即可让 Guice AOP、MyBatis 的 `TenonModuleProvider` 等 SPI 生效。服务器绑定 `config.yml` 中的 `app.port`。

在自己的应用中启用（版本由 `tenon-parent` 管理）：

```xml
<plugin>
    <groupId>org.tenonframework</groupId>
    <artifactId>tenon-maven-plugin</artifactId>
    <executions>
        <execution>
            <goals><goal>repackage</goal></goals>
            <configuration>
                <mainClass>com.example.Main</mainClass> <!-- 可选，自动探测 -->
            </configuration>
        </execution>
    </executions>
</plugin>
```

默认直接替换主产物。可选参数：`<classifier>exec</classifier>` 保留主产物为瘦 jar 并额外附加可执行 jar；`<attachOriginal>false</attachOriginal>` 不附加原始瘦 jar；`<originalClassifier>thin</originalClassifier>` 修改原始瘦 jar 的 classifier（默认 `original`）。

::: warning 打包常见问题
若启动报 `MissingImplementation` 或模块没生效，确认 `repackage` 已执行且扩展依赖已声明。
:::

## Docker 分层构建

`repackage` 同时生成 `target/tenon-layers/` 分层目录与 `Dockerfile`。层按变更频率从低到高排列，业务代码改动时 Docker 可复用前面所有层：

| 层 | 内容 | 失效条件 |
| --- | --- | --- |
| `loader` | `tenon-loader`、manifest、`classpath.idx`、`layers.idx` | 主类或 classpath 索引变化 |
| `dependencies` | 第三方 release 依赖 | 第三方依赖变化 |
| `tenon-framework` | `org.tenonframework:*` release 依赖 | Tenon 版本升级 |
| `snapshot-dependencies` | SNAPSHOT 依赖 | 快照依赖变化 |
| `application` | 应用 classes 与资源（`config.yml`、`static/`） | 业务代码或配置变化 |

归档条目使用固定时间戳与确定性排序，相同输入产出相同字节，不会被重复构建打断缓存。

```bash
cd target/tenon-layers
docker build -t my-app:1.0.0 .
```

生成的 Dockerfile 逐层 COPY 到 `/app`，并启动：

```dockerfile
ENTRYPOINT ["java", "-cp", "/app", "org.tenonframework.loader.TenonLauncher"]
```

`TenonLauncher` 从 `/app/META-INF/MANIFEST.MF` 读取 `Start-Class`，装配 `BOOT-INF/classes` 与 `BOOT-INF/lib` 的上下文类加载器并调用应用 `main`，镜像内无需解压，也不存在重复的 jar。`EXPOSE` 默认取 `config.yml` 的 `app.port`（无配置时为 8080），可用 `-Dtenon.dockerfile.port=9090` 或 `<dockerfilePort>` 覆盖。

也可以执行 `mvn tenon:layers`，仅从已有可执行 jar 重新生成分层目录与 Dockerfile。

## 打包方式对比

| 方式 | 产物 | 优点 | 缺点 |
| --- | --- | --- | --- |
| 可执行分层 jar（当前） | 可执行 `*.jar` + `target/tenon-layers/` | 本地一条 `java -jar` 即可运行，Docker layer 缓存友好，SPI 描述符天然隔离 | 需要 `tenon-maven-plugin` |
| thin jar + `lib/` | 主 jar + 依赖目录 | 依赖不变时 Docker 可复用 layer | 需要维护 classpath 与分发目录 |
| `jlink` / 原生镜像 | 裁剪运行时 | 体积小、启动快 | 反射、SPI、动态代理需额外配置 |

## 运行时版本矩阵

| 运行时 | `ThreadValue` 后端 | 说明 |
| --- | --- | --- |
| Java 17 | `thread-local` | 最低运行基线 |
| Java 21 | `thread-local` | 兼容运行 |
| Java 25 | `scoped-value` | 推荐，请求状态自动结构化隔离 |

HTTP 工作线程数：

```yaml
server:
  undertow:
    worker-threads: 200   # XNIO worker 线程；默认 max(4, CPU 核数 * 2)
  tomcat:
    max-threads: 200      # Tomcat 工作线程；默认 max(4, CPU 核数 * 2)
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
