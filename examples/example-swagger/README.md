# example-swagger

A runnable [OpenAPI 3.1](https://spec.openapis.org/oas/v3.1.0) example for Tenon. It shows how
`tenon-doc-swagger` turns JAX-RS routes and standard Swagger annotations into a live
`/v3/api-docs` document, along with `doc.swagger.*` configuration, schema generation and path
filtering, and uses `tenon-doc-swagger-ui` to embed Swagger UI at `/swagger-ui/` for interactive
"Try it out" API debugging.

## Requirements

- Java 17+ at runtime (compiled with `--release 17`); Java 25 additionally enables virtual
  threads and the `ThreadValue` `ScopedValue` backend.
- Maven 3.8+ to build.

## Layout

```text
src/main/java/com/example/swagger/
  Main.java                       App.start(Main.class, args)
  OpenApiMetadata.java            @OpenAPIDefinition (externalDocs, tags)
  controller/BookController.java  @Tag, @Operation, @Parameter, @RequestBody, @ApiResponses
  controller/InternalController.java  endpoint excluded by doc.swagger.exclude-paths
  model/Book.java                 @Schema constraints, nested Author, enum, hidden field
  model/Author.java               nested POJO -> components.schemas
  model/BookPage.java             paginated response referencing Book
  model/BookStatus.java           enum schema
  model/ApiError.java             error response schema
src/main/resources/
  config.yml                      doc.swagger.* + doc.swagger-ui.* + web.static + logging
  static/index.html               zero-dependency local OpenAPI viewer
```

## Run

From the repository root:

```bash
mvn clean package
java -jar examples/example-swagger/target/example-swagger-1.0.0.jar
# Optional: override the port or switch the document format
java -jar examples/example-swagger/target/example-swagger-1.0.0.jar --app.port=9090
java -jar examples/example-swagger/target/example-swagger-1.0.0.jar --doc.swagger.format=yaml
```

Or run `com.example.swagger.Main` directly from an IDE. The executable jar is produced by
`tenon-maven-plugin` (`repackage`); nested jars keep their own `TenonModuleProvider` SPI
descriptors from `tenon-app`, `tenon-web-static` and `tenon-doc-swagger` intact. Docker layer
directories and a Dockerfile are also generated in `target/tenon-layers/`.

## Try it

```bash
curl -i http://localhost:8086/v3/api-docs
curl -i http://localhost:8086/swagger-ui/
curl -i http://localhost:8086/index.html
```

Open <http://localhost:8086/swagger-ui/> for the embedded Swagger UI (offline WebJar assets, no CDN)
and use **Try it out** to call the book endpoints directly. <http://localhost:8086/index.html> is a
local viewer that lists operations and renders the raw OpenAPI JSON; `/v3/api-docs` can also be
pasted into Swagger UI or Redoc.

Sample API calls:

```bash
curl 'http://localhost:8086/api/books?page=0&size=10' -H 'X-Request-Id: req-001'
curl http://localhost:8086/api/books/101
curl -X POST http://localhost:8086/api/books -H 'Content-Type: application/json' \
  -d '{"title":"A New Title","isbn":"978-0-00-000000-0","status":"AVAILABLE",
       "author":{"id":7,"name":"Grace Hopper","country":"US"},"tags":["computing"]}'
curl -X POST http://localhost:8086/api/books/101/cover -F 'file=@README.md'
curl http://localhost:8086/api/internal/health
```

## What this example demonstrates

| Feature | Where |
| --- | --- |
| SPI auto-activation | `tenon-doc-swagger` dependency; `SwaggerModuleProvider` registers `SwaggerDocsFilter` |
| Document metadata | `doc.swagger.*` in `config.yml` plus `@OpenAPIDefinition` in `OpenApiMetadata.java` (explicit config wins for `info`) |
| OpenAPI 3.1 specifics | `openapi: 3.1.0`, `jsonSchemaDialect` (`https://spec.openapis.org/oas/3.1/dialect/base`), `info.summary`, SPDX `license.identifier` |
| Tags & operations | `@Tag`, `@Operation` (`summary`, `description`, `operationId`, `deprecated`, `hidden`) |
| Parameter locations | `@PathParam`, `@QueryParam`, `@HeaderParam`, `@CookieParam`, plus operation-level `@Parameter` |
| Request body | Implicit JSON POJO binding and explicit `@RequestBody` / `@Content` |
| File upload | `@UploadFile` → `multipart/form-data` with `format: binary` |
| Responses | Return-type `200` schema and `@ApiResponse` / `@ApiResponses` with custom `ApiError` schema |
| Model schemas | `@Schema` constraints, nested objects, enums, collections, `readOnly`, `hidden`, `$ref` under `components.schemas` |
| Path filtering | `include-paths: ["/api/**"]` and `exclude-paths: ["/api/internal/**"]` |
| Security documentation | `security` + `security-schemes` (`bearerAuth`); documented only, not enforced by this demo |
| Format switching | `doc.swagger.format: json` or `yaml`, overridden by `--doc.swagger.format=yaml` |
| Interactive debugging | `tenon-doc-swagger-ui` dependency serves `/swagger-ui/`; `doc.swagger-ui.*` sets path, title, cache and UI options; `swagger-initializer.js` is generated dynamically from `doc.swagger.path` |

`GET /api/internal/health` still works at runtime but does not appear in `/v3/api-docs` because of
`exclude-paths`. `DELETE /api/books/{id}` is hidden via `@Operation(hidden = true)`, and the
`internalNote` field of `Book` is hidden via `@Schema(hidden = true)`.

## Related docs

- [OpenAPI 3.1 documentation](../../docs/guide/extensions/swagger.md)
- [Embedded Swagger UI](../../docs/guide/extensions/swagger-ui.md)
- [Configuration reference](../../docs/reference/config.md)
