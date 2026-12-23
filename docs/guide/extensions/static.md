# Static resources

`tenon-web-static` provides static file mapping through a leading `RequestFilter` (SPI order 53): when a `GET` / `HEAD` request hits a file, raw bytes are written and the chain short-circuits; otherwise normal routing continues and controllers are unaffected.

## YAML configuration

```yaml
web:
  static:
    enabled: true
    path-pattern: /**          # URL prefix treated as static content
    cache-seconds: 3600        # 0 means no Cache-Control header
    locations:
      - classpath:/static/**   # resources directory
      - file:./dist/**         # directory next to the application jar
```

| Key | Default | Description |
| --- | --- | --- |
| `enabled` | `true` | Switch |
| `path-pattern` | `/**` | URL matching prefix, Ant style |
| `cache-seconds` | `0` | Emit `Cache-Control: max-age=<n>` |
| `locations` | `classpath:/static/**` | Resource location list |

## Location syntax

`ResourceLocation` supports two prefixes:

| Form | Meaning |
| --- | --- |
| `classpath:/static/**` | The `static/` directory on the classpath |
| `file:./dist/**` | `dist/` relative to the **directory of the running jar** |
| `file:/opt/app/dist/**` | Absolute path |

A trailing `/**` marks a recursive root. On a hit, `Content-Type` is inferred and `Cache-Control` is emitted according to `cache-seconds`.

::: warning Path safety
Paths containing `..` are rejected (path traversal protection). The `./` in `file:` is relative to the jar directory, not the current working directory — mind the directory layout when deploying.
:::

## @Bean configuration (takes priority)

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

Passing an empty collection to `setLocations` falls back to the default `classpath:/static/**`.

## Behavior details

| Case | Behavior |
| --- | --- |
| `GET` hits a file | Write raw bytes + inferred `Content-Type`, short-circuit |
| `HEAD` hits a file | Headers only |
| No location matches | Hand over to route matching, controllers handle normally |
| `path-pattern` does not match | Filter skips |
| Non `GET` / `HEAD` | Not handled |

`StaticResourceFilter` reuses `PathMatcher.antMatch` internally for URL prefix checks.

## Recommended directory layout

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

::: tip Combining with SPAs
When frontend routes need a fallback to `index.html`, have a `RequestFilter` return `RawBody.utf8(...)`, or add a controller fallback that returns that file's content. The static module passes through on a miss, which leaves room for exactly this kind of fallback.
:::

## Next steps

- [File download](/guide/web/download)
- [Extension overview](/guide/extensions/)
- [Configuration keys](/reference/config)
