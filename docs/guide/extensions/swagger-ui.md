# Embedded Swagger UI (`tenon-doc-swagger-ui`)

`tenon-doc-swagger-ui` embeds [Swagger UI](https://github.com/swagger-api/swagger-ui) (bundled as
the `org.webjars:swagger-ui` WebJar, no CDN required) so the OpenAPI 3.1 document produced by
`tenon-doc-swagger` can be browsed and executed interactively via **Try it out**.

## Setup

Add one dependency; `SwaggerUiModuleProvider` registers `SwaggerUiFilter` and pulls in
`tenon-doc-swagger` (which serves `GET /v3/api-docs`). Both endpoints are **disabled by default**,
so enable them explicitly in `config.yml`:

```xml
<dependency>
    <groupId>org.tenonframework</groupId>
    <artifactId>tenon-doc-swagger-ui</artifactId>
</dependency>
```

```yaml
doc:
  swagger:
    enabled: true
  swagger-ui:
    enabled: true
```

Open `http://localhost:8080/swagger-ui/` after starting the application. The UI loads
`/v3/api-docs` by default, generated from the application's `doc.swagger.path` setting (falling
back to `/v3/api-docs`). No `web.static` configuration or `index.html` is needed.

The bundled assets (HTML, CSS, JS, icons) are served from the WebJar on the classpath; the page
uses a `<base href="/swagger-ui/">` tag so relative asset links work with both `/swagger-ui` and
`/swagger-ui/`. `swagger-initializer.js` is generated dynamically at request time from the
resolved configuration and is never cached.

## Configuration (`doc.swagger-ui.*`)

All settings are optional; this example shows the full set:

```yaml
doc:
  swagger:
    path: /v3/api-docs
  swagger-ui:
    enabled: true
    path: /swagger-ui
    doc-path: /v3/api-docs    # defaults to doc.swagger.path
    title: Swagger UI
    cache-seconds: 3600       # cache duration for bundled static assets
    deep-linking: true
    try-it-out-enabled: true
    persist-authorization: false
    doc-expansion: list       # none | list | full
```

| Key | Default | Description |
| --- | --- | --- |
| `doc.swagger-ui.enabled` | `false` | Opt-in switch for the embedded UI |
| `doc.swagger-ui.path` | `/swagger-ui` | Path prefix serving the UI |
| `doc.swagger-ui.doc-path` | `doc.swagger.path` or `/v3/api-docs` | OpenAPI document URL loaded by Swagger UI |
| `doc.swagger-ui.title` | `Swagger UI` | Browser page title |
| `doc.swagger-ui.cache-seconds` | `3600` | `Cache-Control: max-age` for bundled assets; `0` disables caching |
| `doc.swagger-ui.deep-linking` | `true` | Swagger UI `deepLinking` option |
| `doc.swagger-ui.try-it-out-enabled` | `true` | Swagger UI `tryItOutEnabled` option |
| `doc.swagger-ui.persist-authorization` | `false` | Swagger UI `persistAuthorization` option |
| `doc.swagger-ui.doc-expansion` | `list` | Swagger UI `docExpansion` option |

Placeholders (`${key}`, `${key:default}`), external overrides (system properties, environment
variables, CLI args, `@TenonTest(properties = ...)`) and kebab/camel aliases work on scalar leaves
as in `doc.swagger.*`. A `@Bean SwaggerUiConfiguration` in the container takes precedence over
`config.yml`.

## Interactive debugging

1. Start the application and open `http://localhost:8080/swagger-ui/`.
2. Expand an operation and click **Try it out** to edit parameters/request body, then **Execute**.
3. Requests are sent from the browser to the server URL declared in `servers` (or the current
   origin when none is declared). For cross-origin debugging, add `tenon-web-cors` and configure
   allowed origins.
4. Authorized schemes declared under `doc.swagger.security-schemes` (for example `bearerAuth`) can
   be filled via **Authorize**.

## Security notes

- Only `GET` and `HEAD` requests are served; unknown paths under `doc.swagger-ui.path` return 404.
- Asset names are strictly whitelisted (`[A-Za-z0-9._/-]`, no `..` or backslashes), and responses
  carry `X-Content-Type-Options: nosniff`.
- `index.html` and `swagger-initializer.js` use `Cache-Control: no-cache` so changing
  `doc.swagger.*` takes effect on reload.
- In production, disable public exposure with `doc.swagger-ui.enabled: false` (or protect the UI
  path with an authentication filter / reverse proxy), just as you would for `/v3/api-docs`.

## Example

See [examples/example-swagger](https://github.com/tenonframework/tenon-framework/blob/main/examples/example-swagger/README.md)
for a runnable book catalog with both `/v3/api-docs` and `/swagger-ui/`.
