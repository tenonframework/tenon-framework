# MVC 与路由

Tenon 的 Web 层是运行在可插拔 HTTP 服务器上的 **Jakarta RESTful Web Services 4.0** 风格 MVC：用 `jakarta.ws.rs.*` 注解声明路由，由 `RouteTrie` 做高效匹配，参数由 `ArgumentResolver` 统一解析。

## 声明控制器

```java
@Controller
@Path("/users")
public class UserController {

    @Inject private UserService userService;

    @GET
    public List<User> list() { return userService.findAll(); }

    @GET @Path("/{id}")
    public User get(@PathParam("id") long id) { return userService.find(id); }

    @POST
    public User save(User user) { return userService.save(user); }

    @PUT @Path("/{id}")
    public User update(@PathParam("id") long id, User user) { ... }

    @DELETE @Path("/{id}")
    public void delete(@PathParam("id") long id) { ... }
}
```

| 注解 | 说明 |
| --- | --- |
| `@Controller`（`org.tenonframework.web.mark`） | 组件 + 路由来源标记 |
| `@Path`（`jakarta.ws.rs`） | 类级前缀 + 方法级路径 |
| `@GET` / `@POST` / `@PUT` / `@DELETE` / `@PATCH` / `@HEAD` / `@OPTIONS` | HTTP 方法 |
| `@PathParam` / `@QueryParam` / `@HeaderParam` / `@FormParam` | 参数来源 |
| `@UploadFile("field")`（Tenon） | 绑定上传文件 |

::: warning 命名空间
必须用 `jakarta.ws.rs.*`。`javax.ws.rs.*` 是旧版 JAX-RS，不会被 `ResourceScanner` 识别。
:::

## 路由匹配

`ResourceScanner` 扫描带 `@Controller` 的类，构建 `Route`，注册进 `RouteTrie`（前缀树）。匹配结果 `RouteMatch` 包含目标方法、路径模板与提取出的路径参数。

- 类级 `@Path` 与方法级 `@Path` 拼接。
- `/{id}` 形式的模板参数由 `RouteTrie` 提取，可用 `request.pathParam("id")` 或 `@PathParam` 读取。
- **HEAD 请求**若没有显式 `@HEAD` 路由，会回落到匹配的 `GET` 路由，但只写响应头、不写 body。
- 精确路径优先于模板路径（由 trie 结构保证）。

## 参数绑定

`ArgumentResolver` 按参数类型与注解依次解析：

| 参数写法 | 来源 |
| --- | --- |
| `@PathParam("id") long id` | 路径模板 |
| `@QueryParam("page") int page` | 查询字符串 |
| `@HeaderParam("X-Token") String token` | 请求头 |
| `@FormParam` / 表单字段 | multipart 或表单 |
| `@UploadFile("file") UploadedFile` | 上传文件（见 [文件上传](/zh/guide/web/upload)） |
| `Context` / `Request` / `Response` | 当前请求的视图（见 [Context/Request/Response](/zh/guide/web/request-response)） |
| 无注解的自定义类型 | JSON 请求体反序列化（受 `web.serialization` 影响） |
| 基本类型与字符串 | 通过 `ConversionService` 转换 |

参数解析完成后、`ArgumentValidator` 链（含 JSR-303）会先执行，全部通过才调用控制器方法。详见 [参数校验](/zh/guide/extensions/validator)。

## 返回值处理

`ResponseWriter.writeBody(...)` 统一分派：

| 返回值 | 行为 |
| --- | --- |
| `RawBody` | 原始字节，含 `Content-Type` / `Content-Disposition` |
| `StreamBody` | 通过 `ChunkedWriteHandler` 流式写出 |
| `void` / `null` | 空响应体 |
| 其他对象 | Jackson 序列化为 JSON |

显式设置 `response.body(...)` 会**覆盖**方法返回值；`response.status(int)`、`response.header(name, value)`、`response.redirect(location)` 同样在写出前生效。

```java
@GET @Path("/meta")
public void meta(Context ctx, Request request, Response response) {
    response.status(201);
    response.header("X-Tenon-Path", request.path());
    response.body(Collections.singletonMap("method", request.method()));
}
```

## 模型与视图

`ModelAndView` 位于 `org.tenonframework.web.view`，用于承载模型数据与视图名。当前框架**未内置模板引擎**：默认响应路径是 JSON / 字节 / 流，需要渲染 HTML 时返回 `RawBody.text(...)` 或接入自己的模板实现。

## 一个完整例子

```java
@Controller
@Path("/api/orders")
public class OrderController {

    @Inject private OrderService orderService;

    @GET @Path("/{id}")
    public Order find(@PathParam("id") long id, Context context) {
        context.response().header("X-Request-Id", context.request().pathParam("id"));
        return orderService.find(id);
    }

    @POST
    public Order create(@Valid OrderForm form) {
        return orderService.create(form);
    }
}
```

```bash
curl -i http://localhost:8080/api/orders/7
curl -i -H 'Content-Type: application/json' \
     -d '{"amount":12.5}' http://localhost:8080/api/orders
```

## 常见坑

| 现象 | 原因 |
| --- | --- |
| 404 | 控制器不在扫描包内；用了 `javax.ws.rs.*`；类级/方法级 `@Path` 拼接多写了 `/` |
| JSON 请求体绑定为 null | 未带 `Content-Type: application/json`；或字段名与 JSON 键不一致 |
| 路径参数转换失败 | 目标类型无法由 `ConversionService` 转换 |
| HEAD 返回了 body | 框架保证 HEAD 只写头；自定义 `RequestFilter` 需自行遵守该语义 |

## 下一步

- [Context / Request / Response](/zh/guide/web/request-response)
- [文件上传](/zh/guide/web/upload) / [文件下载](/zh/guide/web/download)
- [JSON 序列化](/zh/guide/web/serialization)
