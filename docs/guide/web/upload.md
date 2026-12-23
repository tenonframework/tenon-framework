# File upload

## Configuration

`web.multipart` is carried by `MultipartConfig`:

```yaml
web:
  multipart:
    enabled: true
    max-file-size: 1MB          # single file limit, default 1MB
    max-request-size: 10MB      # whole request limit, default 10MB
    file-size-threshold: 0      # disk threshold, 0 means all files go to disk, default 0
    location: /tmp/tenon-upload # temp directory, default /tmp/tenon-upload
```

| Key | Default | Description |
| --- | --- | --- |
| `enabled` | `true` | Whether multipart is processed |
| `max-file-size` | `1MB` | Exceeding it throws `MultipartException` |
| `max-request-size` | `10MB` | Enforced jointly by `HttpObjectAggregator` and the parser |
| `file-size-threshold` | `0` | Files at or above this size go to a temp file; 0 means all |
| `location` | `/tmp/tenon-upload` | Temp file directory |

Size values accept readable units like `1MB` / `10 MB` (`SizeUtils.parseSize`).

::: tip Memory risk
The aggregated `FullHttpRequest` is already in memory and `max-request-size` is a hard limit; `file-size-threshold: 0` writes parsed files straight to disk instead of reading each one fully into the heap. `UploadedFile.bytes()` loads the entire content into memory, so use it only for small files.
:::

## Two ways to get files

### 1. Argument binding with `@UploadFile`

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

### 2. Through the Request API

```java
@POST @Path("/uploads")
public Object uploads(Request request) {
    Map<String, Object> info = new LinkedHashMap<>();
    info.put("multipart", request.isMultipart());
    info.put("fields", request.formFields());
    for (UploadedFile file : request.files("documents")) {
        // handle each file
    }
    return info;
}
```

| `Request` method | Description |
| --- | --- |
| `isMultipart()` | Whether it is `multipart/form-data` |
| `formFields()` / `formField(name)` | Form fields |
| `files()` | All uploaded files |
| `files(name)` | Files for the given field (never null) |
| `file(name)` | First file for the given field |

## UploadedFile API

```java
public interface UploadedFile {
    String name();                       // form field name
    String originalName();               // original client filename
    String contentType();                // client-declared type
    long size();
    default boolean isEmpty();           // size() == 0
    byte[] bytes() throws IOException;   // read everything into memory
    InputStream inputStream() throws IOException;  // caller must close
    void transferTo(File destination) throws IOException;
    void delete();                       // delete the temp file on disk
}
```

Recommended usage:

```java
if (file != null && !file.isEmpty()) {
    file.transferTo(new File("/data/uploads/" + sanitize(file.originalName())));
}
```

::: warning Security note
`originalName()` comes from the client; never concatenate it directly into a filesystem path or a response header — apply whitelisting / normalization. The framework cleans up temp files at request end (`request.cleanup()`); if you already called `transferTo`, no extra `delete()` is needed.
:::

## Error handling

Size violations and parse failures throw `MultipartException` (`org.tenonframework.web.multipart`), which `HttpHandler` turns into the appropriate error response.

## Next steps

- [File download](/guide/web/download)
- [Context / Request / Response](/guide/web/request-response)
- [Configuration keys](/reference/config)
