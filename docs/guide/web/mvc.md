# MVC and routing

Tenon's web layer is a **Jakarta RESTful Web Services 4.0** style MVC on a pluggable HTTP server: routes are declared with `jakarta.ws.rs.*` annotations, matched efficiently by `RouteTrie`, and arguments are resolved uniformly by `ArgumentResolver`.

## Declaring controllers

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

| Annotation | Description |
| --- | --- |
| `@Controller` (`org.tenonframework.web.mark`) | Component + route source marker |
| `@Path` (`jakarta.ws.rs`) | Class-level prefix + method-level path |
| `@GET` / `@POST` / `@PUT` / `@DELETE` / `@PATCH` / `@HEAD` / `@OPTIONS` | HTTP method |
| `@PathParam` / `@QueryParam` / `@HeaderParam` / `@FormParam` | Argument sources |
| `@UploadFile("field")` (Tenon) | Bind an uploaded file |

::: warning Namespace
Use `jakarta.ws.rs.*`. `javax.ws.rs.*` is legacy JAX-RS and is not recognized by `ResourceScanner`.
:::

## Route matching

`ResourceScanner` scans `@Controller` classes, builds `Route` objects and registers them in `RouteTrie` (a prefix tree). The resulting `RouteMatch` holds the target method, the path template and extracted path parameters.

- Class-level `@Path` and method-level `@Path` are concatenated.
- `/{id}` template parameters are extracted by `RouteTrie` and readable via `request.pathParam("id")` or `@PathParam`.
- **HEAD requests** with no explicit `@HEAD` route fall back to the matching `GET` route, but only headers are written, no body.
- Exact paths take precedence over template paths (guaranteed by the trie structure).

## Argument binding

`ArgumentResolver` resolves arguments by type and annotation in order:

| Argument form | Source |
| --- | --- |
| `@PathParam("id") long id` | Path template |
| `@QueryParam("page") int page` | Query string |
| `@HeaderParam("X-Token") String token` | Request headers |
| `@FormParam` / form fields | Multipart or form data |
| `@UploadFile("file") UploadedFile` | Uploaded file (see [File upload](/guide/web/upload)) |
| `Context` / `Request` / `Response` | Views of the current request (see [Context/Request/Response](/guide/web/request-response)) |
| Unannotated custom type | JSON request body deserialization (affected by `web.serialization`) |
| Primitives and strings | Converted via `ConversionService` |

After argument resolution, the `ArgumentValidator` chain (including JSR-303) runs first; the controller method is only invoked when all pass. See [Validator](/guide/extensions/validator).

## Return value handling

`ResponseWriter.writeBody(...)` dispatches uniformly:

| Return value | Behavior |
| --- | --- |
| `RawBody` | Raw bytes with `Content-Type` / `Content-Disposition` |
| `StreamBody` | Streamed out through `ChunkedWriteHandler` |
| `void` / `null` | Empty response body |
| Any other object | Serialized to JSON by Jackson |

Explicitly setting `response.body(...)` **overrides** the method return value; `response.status(int)`, `response.header(name, value)` and `response.redirect(location)` also take effect before writing.

```java
@GET @Path("/meta")
public void meta(Context ctx, Request request, Response response) {
    response.status(201);
    response.header("X-Tenon-Path", request.path());
    response.body(Collections.singletonMap("method", request.method()));
}
```

## Model and view

`ModelAndView` lives in `org.tenonframework.web.view` and carries model data plus a view name. The framework currently has **no built-in template engine**: the default response paths are JSON / bytes / stream. To render HTML, return `RawBody.text(...)` or plug in your own template implementation.

## A complete example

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

## Common pitfalls

| Symptom | Cause |
| --- | --- |
| 404 | Controller outside the scan package; `javax.ws.rs.*` used; extra `/` when concatenating class/method `@Path` |
| JSON body binds to null | Missing `Content-Type: application/json`; or field names do not match JSON keys |
| Path parameter conversion fails | Target type cannot be converted by `ConversionService` |
| HEAD returns a body | The framework guarantees headers only for HEAD; a custom `RequestFilter` must honor that semantic itself |

## Next steps

- [Context / Request / Response](/guide/web/request-response)
- [File upload](/guide/web/upload) / [File download](/guide/web/download)
- [JSON serialization](/guide/web/serialization)
