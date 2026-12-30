# OpenAPI 3.1 接口文档（Swagger）

`tenon-doc-swagger` 基于 Tenon 已注册的 JAX-RS 路由与 Swagger 注解生成 [OpenAPI 3.1.0](https://spec.openapis.org/oas/v3.1.0) 文档，遵循 [swagger-core 2.x / OpenAPI 3.1](https://github.com/swagger-api/swagger-core/wiki/Swagger-2.X---OpenAPI-3.1) 约定（通过 OpenAPI 3.1 基础 dialect 使用 JSON Schema 2020-12、`jsonSchemaDialect`、3.1 的 `info.summary` 与 `license.identifier`）。

## 启用

加入依赖后，`SwaggerModuleProvider` SPI 会装配文档过滤器，但端点**默认关闭**，需在 `config.yml` 中显式开启：

```xml
<dependency>
    <groupId>org.tenonframework</groupId>
    <artifactId>tenon-doc-swagger</artifactId>
</dependency>
```

```yaml
doc:
  swagger:
    enabled: true
```

开启后，在 `GET /v3/api-docs` 提供 `application/vnd.oai.openapi+json;version=3.1.0` 格式的文档。文档在首次访问时生成一次并缓存。

## 配置（`doc.swagger.*`）

```yaml
doc:
  swagger:
    enabled: true
    path: /v3/api-docs
    format: json            # json | yaml
    pretty: true
    title: Tenon Demo API   # 默认 "${app.name} API"
    summary: Demo API       # OpenAPI 3.1 info.summary
    version: 1.0.0
    description: 接口说明
    terms-of-service: https://example.com/terms
    contact:
      name: Tenon Team
      url: https://example.com
      email: dev@example.com
    license:
      name: Apache-2.0
      identifier: Apache-2.0
    servers:
      - https://api.example.com
    include-paths:
      - /api/**
    exclude-paths:
      - /api/internal/**
    tags:
      users: 用户管理
    security:
      - bearerAuth
    security-schemes:
      bearerAuth:
        type: http
        scheme: bearer
        bearer-format: JWT
        description: JWT 访问令牌
```

| 配置项 | 默认值 | 说明 |
| --- | --- | --- |
| `doc.swagger.enabled` | `false` | 显式开启开关：是否启用文档生成（需 `enabled: true` 才提供端点） |
| `doc.swagger.path` | `/v3/api-docs` | 文档端点路径（GET） |
| `doc.swagger.format` | `json` | `json` 或 `yaml`（也接受 `yml`） |
| `doc.swagger.pretty` | `true` | 是否格式化输出 |
| `doc.swagger.title` | `${app.name} API` | `info.title` |
| `doc.swagger.summary` | — | `info.summary`（OpenAPI 3.1） |
| `doc.swagger.version` | `1.0.0` | `info.version` |
| `doc.swagger.description` | — | `info.description` |
| `doc.swagger.terms-of-service` | — | `info.termsOfService` |
| `doc.swagger.contact.{name,url,email}` | — | `info.contact` |
| `doc.swagger.license.{name,url,identifier}` | — | `info.license`（`identifier` 为 3.1 的 SPDX 标识） |
| `doc.swagger.servers` | — | 服务器地址列表 |
| `doc.swagger.include-paths` / `exclude-paths` | — | 对纳入文档路由做 Ant 风格过滤 |
| `doc.swagger.tags` | — | 标签名到描述的映射 |
| `doc.swagger.security` | — | 全局安全要求的方案名 |
| `doc.swagger.security-schemes` | — | 可复用的 `components.securitySchemes` 定义 |

所有标量叶子节点都支持占位符（`${key}`、`${key:default}`）以及外部覆盖（系统属性、环境变量、命令行参数、`@TenonTest(properties = ...)`），使用点分配置路径；键名同时支持 kebab-case 与 camelCase。容器中声明的 `@Bean SwaggerConfiguration` 优先于 `config.yml`。

## 注解支持

标准 Swagger 注解（`io.swagger.v3.oas.annotations.*`）与 JAX-RS 注解协同工作：

| 注解 | 作用 |
| --- | --- |
| `@OpenAPIDefinition` | 在对应配置项未显式设置时提供 `info`、`servers`、`tags`、`security`、`externalDocs` |
| `@Tag` | 控制器级标签名与描述（默认取控制器类名去掉 `Controller` 后缀） |
| `@Operation` | `summary`、`description`、`operationId`、`tags`、`deprecated`、`hidden`、`responses`、`requestBody`、`parameters`、`security`、`servers` |
| `@Parameter` | 覆盖参数名、描述、必填、示例、废弃、schema；`hidden` 可隐藏参数 |
| `@RequestBody` / `@Content` | 描述请求体媒体类型与 schema |
| `@ApiResponse` / `@ApiResponses` | 按状态码补充或替换响应定义 |
| `@Schema` | 类/字段/参数/返回值的 schema：`name`、`description`、`example`、`defaultValue`、`allowableValues`、`required`、`nullable`、读写模式、数值与字符串约束 |

- 类与方法上的 `@Path` 拼接为 OpenAPI 路径（`{id}` 占位符原样保留）。
- `@PathParam`、`@QueryParam`、`@HeaderParam`、`@CookieParam` 决定参数位置 `in`；路径参数强制 `required: true`。
- `Context`、`Request`、`Response` 参数会被忽略。
- 未标注的非框架参数作为 `application/json` `requestBody`；`@UploadFile` 参数生成 `multipart/form-data` 请求体（`format: binary`）。
- 返回值生成 `200` 响应 schema；`RawBody`、`StreamBody`、`byte[]`、`InputStream` 映射为 `application/octet-stream`（`format: binary`）。
- 请求/响应涉及的 Java POJO 自动注册到 `components.schemas`，支持嵌套与递归类型。

```java
@Tag(name = "users", description = "用户管理")
@Path("/users")
public class UserController {

    @GET
    @Path("/{id}")
    @Operation(summary = "按 ID 查询用户",
            responses = @ApiResponse(responseCode = "404", description = "不存在"))
    public User get(@PathParam("id") long id, Context context) {
        return ...;
    }

    @POST
    @Operation(summary = "创建用户")
    public User save(User user) {
        return ...;
    }
}
```

## 获取文档

```bash
curl -i http://localhost:8080/v3/api-docs
# 配置 doc.swagger.format: yaml 后，同一地址返回 YAML
```

生成的 JSON 可直接导入 Swagger UI、Redoc 或其他兼容 OpenAPI 3.1 的工具。

## 示例工程

完整可运行示例见 [examples/example-swagger](https://github.com/tenonframework/tenon-framework/blob/main/examples/example-swagger/README-zh.md)，演示 `doc.swagger.*` 配置、Swagger 注解、模型 schema、路径过滤与本地浏览页。如需 **Try it out** 在线调试，可引入 `tenon-doc-swagger-ui`，详见 [内嵌 Swagger UI](/zh/guide/extensions/swagger-ui)。
