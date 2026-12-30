# 内嵌 Swagger UI（`tenon-doc-swagger-ui`）

`tenon-doc-swagger-ui` 以 WebJar（`org.webjars:swagger-ui`，无需 CDN）内嵌 [Swagger UI](https://github.com/swagger-api/swagger-ui)，让 `tenon-doc-swagger` 生成的 OpenAPI 3.1 文档可以直接浏览并通过 **Try it out** 在线调试接口。

## 启用

只需增加一个依赖，`SwaggerUiModuleProvider` 会自动注册 `SwaggerUiFilter`，并传递引入 `tenon-doc-swagger`（提供 `GET /v3/api-docs`）；两个端点均**默认关闭**，需在 `config.yml` 中显式开启：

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

启动应用后打开 `http://localhost:8080/swagger-ui/`。UI 默认加载 `/v3/api-docs`，即应用 `doc.swagger.path` 对应的文档地址（未配置时为 `/v3/api-docs`）。无需配置 `web.static`，也无需手写 `index.html`。

静态资源（HTML、CSS、JS、图标）全部来自 classpath 中的 WebJar；页面注入 `<base href="/swagger-ui/">`，因此 `/swagger-ui` 与 `/swagger-ui/` 都能正确加载相对资源。`swagger-initializer.js` 在请求时根据当前配置动态生成，不缓存。

## 配置（`doc.swagger-ui.*`）

所有配置项均可选，以下展示完整示例：

```yaml
doc:
  swagger:
    path: /v3/api-docs
  swagger-ui:
    enabled: true
    path: /swagger-ui
    doc-path: /v3/api-docs    # 默认继承 doc.swagger.path
    title: Swagger UI
    cache-seconds: 3600       # 内嵌静态资源缓存秒数
    deep-linking: true
    try-it-out-enabled: true
    persist-authorization: false
    doc-expansion: list       # none | list | full
```

| 配置项 | 默认值 | 说明 |
| --- | --- | --- |
| `doc.swagger-ui.enabled` | `false` | 显式开启开关：是否启用内嵌 UI |
| `doc.swagger-ui.path` | `/swagger-ui` | UI 访问路径前缀 |
| `doc.swagger-ui.doc-path` | `doc.swagger.path` 或 `/v3/api-docs` | UI 加载的 OpenAPI 文档地址 |
| `doc.swagger-ui.title` | `Swagger UI` | 浏览器页面标题 |
| `doc.swagger-ui.cache-seconds` | `3600` | 内嵌静态资源的 `Cache-Control: max-age`；`0` 表示不缓存 |
| `doc.swagger-ui.deep-linking` | `true` | Swagger UI `deepLinking` 选项 |
| `doc.swagger-ui.try-it-out-enabled` | `true` | Swagger UI `tryItOutEnabled` 选项 |
| `doc.swagger-ui.persist-authorization` | `false` | Swagger UI `persistAuthorization` 选项 |
| `doc.swagger-ui.doc-expansion` | `list` | Swagger UI `docExpansion` 选项 |

标量叶子节点支持占位符（`${key}`、`${key:default}`）、外部覆盖（系统属性、环境变量、命令行参数、`@TenonTest(properties = ...)`）以及 kebab-case / camelCase 别名，与 `doc.swagger.*` 一致。容器中声明的 `@Bean SwaggerUiConfiguration` 优先于 `config.yml`。

## 在线调试

1. 启动应用并打开 `http://localhost:8080/swagger-ui/`。
2. 展开接口，点击 **Try it out** 编辑参数或请求体，再点击 **Execute** 发起真实请求。
3. 请求由浏览器发往文档中 `servers` 声明的地址（未声明时使用当前站点同源地址）。跨域调试可引入 `tenon-web-cors` 并配置允许的来源。
4. `doc.swagger.security-schemes` 中声明的鉴权方案（如 `bearerAuth`）可通过 **Authorize** 填写。

## 安全说明

- 仅处理 `GET` 与 `HEAD` 请求；`doc.swagger-ui.path` 下未找到的资源返回 404，不会落入业务路由。
- 资源文件名采用严格白名单（`[A-Za-z0-9._/-]`，禁止 `..` 与反斜杠），响应带 `X-Content-Type-Options: nosniff`。
- `index.html` 与 `swagger-initializer.js` 使用 `Cache-Control: no-cache`，修改 `doc.swagger.*` 后刷新即可生效。
- 生产环境建议通过 `doc.swagger-ui.enabled: false` 关闭公开访问，或使用鉴权过滤器 / 反向代理保护 UI 路径（与 `/v3/api-docs` 同理）。

## 示例工程

完整可运行示例见 [examples/example-swagger](https://github.com/tenonframework/tenon-framework/blob/main/examples/example-swagger/README-zh.md)，同时提供 `/v3/api-docs` 与 `/swagger-ui/`。
