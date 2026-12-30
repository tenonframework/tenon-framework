# 快速开始

## 0. 生成模板工程（可选）

在本地 `tenon-framework` 仓库目录下运行脚手架脚本：

```bash
./tools/generate-template-project.sh
```

脚本会依次提示输入 `groupId`、`artifactId`、`version`（默认 `1.0.0-SNAPSHOT`）和 `package`，随后展示汇总信息等待确认。确认后会在 `~/Downloads/<artifactId>` 下创建一个空的 Maven 工程，包含：

- `pom.xml`：导入平台 BOM `tenon-dependencies`，声明 `tenon-app` 与 `tenon-server-undertow`（Java 17，`tenon-maven-plugin` 打可执行分层 jar）
- `src/main/resources/config.yml`：最小 `app` 与 console 日志配置
- `src/main/java/<package>/Main.java`：`App.start(Main.class, args)` 入口类
- `.gitignore`

若目标目录已存在且非空，脚本会中止且不会覆盖任何文件。如需手动创建工程，请直接从第 1 节开始。

## 1. 准备依赖

Tenon 提供平台 BOM `tenon-dependencies`，统一管理所有 Tenon 模块及经过验证的第三方依赖基线（Guice、Jackson、Undertow/Tomcat、gRPC、MyBatis 等）。先导入它对齐版本，再按需引入模块：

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
  <!-- 启动入口 + Web 层，app 会传递引入 core/ioc/context/aop/web -->
  <dependency>
    <groupId>org.tenonframework</groupId>
    <artifactId>tenon-app</artifactId>
  </dependency>

  <!-- 显式选择一个 HTTP 容器 provider（也可换成 tenon-server-tomcat） -->
  <dependency>
    <groupId>org.tenonframework</groupId>
    <artifactId>tenon-server-undertow</artifactId>
  </dependency>

  <!-- 需要哪个扩展就加哪个，SPI 自动装配 -->
  <dependency>
    <groupId>org.tenonframework</groupId>
    <artifactId>tenon-web-cors</artifactId>
  </dependency>
</dependencies>
```

::: tip 依赖方向
导入 BOM 后，Tenon 依赖无需逐个写 `<version>`，只需通过 `${tenon.version}` 统一升级。BOM 同时管理[发版日志](/zh/changelog)依赖基线表中列出的第三方版本；自行显式写 `<version>` 永远优先，若已在使用其他平台 BOM（如 `spring-boot-dependencies`），把自己的放在前面即可优先。`tenon-app` **不会**传递引入 HTTP 容器，必须显式声明且只保留一个 provider（`tenon-server-undertow` 或 `tenon-server-tomcat`）。`tenon-web` 已经传递依赖了 `tenon-core` 与 `tenon-ioc`，不要把 core/ioc 重复写进业务 POM。
:::

## 2. 写 `config.yml`

放在 `src/main/resources/config.yml`：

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

最小配置只有 `app` 节点；`port` 默认 8080，容器工作线程默认 `max(4, CPU 核数 × 2)`（`server.undertow.worker-threads` / `server.tomcat.max-threads`）。

## 3. 写入口类

```java
package com.example.demo;

import org.tenonframework.app.App;

public class Main {
    public static void main(String[] args) {
        App.start(Main.class, args);
    }
}
```

`App.start` 做四件事：以 `Main` 所在包为根做组件扫描 → 读取并解析 `config.yml` → 通过 `ServiceLoader` 装配可选 Guice 模块 → 启动嵌入式 HTTP 服务器（默认 Undertow）。它返回**只读**的 `AppContext`，无参场景可用 `App.start(Main.class)` 重载。

::: warning 启动类所在包很关键
扫描根是入口类的 package。控制器、Service、`@Component`、`@Config` 都必须在该包或其子包下，否则不会被发现。
:::

## 4. 写 Service 与 Controller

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
    public User save(User user) {   // JSON 请求体自动绑定
        return userService.save(user);
    }
}
```

`@Controller` 是 Tenon 的组件标记（等价于 `@Component` 且会被路由扫描器识别），路由与参数注解来自 **Jakarta RESTful Web Services 4.0**（`jakarta.ws.rs.*`，不是 `javax.ws.rs.*`）。

## 5. 运行并验证

```bash
mvn clean package
java -jar target/hello-tenon-1.0.0.jar

curl -i http://localhost:8080/users/1
```

响应：

```http
HTTP/1.1 200 OK
Content-Type: application/json; charset=UTF-8
X-Request-Path: /users/1

{"id":1,"name":"Ada"}
```

## 6. 覆盖配置（可选）

无需改文件即可改端口，优先级见 [配置体系](/zh/guide/configuration)：

```bash
# 环境变量
APP_PORT=9090 java -jar app.jar

# 命令行参数
java -jar app.jar --app.port=9090
java -jar app.jar -Dapp.port=9090

# JVM 系统属性
java -Dapp.port=9090 -jar app.jar
```

## 常见首次启动问题

| 现象 | 原因与处理 |
| --- | --- |
| 404，接口全都不存在 | 组件不在入口类包下；或用了 `javax.ws.rs.*` 注解 |
| `MissingImplementation` / Guice 报错 | 扩展依赖缺失，确认扩展依赖已声明且 `repackage` 已执行 |
| 端口被占用 | `app.port` 被环境变量隐式覆盖，检查 `APP_PORT` |
| `@Inject` 字段为 null | 该类不是 Guice 管理的 Bean（缺 `@Component` / `@Controller` / `@Bean`） |
| 慢请求导致吞吐下降 | 控制器占用容器工作线程；可调大 `server.undertow.worker-threads` / `server.tomcat.max-threads` 或将阻塞调用改为异步客户端 |

## 下一步

- [配置体系](/zh/guide/configuration)：占位符、覆盖顺序、全部配置节
- [MVC 与路由](/zh/guide/web/mvc)：参数绑定、返回值、路径匹配
- [示例工程导览](/zh/guide/examples)：直接照着 example-mvc / example-data-mybatis 改
