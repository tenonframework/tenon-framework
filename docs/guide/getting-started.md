# Quick start

## 0. Generate a template project (optional)

From a local checkout of `tenon-framework`, run the scaffolding script:

```bash
./tools/generate-template-project.sh
```

It prompts for `groupId`, `artifactId`, `version` (default `1.0.0-SNAPSHOT`) and `package`, then displays a summary for confirmation. After you confirm, an empty Maven project is created under `~/Downloads/<artifactId>` with:

- `pom.xml` — imports `tenon-dependencies` as a platform BOM and declares `tenon-app` plus `tenon-server-undertow` (Java 17, `tenon-maven-plugin` executable layered jar)
- `src/main/resources/config.yml` — minimal `app` and console logging settings
- `src/main/java/<package>/Main.java` — `App.start(Main.class, args)` entry point
- `.gitignore`

If the target directory already exists and is not empty, the script aborts without overwriting anything. Skip to step 1 if you prefer to create the project manually.

## 1. Add dependencies

Tenon ships a platform BOM, `tenon-dependencies`, that pins every Tenon module plus the verified third-party baseline (Guice, Jackson, Undertow/Tomcat, gRPC, MyBatis and more). Import it to align versions, then add only the modules you need:

```xml
<properties>
  <tenon.version>1.1.0</tenon.version>
</properties>

<dependencyManagement>
  <dependencies>
    <dependency>
      <groupId>org.tenonframework</groupId>
      <artifactId>tenon-dependencies</artifactId>
      <version>${tenon.version}</version>
      <type>pom</type>
      <scope>import</scope>
    </dependency>
  </dependencies>
</dependencyManagement>

<dependencies>
  <!-- Bootstrap entry point + web layer; app transitively brings core/ioc/context/aop/web -->
  <dependency>
    <groupId>org.tenonframework</groupId>
    <artifactId>tenon-app</artifactId>
  </dependency>

  <!-- Explicitly select one HTTP container provider (or use tenon-server-tomcat instead) -->
  <dependency>
    <groupId>org.tenonframework</groupId>
    <artifactId>tenon-server-undertow</artifactId>
  </dependency>

  <!-- Add only the extensions you need; SPI wires them automatically -->
  <dependency>
    <groupId>org.tenonframework</groupId>
    <artifactId>tenon-web-cors</artifactId>
  </dependency>
</dependencies>
```

::: tip Dependency direction
With the BOM imported, omit `<version>` on Tenon dependencies and upgrade them all via `${tenon.version}`. The BOM also manages the third-party versions listed in the [changelog](/changelog) dependency baseline; a `<version>` you declare yourself always wins, and if you already use another platform BOM (for example `spring-boot-dependencies`), declare yours first so it takes precedence. `tenon-app` does **not** pull in an HTTP container: declare exactly one provider (`tenon-server-undertow` or `tenon-server-tomcat`). `tenon-web` already depends transitively on `tenon-core` and `tenon-ioc`, so do not repeat core/ioc in your application POM.
:::

## 2. Write `config.yml`

Place it at `src/main/resources/config.yml`:

```yaml
app:
  name: hello-tenon
  port: 8080

logging:
  appender:
    console:
      enable: true
      level: INFO
```

The minimal configuration is just the `app` node; `port` defaults to 8080 and container worker threads default to `max(4, CPU cores × 2)` (`server.undertow.worker-threads` / `server.tomcat.max-threads`).

## 3. Write the entry point

```java
package com.example.demo;

import org.tenonframework.app.App;

public class Main {
    public static void main(String[] args) {
        App.start(Main.class, args);
    }
}
```

`App.start` does four things: component scanning rooted at `Main`'s package → read and resolve `config.yml` → assemble optional Guice modules through `ServiceLoader` → start the embedded HTTP server (Undertow by default). It returns a **read-only** `AppContext`; use the `App.start(Main.class)` overload when there are no arguments.

::: warning The entry class package matters
The scan root is the entry class's package. Controllers, services, `@Component` and `@Config` classes must live in that package or a subpackage, otherwise they are not discovered.
:::

## 4. Write a service and a controller

```java
package com.example.demo.service;

import org.tenonframework.ioc.mark.Component;

@Component
public class UserService {
    public User find(long id) {
        return new User(id, "Ada");
    }
}
```

```java
package com.example.demo.controller;

import com.example.demo.service.UserService;
import com.google.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import org.tenonframework.web.Context;
import org.tenonframework.web.mark.Controller;

@Controller
@Path("/users")
public class UserController {

    @Inject private UserService userService;

    @GET
    @Path("/{id}")
    public User get(@PathParam("id") long id, Context context) {
        context.response().header("X-Request-Path", context.request().path());
        return userService.find(id);
    }

    @POST
    public User save(User user) {   // JSON body bound automatically
        return userService.save(user);
    }
}
```

`@Controller` is Tenon's component marker (equivalent to `@Component` but recognized by the route scanner). Routing and parameter annotations come from **Jakarta RESTful Web Services 4.0** (`jakarta.ws.rs.*`, not `javax.ws.rs.*`).

## 5. Run and verify

```bash
mvn clean package
java -jar target/hello-tenon-1.0.0.jar

curl -i http://localhost:8080/users/1
```

Response:

```http
HTTP/1.1 200 OK
Content-Type: application/json; charset=UTF-8
X-Request-Path: /users/1

{"id":1,"name":"Ada"}
```

## 6. Override configuration (optional)

Change the port without editing the file; see [Configuration](/guide/configuration) for precedence:

```bash
# Environment variable
APP_PORT=9090 java -jar app.jar

# Command line arguments
java -jar app.jar --app.port=9090
java -jar app.jar -Dapp.port=9090

# JVM system property
java -Dapp.port=9090 -jar app.jar
```

## Common first-run issues

| Symptom | Cause and fix |
| --- | --- |
| 404, no endpoints exist | Components are not under the entry class package; or `javax.ws.rs.*` annotations were used |
| `MissingImplementation` / Guice error | Extension jar is missing; make sure the extension dependency is declared and `repackage` ran |
| Port already in use | `app.port` implicitly overridden by an environment variable; check `APP_PORT` |
| `@Inject` field is null | The class is not a Guice-managed bean (missing `@Component` / `@Controller` / `@Bean`) |
| Slow requests reduce throughput | Controllers occupy container worker threads; raise `server.undertow.worker-threads` / `server.tomcat.max-threads` or offload blocking calls to an async client |

## Next steps

- [Configuration](/guide/configuration): placeholders, override order, all config sections
- [MVC and routing](/guide/web/mvc): argument binding, return values, path matching
- [Example projects](/guide/examples): start from example-mvc / example-data-mybatis
