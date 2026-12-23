# 示例工程导览

三个示例模块覆盖了框架的主要用法，建议按顺序阅读源码。

## example-mvc

`Main` 在 `com.example.mvc` 包下，`App.start(Main.class, args)` 以该包为扫描根。

| 路径 | 演示内容 |
| --- | --- |
| `controller/UserController.java` | 全部 Web 能力：REST 路由、`@PathParam`、`Context`/`Request`/`Response`、显式 body、`@UploadFile`、多文件、`request.stream()`、CSV 下载、JSON body 绑定、`@Audit` |
| `service/UserService.java` / `AuditService.java` | 普通 `@Component` 与 Guice 注入 |
| `interceptor/TimingInterceptor.java` | `beforeHandle` / `afterHandle` / `finalProcess`、`order()`、请求属性 |
| `interceptor/AuthInterceptor.java` | 自定义 `matches()`、短路返回 401 |
| `aop/Audit.java` / `AuditAdvice.java` | 自定义注解 + `AnnotationAdvice` |
| `model/User.java` | 简单 POJO |

关键端点：

```text
GET    /users                 列表
GET    /users/{id}            单个 + Context/Request/Response 一致性
GET    /users/meta            显式 status/header/body
GET    /users/http            Request 元数据
GET    /users/download        CSV 下载（中文文件名 + BOM + 公式注入防护）
POST   /users/upload          @UploadFile 单文件
POST   /users/uploads         Request.files("documents") 多文件
GET    /users/secure          拦截器鉴权
POST   /users/stream          请求体可重复读
GET    /users/audited         自定义 AOP 注解
POST   /users                 JSON 请求体绑定
```

## example-data-mybatis

| 路径 | 演示内容 |
| --- | --- |
| `mapper/UserMapper.java` + `mapper/db1/UserMapper.xml` | db1 纯 XML |
| `mapper2/OrderMapper.java` + `mapper/db2/OrderMapper.xml` | db2 注解 + XML 混用（`findByUser` 来自 XML） |
| `mapper3/ProductMapper.java` + `mapper/db3/ProductMapper.xml` | db3 MySQL 纯 XML |
| `service/*Service.java` | `@Transactional` 与 Mapper 注入 |
| `controller/*Controller.java` | 暴露三个数据源的 REST 端点 |
| `resources/config.yml` | 顶层 `datasource` 三数据源配置 |

## example-test-case

集中式回归测试，共享 `src/test/resources/config.yml`（合并两个示例的全部配置节）。覆盖清单见 [测试](/zh/guide/testing)。

## 运行方式

```bash
mvn clean package
java -jar examples/example-mvc/target/example-mvc-1.0.0-SNAPSHOT-all.jar
java -jar examples/example-data-mybatis/target/example-data-mybatis-1.0.0-SNAPSHOT-all.jar
```

```bash
curl http://localhost:8080/users
curl http://localhost:8080/users/download -o 用户列表.csv
```

::: tip 从示例起步
复制 `example-mvc` 的 `Main` + `config.yml` + 一个 Controller，就是最小可运行应用；需要哪个扩展再往 POM 里加对应模块即可。
:::

## 下一步

- [快速开始](/zh/guide/getting-started)
- [测试](/zh/guide/testing)
- [架构与模块](/zh/guide/architecture)
