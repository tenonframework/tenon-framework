# Context / Request / Response

框架把一次 HTTP 交换抽象成三个接口。它们是**同一个交换的视图**，可以作为控制器方法参数直接注入，也可以在请求线程上通过 `Context.current()` 获取。

```java
public interface Context {
    Request request();
    Response response();
    static Context current();   // 无活动上下文时抛 IllegalStateException
}
```

```java
@GET @Path("/{id}")
public User get(@PathParam("id") long id, Context ctx, Request request, Response response) {
    Context ctx2 = Context.current();          // ctx == ctx2
    assert request == ctx.request();           // 同一交换
    assert response == ctx.response();
    return userService.find(id);
}
```

## Request（只读）

| 分类 | 方法 |
| --- | --- |
| 基础信息 | `method()`, `path()`, `uri()`, `protocol()`, `contentType()` |
| 客户端地址 | `remoteAddress()`, `realIp()` |
| 快捷判断 | `isGet()`, `isPost()` |
| 查询参数 | `query(name)`, `queryParams()` |
| 请求头 | `header(name)`, `headers()` |
| Cookie | `cookies()` |
| 路径参数 | `pathParam(name)` |
| 请求体 | `body()`, `stream()` |
| multipart | `isMultipart()`, `formFields()`, `formField(name)`, `files()`, `files(name)`, `file(name)` |
| 属性 | `attribute(name)`, `setAttribute(name, value)` |

### realIp

`realIp()` 依次从 `X-Forwarded-For`、`X-Real-IP` 等代理头解析客户端真实 IP，取不到时回落到 socket 地址。反向代理场景下日志与限流应优先用它，而不是 `remoteAddress()`。

### stream()

```java
@POST @Path("/stream")
public Object stream(Request request) throws IOException {
    byte[] first;
    try (InputStream in = request.stream()) { first = in.readAllBytes(); }
    byte[] second;
    try (InputStream in = request.stream()) { second = in.readAllBytes(); }
    // 每次调用返回新流，请求体可重复读
    return Map.of("length", first.length, "repeatable", Arrays.equals(first, second));
}
```

### 请求属性

`setAttribute` 存放请求级属性，过滤器、拦截器、控制器之间共享。i18n 模块把解析出的 Locale 存在这里；`example-mvc` 的 `InterceptorTrace` 也用它记录拦截器执行顺序。

::: tip
过滤器设置的属性会在**同一交换的所有请求视图**间共享，不需要额外透传。
:::

### multipart 访问器

```java
request.isMultipart();
request.formField("note");
request.files("documents");   // 指定字段的全部文件
request.file("avatar");       // 第一个文件
```

详见 [文件上传](/zh/guide/web/upload)。

## Response（可变）

| 方法 | 说明 |
| --- | --- |
| `status()` / `status(int)` | 读写状态码 |
| `header(name)` / `header(name, value)` / `headers()` | 响应头 |
| `body(Object)` / `body()` / `hasBody()` | 显式响应体，覆盖返回值 |
| `redirect(String)` | 配置重定向 |

```java
@GET @Path("/meta")
public void meta(Context ctx, Request request, Response response) {
    request.setAttribute("visited", Boolean.TRUE);
    response.status(201);
    response.header("X-Tenon-Path", request.path());
    response.body(Collections.singletonMap("method", request.method()));
}
```

显式设置的 `Content-Type` / `Content-Disposition` **优先级最高**：下载模块与 `writeJson` 都不会覆盖调用方已设置的 `Content-Type`。

## 典型用法

### 读取代理头与设置响应头

```java
@GET @Path("/http")
public Object http(Request request) {
    Map<String, Object> info = new LinkedHashMap<>();
    info.put("method", request.method());
    info.put("path", request.path());
    info.put("uri", request.uri());
    info.put("protocol", request.protocol());
    info.put("remoteAddress", request.remoteAddress());
    info.put("realIp", request.realIp());
    info.put("cookies", request.cookies());
    return info;
}
```

### 拦截器中读取与改写

```java
@Override
public boolean beforeHandle(Context context, Route route) {
    if (context.request().header("X-Auth-Token") == null) {
        context.response().status(401);
        context.response().body(Map.of("error", "unauthorized"));
        return false;                       // 短路
    }
    return true;
}
```

### 在非控制器代码中获取上下文

```java
public class AuditHook {
    public void record(String action) {
        Context ctx = Context.current();    // 需在请求线程/结构化作用域内
        LOG.info(action + " on " + ctx.request().path());
    }
}
```

::: warning
`Context.current()` 依赖 `WebContextHolder`（基于 `ThreadValue`）。在容器工作线程之外、或请求已结束的异步任务里调用会抛 `IllegalStateException`；需要跨线程传递时把值显式取出再传入。
:::

## 下一步

- [过滤器、拦截器与路径匹配](/zh/guide/web/filter-interceptor)
- [文件上传](/zh/guide/web/upload)
- [文件下载](/zh/guide/web/download)
