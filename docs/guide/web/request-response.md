# Context / Request / Response

The framework abstracts one HTTP exchange into three interfaces. They are **views of the same exchange**, injectable directly as controller method parameters, and reachable on the request thread via `Context.current()`.

```java
public interface Context {
    Request request();
    Response response();
    static Context current();   // throws IllegalStateException when no context is active
}
```

```java
@GET @Path("/{id}")
public User get(@PathParam("id") long id, Context ctx, Request request, Response response) {
    Context ctx2 = Context.current();          // ctx == ctx2
    assert request == ctx.request();           // same exchange
    assert response == ctx.response();
    return userService.find(id);
}
```

## Request (read-only)

| Category | Methods |
| --- | --- |
| Basic info | `method()`, `path()`, `uri()`, `protocol()`, `contentType()` |
| Client address | `remoteAddress()`, `realIp()` |
| Shortcuts | `isGet()`, `isPost()` |
| Query parameters | `query(name)`, `queryParams()` |
| Headers | `header(name)`, `headers()` |
| Cookies | `cookies()` |
| Path parameters | `pathParam(name)` |
| Body | `body()`, `stream()` |
| Multipart | `isMultipart()`, `formFields()`, `formField(name)`, `files()`, `files(name)`, `file(name)` |
| Attributes | `attribute(name)`, `setAttribute(name, value)` |

### realIp

`realIp()` resolves the client's real IP from proxy headers such as `X-Forwarded-For` and `X-Real-IP`, falling back to the socket address. Behind a reverse proxy, logging and rate limiting should prefer it over `remoteAddress()`.

### stream()

```java
@POST @Path("/stream")
public Object stream(Request request) throws IOException {
    byte[] first;
    try (InputStream in = request.stream()) { first = in.readAllBytes(); }
    byte[] second;
    try (InputStream in = request.stream()) { second = in.readAllBytes(); }
    // Each call returns a new stream, so the body is repeatable
    return Map.of("length", first.length, "repeatable", Arrays.equals(first, second));
}
```

### Request attributes

`setAttribute` stores request-level attributes shared between filters, interceptors and controllers. The i18n module stores the resolved Locale here; `InterceptorTrace` in `example-mvc` uses it to record interceptor order.

::: tip
Attributes set by filters are shared across **all request views of the same exchange**; no extra propagation is needed.
:::

### Multipart accessors

```java
request.isMultipart();
request.formField("note");
request.files("documents");   // all files for the given field
request.file("avatar");       // first file
```

See [File upload](/guide/web/upload).

## Response (mutable)

| Method | Description |
| --- | --- |
| `status()` / `status(int)` | Read / write the status code |
| `header(name)` / `header(name, value)` / `headers()` | Response headers |
| `body(Object)` / `body()` / `hasBody()` | Explicit body, overrides the return value |
| `redirect(String)` | Configure a redirect |

```java
@GET @Path("/meta")
public void meta(Context ctx, Request request, Response response) {
    request.setAttribute("visited", Boolean.TRUE);
    response.status(201);
    response.header("X-Tenon-Path", request.path());
    response.body(Collections.singletonMap("method", request.method()));
}
```

An explicitly set `Content-Type` / `Content-Disposition` has the **highest priority**: neither the download module nor `writeJson` overrides a `Content-Type` set by the caller.

## Typical usage

### Reading proxy headers and setting response headers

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

### Reading and rewriting in an interceptor

```java
@Override
public boolean beforeHandle(Context context, Route route) {
    if (context.request().header("X-Auth-Token") == null) {
        context.response().status(401);
        context.response().body(Map.of("error", "unauthorized"));
        return false;                       // short-circuit
    }
    return true;
}
```

### Getting the context outside controllers

```java
public class AuditHook {
    public void record(String action) {
        Context ctx = Context.current();    // must be on the request thread / structured scope
        LOG.info(action + " on " + ctx.request().path());
    }
}
```

::: warning
`Context.current()` depends on `WebContextHolder` (backed by `ThreadValue`). Calling it off the container worker thread, or in an async task after the request ended, throws `IllegalStateException`; extract the value explicitly and pass it in when crossing threads.
:::

## Next steps

- [Filters, interceptors and path matching](/guide/web/filter-interceptor)
- [File upload](/guide/web/upload)
- [File download](/guide/web/download)
