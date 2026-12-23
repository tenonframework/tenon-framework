# 文件下载

控制器可以返回原始字节或流式响应体，而不必走 JSON。相关类型位于 `org.tenonframework.web.adapt`。

## RawBody（内存字节）

| 方法 | 说明 |
| --- | --- |
| `new RawBody(byte[], contentType)` | 指定内容类型 |
| `new RawBody(byte[], contentType, filename)` | 追加下载文件名 |
| `static download(byte[], filename)` | 类型由文件名推断 |
| `static download(byte[], contentType, filename)` | 全部显式指定 |
| `static utf8(String text, contentType)` | UTF-8 文本 |
| `static text(String text, contentType, Charset)` | 指定字符集文本 |
| `content()` / `contentType()` / `filename()` | 元数据读取 |

```java
@GET @Path("/report")
public RawBody report() throws Exception {
    return RawBody.download(Files.readAllBytes(path), "报告 2026.pdf");
}
```

## StreamBody（流式）

| 方法 | 说明 |
| --- | --- |
| `static of(Path path)` | 从路径流式读取，类型由扩展名推断 |
| `static of(Path path, String filename)` | 指定下载文件名 |
| `static of(Path path, String contentType, String filename)` | 全部显式指定 |
| `static of(InputStream, String contentType)` | 从输入流读取（分块传输） |
| `static of(InputStream, String contentType, String filename)` | 同上 + 文件名 |
| `open()` / `contentType()` / `filename()` / `contentLength()` | 元数据 |

```java
@GET @Path("/export")
public StreamBody export() {
    return StreamBody.of(path, "export.bin");
}
```

底层用 Netty 的 `ChunkedWriteHandler`（`TenonServer` 已加入 pipeline），大文件不会整体进堆。

| 来源 | 传输方式 |
| --- | --- |
| `Path` | 已知大小，带 `Content-Length` |
| `InputStream` | chunked transfer encoding |

## 文件名与响应头

- 设置了 `filename` 会生成 `Content-Disposition: attachment`，同时带 ASCII `filename` 回退与 **RFC 5987** 的 `filename*`（UTF-8 百分号编码），中文文件名不会乱码。
- 未设置文件名时字节以内联方式返回。
- `Content-Type` 由 `MimeTypes.guess(path)` 按扩展名推断，兜底 `application/octet-stream`。
- 通过 `Response.header(...)` 显式设置的 `Content-Type` / `Content-Disposition` **优先级最高**；`writeJson` 也不再覆盖调用方设置的 `Content-Type`。

```java
@GET @Path("/csv")
public RawBody csv() {
    byte[] bytes = ("\uFEFF" + "id,name\n1,Ada\n").getBytes(UTF_8);
    return RawBody.download(bytes, "text/csv; charset=UTF-8", "用户列表.csv");
}
```

::: tip 实用工具
`ContentDisposition.attachment(filename)` / `format(type, filename)` 可单独生成头值；`MimeTypes.guess(path)` 可单独做类型推断。
:::

## 显式 Response.body

```java
@GET @Path("/dynamic")
public void dynamic(Response response) {
    response.body(RawBody.download(bytes, "application/pdf", "manual.pdf"));
}
```

显式 body 覆盖方法返回值。

## HEAD 请求

- 没有显式 `@HEAD` 路由时，回落到匹配的 `GET` 路由。
- 只写响应头（含 `Content-Length`、`Content-Disposition`），不写 body。
- 流式 HEAD 返回空的 `FullHttpResponse`，避免客户端因等待不存在的 body 而复用连接超时。

## 完整示例：CSV 导出

来自 `example-mvc` 的 `UserController`：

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
            text = "'" + text;                 // 防 CSV 公式注入
        }
    }
    return "\"" + text.replace("\"", "\"\"") + "\"";
}
```

::: warning 尚未支持
Range 请求、`ETag`、`Last-Modified` 目前未实现。超大文件建议用 `StreamBody.of(Path)`，而不是 `RawBody`。
:::

## 下一步

- [文件上传](/zh/guide/web/upload)
- [JSON 序列化](/zh/guide/web/serialization)
- [核心 API 速查](/zh/reference/api)
