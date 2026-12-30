# example-swagger

Tenon 的 [OpenAPI 3.1](https://spec.openapis.org/oas/v3.1.0) 示例工程，演示 `tenon-doc-swagger`
如何把 JAX-RS 路由与标准 Swagger 注解生成为实时的 `/v3/api-docs` 文档，并覆盖
`doc.swagger.*` 配置、模型 schema 与路径过滤；同时通过 `tenon-doc-swagger-ui` 在 `/swagger-ui/`
内嵌 Swagger UI，支持在线 **Try it out** 接口调试。

## 环境要求

- 运行时 Java 17+（编译基线 `--release 17`）；Java 25 额外启用虚拟线程与 `ThreadValue` 的
  `ScopedValue` 后端。
- Maven 3.8+ 用于构建。

## 目录结构

```text
src/main/java/com/example/swagger/
  Main.java                       App.start(Main.class, args)
  OpenApiMetadata.java            @OpenAPIDefinition（externalDocs、tags）
  controller/BookController.java  @Tag、@Operation、@Parameter、@RequestBody、@ApiResponses
  controller/InternalController.java  被 doc.swagger.exclude-paths 排除的接口
  model/Book.java                 @Schema 约束、嵌套 Author、枚举、隐藏字段
  model/Author.java               嵌套 POJO -> components.schemas
  model/BookPage.java             分页响应，引用 Book
  model/BookStatus.java           枚举 schema
  model/ApiError.java             错误响应 schema
src/main/resources/
  config.yml                      doc.swagger.* + doc.swagger-ui.* + web.static + logging
  static/index.html               零外部依赖的本地 OpenAPI 浏览页
```

## 运行

在仓库根目录执行：

```bash
mvn clean package
java -jar examples/example-swagger/target/example-swagger-1.1.0.jar
# 可选：覆盖端口或切换文档格式
java -jar examples/example-swagger/target/example-swagger-1.1.0.jar --app.port=9090
java -jar examples/example-swagger/target/example-swagger-1.1.0.jar --doc.swagger.format=yaml
```

也可以直接在 IDE 中运行 `com.example.swagger.Main`。可执行 jar 由 `tenon-maven-plugin`
（`repackage`）生成，依赖 jar 原样嵌套，来自 `tenon-app`、`tenon-web-static` 与
`tenon-doc-swagger` 的 `TenonModuleProvider` SPI 描述文件各自保留。同时在
`target/tenon-layers/` 生成 Docker 分层目录与 Dockerfile。

## 体验

```bash
curl -i http://localhost:8086/v3/api-docs
curl -i http://localhost:8086/swagger-ui/
curl -i http://localhost:8086/index.html
```

打开 <http://localhost:8086/swagger-ui/> 即可使用内嵌 Swagger UI（静态资源来自 WebJar，离线可用，无需 CDN），通过 **Try it out** 直接调试图书接口。<http://localhost:8086/index.html> 是本地轻量浏览页，展示接口列表与原始 OpenAPI JSON；`/v3/api-docs` 也可导入 Swagger UI 或 Redoc。

接口调用示例：

```bash
curl 'http://localhost:8086/api/books?page=0&size=10' -H 'X-Request-Id: req-001'
curl http://localhost:8086/api/books/101
curl -X POST http://localhost:8086/api/books -H 'Content-Type: application/json' \
  -d '{"title":"A New Title","isbn":"978-0-00-000000-0","status":"AVAILABLE",
       "author":{"id":7,"name":"Grace Hopper","country":"US"},"tags":["computing"]}'
curl -X POST http://localhost:8086/api/books/101/cover -F 'file=@README.md'
curl http://localhost:8086/api/internal/health
```

## 演示要点

| 能力 | 位置 |
| --- | --- |
| SPI 自动装配 | 引入 `tenon-doc-swagger` 后由 `SwaggerModuleProvider` 注册 `SwaggerDocsFilter` |
| 文档元信息 | `config.yml` 的 `doc.swagger.*` 与 `OpenApiMetadata.java` 的 `@OpenAPIDefinition`（显式配置优先） |
| OpenAPI 3.1 特性 | `openapi: 3.1.0`、`jsonSchemaDialect`（`https://spec.openapis.org/oas/3.1/dialect/base`）、`info.summary`、SPDX `license.identifier` |
| 标签与操作 | `@Tag`、`@Operation`（`summary`、`description`、`operationId`、`deprecated`、`hidden`） |
| 参数位置 | `@PathParam`、`@QueryParam`、`@HeaderParam`、`@CookieParam` 及操作级 `@Parameter` |
| 请求体 | 隐式 JSON POJO 绑定与显式 `@RequestBody` / `@Content` |
| 文件上传 | `@UploadFile` → `multipart/form-data`（`format: binary`） |
| 响应定义 | 返回类型生成 `200` schema，`@ApiResponse` / `@ApiResponses` 引用 `ApiError` |
| 模型 schema | `@Schema` 约束、嵌套对象、枚举、集合、`readOnly`、`hidden`、`components.schemas` 中的 `$ref` |
| 路径过滤 | `include-paths: ["/api/**"]` 与 `exclude-paths: ["/api/internal/**"]` |
| 安全声明 | `security` + `security-schemes`（`bearerAuth`），仅用于文档展示，不做实际鉴权 |
| 格式切换 | `doc.swagger.format: json` 或 `yaml`，可用 `--doc.swagger.format=yaml` 覆盖 |
| 在线接口调试 | 引入 `tenon-doc-swagger-ui` 后在 `/swagger-ui/` 提供内嵌 Swagger UI；`doc.swagger-ui.*` 可配路径、标题、缓存与 UI 选项，`swagger-initializer.js` 按 `doc.swagger.path` 动态生成 |

`GET /api/internal/health` 运行时仍可访问，但因 `exclude-paths` 不出现在 `/v3/api-docs`；
`DELETE /api/books/{id}` 通过 `@Operation(hidden = true)` 隐藏；`Book.internalNote` 字段通过
`@Schema(hidden = true)` 隐藏。

## 相关文档

- [OpenAPI 3.1 接口文档](../../docs/zh/guide/extensions/swagger.md)
- [内嵌 Swagger UI](../../docs/zh/guide/extensions/swagger-ui.md)
- [配置参考手册](../../docs/zh/reference/config.md)
