# 静态资源

`tenon-web-static` 通过前置 `RequestFilter`（SPI order 53）提供静态文件映射：`GET` / `HEAD` 请求命中文件时直接写原始字节并短路，没命中则继续正常路由，控制器不受影响。

## YAML 配置

```yaml
web:
  static:
    enabled: true
    path-pattern: /**          # 作为静态内容处理的 URL 前缀
    cache-seconds: 3600        # 0 表示不写 Cache-Control
    locations:
      - classpath:/static/**   # resources 目录
      - file:./dist/**         # 应用 jar 同级目录
```

| 键 | 默认值 | 说明 |
| --- | --- | --- |
| `enabled` | `true` | 开关 |
| `path-pattern` | `/**` | URL 匹配前缀，Ant 风格 |
| `cache-seconds` | `0` | 输出 `Cache-Control: max-age=<n>` |
| `locations` | `classpath:/static/**` | 资源位置列表 |

## Location 语法

`ResourceLocation` 支持两种前缀：

| 形式 | 含义 |
| --- | --- |
| `classpath:/static/**` | classpath 下的 `static/` 目录 |
| `file:./dist/**` | 相对**运行 jar 所在目录**的 `dist/` |
| `file:/opt/app/dist/**` | 绝对路径 |

结尾的 `/**` 标记递归根。命中时推断 `Content-Type`，并按 `cache-seconds` 输出 `Cache-Control`。

::: warning 路径安全
包含 `..` 的路径会被拒绝（路径穿越防护）。`file:` 的 `./` 是相对 jar 目录而不是当前工作目录，部署时注意目录布局。
:::

## @Bean 配置（优先）

```java
@Config
public class StaticBeans {
    @Bean
    public StaticConfiguration staticResources() {
        return new StaticConfiguration()
                .setEnabled(true)
                .setPathPattern("/assets/**")
                .setLocations("classpath:/static/**", "file:./dist/**")
                .setCacheSeconds(86400);
    }
}
```

若 `setLocations` 传入空集合，会回落到默认值 `classpath:/static/**`。

## 行为细节

| 情况 | 行为 |
| --- | --- |
| `GET` 命中文件 | 写原始字节 + 推断的 `Content-Type`，短路 |
| `HEAD` 命中文件 | 只写头 |
| 未命中任何 location | 交给路由匹配，控制器正常处理 |
| `path-pattern` 不匹配 | 过滤器跳过 |
| 非 `GET` / `HEAD` | 不处理 |

`StaticResourceFilter` 内部复用 `PathMatcher.antMatch` 做 URL 前缀判断。

## 建议的目录布局

```text
app.jar
dist/
  index.html
  js/app.js
src/main/resources/
  static/
    favicon.ico
    css/site.css
```

```yaml
web:
  static:
    path-pattern: /**
    cache-seconds: 3600
    locations:
      - classpath:/static/**
      - file:./dist/**
```

::: tip 与 SPA 结合
前端路由需要 fallback 到 `index.html` 时，可让 `RequestFilter` 返回 `RawBody.utf8(...)`，或用控制器兜底返回该文件内容；静态模块本身未命中时直接放行，正好给这种兜底留出空间。
:::

## 下一步

- [文件下载](/zh/guide/web/download)
- [扩展机制总览](/zh/guide/extensions/)
- [配置项速查](/zh/reference/config)
