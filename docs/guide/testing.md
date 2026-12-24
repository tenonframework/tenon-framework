# Testing

`tenon-test` provides a JUnit 5 extension, a TestNG listener, `@Stub` Mockito doubles and a real Netty HTTP test server. Centralized regression tests live in `examples/example-test-case`.

## Service-layer tests (JUnit 5)

```java
@TenonTest(basePackages = {"com.example.mvc"})
class UserServiceTest {

    @Inject private UserService userService;

    @Stub private AuditService auditService;   // replaced by a Mockito mock

    @Test
    void findsUser() {
        when(auditService.describe()).thenReturn("stubbed");
        assertEquals("Ada", userService.find(1L).getName());
    }
}
```

| Annotation / type | Purpose |
| --- | --- |
| `@TenonTest` | Class-level marker enabling `TenonExtension` |
| `@TenonTest(basePackages = ...)` | Specify the scan root |
| `@TenonTest(properties = ...)` | Override `config.yml` properties, restored after the test |
| `@Stub` | Field-level, replace the real bean with a Mockito mock |
| `TenonExtension` | JUnit 5 extension that builds / closes `TenonTestContext` |
| `MockModule` | Binds `@Stub` into Guice |

Configuration override example:

```java
@TenonTest(properties = {"app.port=19090", "web.cors.enabled=false"})
class PortOverrideTest { /* ... */ }
```

## HTTP integration tests

`TenonHttpServer` starts a real Netty server on a **random port**:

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

| Method | Description |
| --- | --- |
| `start(Class, String... packages)` | Start the server |
| `baseUri()` / `url(path)` | Build URLs |
| `get(path)` / `get(path, headers)` | GET |
| `postJson(path, json)` | POST JSON |
| `post(path, body, contentType)` / `post(path)` | Custom POST |
| `appContext()` / `server()` | Access the context and `TenonServer` |
| `close()` | Close (`AutoCloseable`, try-with-resources friendly) |

`TenonServer` itself also exposes `startAsync()`, `boundPort()` and `stop()` for tests needing finer lifecycle control.

## TestNG

`TenonTestListener` gives TestNG context management equivalent to `TenonExtension`.

## Shared configuration

`examples/example-test-case/src/test/resources/config.yml` merges all config sections of the example applications (CORS, i18n, Validator, Static, Shiro, WebSocket, 3 MyBatis datasources …) and is the baseline for all regression tests. `ClassPathScanner` handles both directories and jar resources, so both `mvn test` and `mvn -pl examples/example-test-case test` work.

```bash
mvn test
mvn -pl examples/example-test-case test
```

## Current test coverage

| Topic | Test class |
| --- | --- |
| Service injection / Stub | `@TenonTest` + `TenonExtension` |
| Factory beans / conditional annotations | `BeanFactoryTest` |
| Scoped values | `ThreadValueTest` (both backends, nested scopes, no pool leakage) |
| Config overrides | `@TenonTest(properties)` |
| Serialization | `SerializationConfigTest`, `SerializationHttpTest` |
| Path rules | `PathMatcherTest`, `PathRuleHttpTest` |
| Context layering | `AppContextContractTest` |
| i18n | `I18nConfigFileTest`, `I18nBeanConfigTest` |
| Validator | `ValidatorConfigFileTest`, `ValidatorBeanConfigTest` |
| Static resources | `StaticConfigFileTest`, `StaticBeanConfigTest` |
| Download | `DownloadBodyTest`, `DownloadHttpTest` |
| Shiro | `ShiroConfigTest`, `ShiroHttpTest`, `ShiroBeanConfigTest` |
| MyBatis | `XmlMapperTest`, `AnnotationMapperTest` |

## Dual-runtime verification

Because `ThreadValue` has backend branches, run the full suite on both JDKs:

```bash
JAVA_HOME=/path/to/jdk25 mvn clean package   # scoped-value
JAVA_HOME=/path/to/jdk17 mvn clean package   # thread-local
```

## Next steps

- [Build and run](/guide/build)
- [Configuration keys](/reference/config)
