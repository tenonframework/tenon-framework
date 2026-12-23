# Example projects

Three example modules cover the framework's main usage; reading their source in order is recommended.

## example-mvc

`Main` lives in the `com.example.mvc` package, and `App.start(Main.class, args)` uses that package as the scan root.

| Path | Demonstrates |
| --- | --- |
| `controller/UserController.java` | All web capabilities: REST routes, `@PathParam`, `Context`/`Request`/`Response`, explicit body, `@UploadFile`, multiple files, `request.stream()`, CSV download, JSON body binding, `@Audit` |
| `service/UserService.java` / `AuditService.java` | Plain `@Component` and Guice injection |
| `interceptor/TimingInterceptor.java` | `beforeHandle` / `afterHandle` / `finalProcess`, `order()`, request attributes |
| `interceptor/AuthInterceptor.java` | Custom `matches()`, short-circuit with 401 |
| `aop/Audit.java` / `AuditAdvice.java` | Custom annotation + `AnnotationAdvice` |
| `model/User.java` | Simple POJO |

Key endpoints:

```text
GET    /users                 list
GET    /users/{id}            single + Context/Request/Response consistency
GET    /users/meta            explicit status/header/body
GET    /users/http            Request metadata
GET    /users/download        CSV download (non-ASCII filename + BOM + formula injection guard)
POST   /users/upload          @UploadFile single file
POST   /users/uploads         Request.files("documents") multiple files
GET    /users/secure          interceptor authentication
POST   /users/stream          repeatable request body reads
GET    /users/audited         custom AOP annotation
POST   /users                 JSON request body binding
```

## example-data-mybatis

| Path | Demonstrates |
| --- | --- |
| `mapper/UserMapper.java` + `mapper/db1/UserMapper.xml` | db1 pure XML |
| `mapper2/OrderMapper.java` + `mapper/db2/OrderMapper.xml` | db2 mixed annotation + XML (`findByUser` from XML) |
| `mapper3/ProductMapper.java` + `mapper/db3/ProductMapper.xml` | db3 MySQL pure XML |
| `service/*Service.java` | `@Transactional` and mapper injection |
| `controller/*Controller.java` | REST endpoints for all three datasources |
| `resources/config.yml` | Top-level `datasource` with three datasources |

## example-test-case

Centralized regression tests sharing `src/test/resources/config.yml` (all config sections of both examples merged). See [Testing](/guide/testing) for the coverage list.

## Running

```bash
mvn clean package
java -jar examples/example-mvc/target/example-mvc-1.0.0-SNAPSHOT-all.jar
java -jar examples/example-data-mybatis/target/example-data-mybatis-1.0.0-SNAPSHOT-all.jar
```

```bash
curl http://localhost:8080/users
curl http://localhost:8080/users/download -o 用户列表.csv
```

::: tip Starting from examples
Copy `example-mvc`'s `Main` + `config.yml` + one controller and you have the minimal runnable application; add extension modules to the POM as needed.
:::

## Next steps

- [Quick start](/guide/getting-started)
- [Testing](/guide/testing)
- [Architecture](/guide/architecture)
