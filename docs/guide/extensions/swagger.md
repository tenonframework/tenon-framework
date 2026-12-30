# OpenAPI 3.1 documentation (Swagger)

`tenon-doc-swagger` generates an [OpenAPI 3.1.0](https://spec.openapis.org/oas/v3.1.0) document from Tenon's registered JAX-RS routes and Swagger annotations, following the conventions of [swagger-core 2.x / OpenAPI 3.1](https://github.com/swagger-api/swagger-core/wiki/Swagger-2.X---OpenAPI-3.1) (JSON Schema 2020-12 via the OpenAPI 3.1 base dialect, `jsonSchemaDialect`, 3.1 `info.summary` and `license.identifier`).

## Setup

Add the module; the `SwaggerModuleProvider` SPI wires the documentation filter, but the endpoint is **disabled by default**. Opt in explicitly in `config.yml`:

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

Once enabled, the document is served at `GET /v3/api-docs` as `application/vnd.oai.openapi+json;version=3.1.0`. The document is generated once on first access and cached.

## Configuration (`doc.swagger.*`)

```yaml
doc:
  swagger:
    enabled: true
    path: /v3/api-docs
    format: json            # json | yaml
    pretty: true
    title: Tenon Demo API   # defaults to "${app.name} API"
    summary: Demo API       # OpenAPI 3.1 info.summary
    version: 1.0.0
    description: API description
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
      users: User management
    security:
      - bearerAuth
    security-schemes:
      bearerAuth:
        type: http
        scheme: bearer
        bearer-format: JWT
        description: JWT access token
```

| Key | Default | Description |
| --- | --- | --- |
| `doc.swagger.enabled` | `false` | Opt-in switch for generation (`enabled: true` to serve the endpoint) |
| `doc.swagger.path` | `/v3/api-docs` | Endpoint path (GET) |
| `doc.swagger.format` | `json` | `json` or `yaml` (`yml` also accepted) |
| `doc.swagger.pretty` | `true` | Pretty-print output |
| `doc.swagger.title` | `${app.name} API` | `info.title` |
| `doc.swagger.summary` | — | `info.summary` (OpenAPI 3.1) |
| `doc.swagger.version` | `1.0.0` | `info.version` |
| `doc.swagger.description` | — | `info.description` |
| `doc.swagger.terms-of-service` | — | `info.termsOfService` |
| `doc.swagger.contact.{name,url,email}` | — | `info.contact` |
| `doc.swagger.license.{name,url,identifier}` | — | `info.license` (`identifier` is 3.1 SPDX) |
| `doc.swagger.servers` | — | Server URLs |
| `doc.swagger.include-paths` / `exclude-paths` | — | Ant-style path filters for documented routes |
| `doc.swagger.tags` | — | Map of tag name to description |
| `doc.swagger.security` | — | Global security requirement scheme names |
| `doc.swagger.security-schemes` | — | Reusable `components.securitySchemes` entries |

Placeholders (`${key}`, `${key:default}`) and external overrides (system properties, environment variables, CLI args, `@TenonTest(properties = ...)`) work on all scalar leaves, using the dotted configuration path. Kebab-case and camelCase keys are both accepted. A `@Bean SwaggerConfiguration` in the container takes precedence over `config.yml`.

## Annotations

Standard Swagger annotations (`io.swagger.v3.oas.annotations.*`) and JAX-RS annotations are combined:

| Annotation | Effect |
| --- | --- |
| `@OpenAPIDefinition` | Supplies `info`, `servers`, `tags`, `security`, `externalDocs` when the corresponding config values are not explicitly set |
| `@Tag` | Class-level tag name and description (defaults to controller simple name minus `Controller`) |
| `@Operation` | `summary`, `description`, `operationId`, `tags`, `deprecated`, `hidden`, `responses`, `requestBody`, `parameters`, `security`, `servers` |
| `@Parameter` | Overrides parameter name, description, required, example, deprecated, schema; `hidden` omits it |
| `@RequestBody` / `@Content` | Describes request body media types and schemas |
| `@ApiResponse` / `@ApiResponses` | Adds or replaces responses by status code |
| `@Schema` | Class/field/parameter/return schema: `name`, `description`, `example`, `defaultValue`, `allowableValues`, `required`, `nullable`, read/write mode, numeric and string constraints |

- `@Path` on class and method builds the OpenAPI path (`{id}` placeholders are kept).
- `@PathParam`, `@QueryParam`, `@HeaderParam`, `@CookieParam` determine the parameter `in`; path parameters are always `required: true`.
- `Context`, `Request`, `Response` parameters are ignored.
- Unannotated non-framework parameters become an `application/json` `requestBody`; `@UploadFile` parameters produce a `multipart/form-data` body with `format: binary`.
- Return types become the `200` response schema; `RawBody`, `StreamBody`, `byte[]` and `InputStream` map to `application/octet-stream` with `format: binary`.
- Java POJOs referenced by request/response types are registered under `components.schemas`, including nested and recursive types.

```java
@Tag(name = "users", description = "User management")
@Path("/users")
public class UserController {

    @GET
    @Path("/{id}")
    @Operation(summary = "Get user by id",
            responses = @ApiResponse(responseCode = "404", description = "Not found"))
    public User get(@PathParam("id") long id, Context context) {
        return ...;
    }

    @POST
    @Operation(summary = "Create user")
    public User save(User user) {
        return ...;
    }
}
```

## Consuming the document

```bash
curl -i http://localhost:8080/v3/api-docs
# With doc.swagger.format: yaml in config.yml, the same URL serves YAML instead
```

The resulting JSON can be loaded directly into Swagger UI, Redoc or any OpenAPI 3.1 compatible tool.

## Example

See [examples/example-swagger](https://github.com/tenonframework/tenon-framework/blob/main/examples/example-swagger/README.md) for a runnable book catalog
covering `doc.swagger.*` configuration, Swagger annotations, model schemas, path filtering and a
local viewer. For interactive **Try it out** debugging, add `tenon-doc-swagger-ui` — see
[Embedded Swagger UI](/guide/extensions/swagger-ui).
