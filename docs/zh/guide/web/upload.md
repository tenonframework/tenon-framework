# 文件上传

## 配置

`web.multipart` 由 `MultipartConfig` 承载：

```yaml
web:
  multipart:
    enabled: true
    max-file-size: 1MB          # 单文件上限，默认 1MB
    max-request-size: 10MB      # 整个请求上限，默认 10MB
    file-size-threshold: 0      # 落盘阈值，0 表示全部落盘，默认 0
    location: /tmp/tenon-upload # 临时目录，默认 /tmp/tenon-upload
```

| 键 | 默认值 | 说明 |
| --- | --- | --- |
| `enabled` | `true` | 是否处理 multipart |
| `max-file-size` | `1MB` | 超限抛 `MultipartException` |
| `max-request-size` | `10MB` | 由 `HttpObjectAggregator` 与解析器共同约束 |
| `file-size-threshold` | `0` | 大于等于该大小的文件落临时文件；0 即全部落盘 |
| `location` | `/tmp/tenon-upload` | 临时文件目录 |

大小值支持 `1MB` / `10 MB` 这类可读单位（`SizeUtils.parseSize`）。

::: tip 内存风险
聚合后的 `FullHttpRequest` 已经在内存中，且 `max-request-size` 是硬上限；`file-size-threshold: 0` 让解析出的文件直接落盘，避免再把每个文件整份读进堆。`UploadedFile.bytes()` 会把内容整体载入内存，只应对小文件使用。
:::

## 两种取文件方式

### 1. 参数绑定 `@UploadFile`

```java
@POST @Path("/upload")
public Object upload(@UploadFile("file") UploadedFile file, Request request) {
    Map<String, Object> info = new LinkedHashMap<>();
    info.put("bound", file != null);
    info.put("formField", request.formField("note"));
    if (file != null) {
        info.put("originalName", file.originalName());
        info.put("contentType", file.contentType());
        info.put("size", file.size());
        try (InputStream in = file.inputStream()) {
            info.put("content", new String(in.readAllBytes(), UTF_8));
        }
    }
    return info;
}
```

### 2. 通过 Request API

```java
@POST @Path("/uploads")
public Object uploads(Request request) {
    Map<String, Object> info = new LinkedHashMap<>();
    info.put("multipart", request.isMultipart());
    info.put("fields", request.formFields());
    for (UploadedFile file : request.files("documents")) {
        // 处理每个文件
    }
    return info;
}
```

| `Request` 方法 | 说明 |
| --- | --- |
| `isMultipart()` | 是否 `multipart/form-data` |
| `formFields()` / `formField(name)` | 表单字段 |
| `files()` | 全部上传文件 |
| `files(name)` | 指定字段的文件列表（非 null） |
| `file(name)` | 指定字段的第一个文件 |

## UploadedFile API

```java
public interface UploadedFile {
    String name();                       // 表单字段名
    String originalName();               // 客户端原始文件名
    String contentType();                // 客户端声明的类型
    long size();
    default boolean isEmpty();           // size() == 0
    byte[] bytes() throws IOException;   // 整体读入内存
    InputStream inputStream() throws IOException;  // 调用方需关闭
    void transferTo(File destination) throws IOException;
    void delete();                       // 删除落盘的临时文件
}
```

推荐用法：

```java
if (file != null && !file.isEmpty()) {
    file.transferTo(new File("/data/uploads/" + sanitize(file.originalName())));
}
```

::: warning 安全提示
`originalName()` 来自客户端，不能直接拼进文件系统路径或出现在响应头里；应做白名单/规范化处理。请求结束时框架会清理临时文件（`request.cleanup()`），业务若已 `transferTo` 则无需再 `delete()`。
:::

## 错误处理

大小超限、解析失败会抛 `MultipartException`（`org.tenonframework.web.multipart`），最终由 `HttpHandler` 转成相应错误响应。

## 下一步

- [文件下载](/zh/guide/web/download)
- [Context / Request / Response](/zh/guide/web/request-response)
- [配置项速查](/zh/reference/config)
