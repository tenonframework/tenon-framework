# JSON serialization

The framework uses **Jackson 2.17.2** (including `jackson-datatype-jsr310`); `JacksonObjectMapperFactory` builds the `ObjectMapper` from `web.serialization`. The same configuration applies to both **request body binding** and **controller responses**.

## Configuration

```yaml
web:
  serialization:
    dateFormat: 'yyyy-MM-dd HH:mm:ss'
    timeZone: 'GMT+8'
    dateAsMillisecond: false
    longAsString: false
    boolAsInt: false
    nullStringAsEmpty: false
    nullBoolAsFalse: false
    nullNumberAsZero: false
    nullArrayAsEmpty: false
    nullAsWriteable: false
    enumAsName: false
```

| Key | Default | Effect |
| --- | --- | --- |
| `dateFormat` | `yyyy-MM-dd HH:mm:ss` | Format for `Date` and `LocalDateTime` |
| `timeZone` | `GMT+8` | Date timezone |
| `dateAsMillisecond` | `false` | Dates as epoch milliseconds (overrides `dateFormat`) |
| `longAsString` | `false` | Write `long` as a JSON string (avoids frontend precision loss) |
| `boolAsInt` | `false` | Write booleans as `1` / `0` |
| `enumAsName` | `false` | Write enum names; default is ordinal |
| `nullAsWriteable` | `false` | Output all null bean properties |
| `nullStringAsEmpty` | `false` | null string → `""` |
| `nullBoolAsFalse` | `false` | null boolean → `false` |
| `nullNumberAsZero` | `false` | null number → `0` |
| `nullArrayAsEmpty` | `false` | null array/collection → `[]` |

::: tip kebab-case aliases
`date-format`, `date-as-millisecond`, `long-as-string` and the rest are all accepted.
:::

## Null handling rules

By default, null bean properties are **ignored**. Two ways to change that:

1. `nullAsWriteable: true` → all null properties are written (as `null`).
2. Enable any `nullXxxAsYyy` switch → matching types are replaced, and **all bean null properties implicitly become writable** (`isWriteNulls()` is true).

| Configuration | Output for `{"name":null,"age":null,"tags":null}` |
| --- | --- |
| Default | `{}` |
| `nullAsWriteable: true` | `{"name":null,"age":null,"tags":null}` |
| `nullStringAsEmpty: true` | `{"name":"","age":null,"tags":null}` |
| All null switches | `{"name":"","age":0,"tags":[]}` |

## Common scenarios

### long precision between backend and frontend

```yaml
web:
  serialization:
    longAsString: true
```

Snowflake IDs and other values above `2^53` no longer lose precision in JavaScript.

### Uniform time format

```yaml
web:
  serialization:
    dateFormat: 'yyyy-MM-dd HH:mm:ss'
    timeZone: 'Asia/Shanghai'
```

Or use timestamps for legacy systems:

```yaml
web:
  serialization:
    dateAsMillisecond: true
```

### Readable enums

```yaml
web:
  serialization:
    enumAsName: true
```

## Relationship with response headers

`ResponseWriter` sets `Content-Type: application/json; charset=UTF-8` when writing JSON, but **does not override** a value explicitly set through `Response.header("Content-Type", ...)`. The same applies to downloads, see [File download](/guide/web/download).

## How it is verified

In `example-test-case`:

- `SerializationConfigTest` covers date, number, boolean, enum and null switches;
- `SerializationHttpTest` verifies that overridden `web.serialization` values actually appear in real HTTP responses.

## Next steps

- [Configuration](/guide/configuration)
- [File download](/guide/web/download)
- [Configuration keys](/reference/config)
