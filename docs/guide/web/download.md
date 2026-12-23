# File download

Controllers can return raw bytes or a streaming body instead of JSON. The related types live in `org.tenonframework.web.adapt`.

## RawBody (in-memory bytes)

| Method | Description |
| --- | --- |
| `new RawBody(byte[], contentType)` | Specify the content type |
| `new RawBody(byte[], contentType, filename)` | Also set the download filename |
| `static download(byte[], filename)` | Type inferred from the filename |
| `static download(byte[], contentType, filename)` | All specified explicitly |
| `static utf8(String text, contentType)` | UTF-8 text |
| `static text(String text, contentType, Charset)` | Text with a given charset |
| `content()` / `contentType()` / `filename()` | Metadata accessors |

```java
@GET @Path("/report")
public RawBody report() throws Exception {
    return RawBody.download(Files.readAllBytes(path), "报告 2026.pdf");
}
```

## StreamBody (streaming)

| Method | Description |
| --- | --- |
| `static of(Path path)` | Stream from a path, type inferred from extension |
| `static of(Path path, String filename)` | Set the download filename |
| `static of(Path path, String contentType, String filename)` | All specified explicitly |
| `static of(InputStream, String contentType)` | Read from an input stream (chunked transfer) |
| `static of(InputStream, String contentType, String filename)` | Same + filename |
| `open()` / `contentType()` / `filename()` / `contentLength()` | Metadata |

```java
@GET @Path("/export")
public StreamBody export() {
    return StreamBody.of(path, "export.bin");
}
```

Under the hood Netty's `ChunkedWriteHandler` is used (already added to the pipeline by `TenonServer`), so large files never enter the heap as a whole.

| Source | Transfer |
| --- | --- |
| `Path` | Known size, includes `Content-Length` |
| `InputStream` | chunked transfer encoding |

## Filenames and response headers

- Setting `filename` generates `Content-Disposition: attachment` with both an ASCII `filename` fallback and the **RFC 5987** `filename*` (UTF-8 percent-encoded), so non-ASCII filenames are not mangled.
- Without a filename, bytes are returned inline.
- `Content-Type` is inferred from the extension by `MimeTypes.guess(path)`, falling back to `application/octet-stream`.
- A `Content-Type` / `Content-Disposition` explicitly set via `Response.header(...)` has the **highest priority**; `writeJson` no longer overrides a caller-set `Content-Type` either.

```java
@GET @Path("/csv")
public RawBody csv() {
    byte[] bytes = ("\uFEFF" + "id,name\n1,Ada\n").getBytes(UTF_8);
    return RawBody.download(bytes, "text/csv; charset=UTF-8", "用户列表.csv");
}
```

::: tip Utilities
`ContentDisposition.attachment(filename)` / `format(type, filename)` generate header values on their own; `MimeTypes.guess(path)` does standalone type inference.
:::

## Explicit Response.body

```java
@GET @Path("/dynamic")
public void dynamic(Response response) {
    response.body(RawBody.download(bytes, "application/pdf", "manual.pdf"));
}
```

An explicit body overrides the method return value.

## HEAD requests

- With no explicit `@HEAD` route, matching falls back to the `GET` route.
- Only headers are written (including `Content-Length` and `Content-Disposition`), no body.
- A streaming HEAD returns an empty `FullHttpResponse`, preventing clients from timing out on connection reuse while waiting for a body that does not exist.

## Complete example: CSV export

From `UserController` in `example-mvc`:

```java
private static final String UTF8_BOM = "\uFEFF";
private static final String CSV_FILE_NAME = "用户列表.csv";

@GET @Path("/download")
public RawBody download() {
    List<User> users = userService.findAll();
    users.sort(Comparator.comparingLong(User::getId));
    StringBuilder csv = new StringBuilder(UTF8_BOM).append("id,name,email\n");
    for (User user : users) {
        csv.append(user.getId()).append(',')
           .append(csvCell(user.getName())).append(',')
           .append(csvCell(user.getEmail())).append('\n');
    }
    return RawBody.download(csv.toString().getBytes(UTF_8),
            "text/csv; charset=UTF-8", CSV_FILE_NAME);
}

private static String csvCell(String value) {
    String text = value == null ? "" : value;
    if (!text.isEmpty()) {
        char first = text.charAt(0);
        if (first == '=' || first == '+' || first == '-' || first == '@') {
            text = "'" + text;                 // prevent CSV formula injection
        }
    }
    return "\"" + text.replace("\"", "\"\"") + "\"";
}
```

::: warning Not yet supported
Range requests, `ETag` and `Last-Modified` are not implemented. For very large files prefer `StreamBody.of(Path)` over `RawBody`.
:::

## Next steps

- [File upload](/guide/web/upload)
- [JSON serialization](/guide/web/serialization)
- [Core API](/reference/api)
