# 测试

`tenon-test` 提供 JUnit 5 扩展、TestNG 监听、`@Stub` Mockito 替身和真实 Netty HTTP 测试服务器。集中式回归测试位于 `examples/example-test-case`。

## 服务层测试（JUnit 5）

```java
@TenonTest(basePackages = {"com.example.mvc"})
class UserServiceTest {

    @Inject private UserService userService;

    @Stub private AuditService auditService;   // 被 Mockito mock 替换

    @Test
    void findsUser() {
        when(auditService.describe()).thenReturn("stubbed");
        assertEquals("Ada", userService.find(1L).getName());
    }
}
```

| 注解 / 类型 | 作用 |
| --- | --- |
| `@TenonTest` | 类级标记，启用 `TenonExtension` |
| `@TenonTest(basePackages = ...)` | 指定扫描根 |
| `@TenonTest(properties = ...)` | 覆盖 `config.yml` 属性，测试后还原 |
| `@Stub` | 字段级，用 Mockito mock 替换真实 Bean |
| `TenonExtension` | JUnit 5 扩展，构建/关闭 `TenonTestContext` |
| `MockModule` | 把 `@Stub` 绑定进 Guice |

配置覆盖示例：

```java
@TenonTest(properties = {"app.port=19090", "web.cors.enabled=false"})
class PortOverrideTest { /* ... */ }
```

## HTTP 集成测试

`TenonHttpServer` 在**随机端口**启动真实 Netty 服务器：

```java
class UserHttpTest {
    @Test
    void getsUser() throws Exception {
        try (TenonHttpServer server = TenonHttpServer.start(UserHttpTest.class,
                "com.example.mvc")) {
            HttpResponse<String> res = server.get("/users/1");
            assertEquals(200, res.statusCode());

            HttpResponse<String> created = server.postJson("/users",
                    "{\"name\":\"Ada\"}");
            assertEquals(200, created.statusCode());
        }
    }
}
```

| 方法 | 说明 |
| --- | --- |
| `start(Class, String... packages)` | 启动服务器 |
| `baseUri()` / `url(path)` | 拼接 URL |
| `get(path)` / `get(path, headers)` | GET |
| `postJson(path, json)` | POST JSON |
| `post(path, body, contentType)` / `post(path)` | 自定义 POST |
| `appContext()` / `server()` | 拿上下文与 `TenonServer` |
| `close()` | 关闭（`AutoCloseable`，可 try-with-resources） |

`TenonServer` 本身也暴露 `startAsync()`、`boundPort()`、`stop()`，供需要精细控制生命周期的测试使用。

## TestNG

`TenonTestListener` 为 TestNG 提供与 `TenonExtension` 等价的上下文管理。

## 共享配置

`examples/example-test-case/src/test/resources/config.yml` 合并了各示例应用的全部配置节（CORS、i18n、Validator、Static、Shiro、WebSocket、MyBatis 3 个数据源……），是所有回归测试的基线。`ClassPathScanner` 同时支持目录与 jar 资源，`mvn test` 与 `mvn -pl examples/example-test-case test` 都能跑。

```bash
mvn test
mvn -pl examples/example-test-case test
```

## 现有测试覆盖

| 主题 | 测试类 |
| --- | --- |
| 服务注入 / Stub | `@TenonTest` + `TenonExtension` |
| 工厂 Bean / 条件注解 | `BeanFactoryTest` |
| 作用域值 | `ThreadValueTest`（双后端、嵌套作用域、线程池不泄漏） |
| 配置覆盖 | `@TenonTest(properties)` |
| 序列化 | `SerializationConfigTest`、`SerializationHttpTest` |
| 路径规则 | `PathMatcherTest`、`PathRuleHttpTest` |
| 上下文分层 | `AppContextContractTest` |
| i18n | `I18nConfigFileTest`、`I18nBeanConfigTest` |
| Validator | `ValidatorConfigFileTest`、`ValidatorBeanConfigTest` |
| 静态资源 | `StaticConfigFileTest`、`StaticBeanConfigTest` |
| 下载 | `DownloadBodyTest`、`DownloadHttpTest` |
| Shiro | `ShiroConfigTest`、`ShiroHttpTest`、`ShiroBeanConfigTest` |
| MyBatis | `XmlMapperTest`、`AnnotationMapperTest` |

## 双运行时验证

由于 `ThreadValue` 有后端分支，建议同时在两个 JDK 上跑全量：

```bash
JAVA_HOME=/path/to/jdk25 mvn clean package   # scoped-value
JAVA_HOME=/path/to/jdk17 mvn clean package   # thread-local
```

## 下一步

- [构建与运行](/zh/guide/build)
- [配置项速查](/zh/reference/config)
