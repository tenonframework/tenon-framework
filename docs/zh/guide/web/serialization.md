# JSON 序列化

框架使用 **Jackson 2.17.2**（含 `jackson-datatype-jsr310`），由 `JacksonObjectMapperFactory` 按 `web.serialization` 构建 `ObjectMapper`。同一份配置同时作用于**请求体绑定**与**控制器响应**。

## 配置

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

| 键 | 默认值 | 效果 |
| --- | --- | --- |
| `dateFormat` | `yyyy-MM-dd HH:mm:ss` | `Date` 与 `LocalDateTime` 的格式 |
| `timeZone` | `GMT+8` | 日期时区 |
| `dateAsMillisecond` | `false` | 日期改为 epoch 毫秒（覆盖 `dateFormat`） |
| `longAsString` | `false` | `long` 写成 JSON 字符串（防前端精度丢失） |
| `boolAsInt` | `false` | 布尔写成 `1` / `0` |
| `enumAsName` | `false` | 枚举写名称；默认写 ordinal |
| `nullAsWriteable` | `false` | 输出全部为 null 的 Bean 属性 |
| `nullStringAsEmpty` | `false` | null 字符串 → `""` |
| `nullBoolAsFalse` | `false` | null 布尔 → `false` |
| `nullNumberAsZero` | `false` | null 数字 → `0` |
| `nullArrayAsEmpty` | `false` | null 数组/集合 → `[]` |

::: tip kebab-case 别名
`date-format`、`date-as-millisecond`、`long-as-string` 等写法全部接受。
:::

## null 处理规则

默认**忽略** Bean 中为 null 的属性。两条改变方式：

1. `nullAsWriteable: true` → 所有 null 属性都写出（值为 `null`）。
2. 打开任意一个 `nullXxxAsYyy` 开关 → 匹配类型被替换，同时**隐式让所有 Bean null 属性可写**（`isWriteNulls()` 为 true）。

| 配置 | `{"name":null,"age":null,"tags":null}` 的输出 |
| --- | --- |
| 默认 | `{}` |
| `nullAsWriteable: true` | `{"name":null,"age":null,"tags":null}` |
| `nullStringAsEmpty: true` | `{"name":"","age":null,"tags":null}` |
| 全部 null 开关 | `{"name":"","age":0,"tags":[]}` |

## 常见场景

### 前后端 long 精度

```yaml
web:
  serialization:
    longAsString: true
```

雪花 ID 等超过 `2^53` 的值在 JS 端不会失真。

### 统一时间格式

```yaml
web:
  serialization:
    dateFormat: 'yyyy-MM-dd HH:mm:ss'
    timeZone: 'Asia/Shanghai'
```

或者对接老系统用时间戳：

```yaml
web:
  serialization:
    dateAsMillisecond: true
```

### 枚举可读

```yaml
web:
  serialization:
    enumAsName: true
```

## 与响应头的关系

`ResponseWriter` 在写 JSON 时会设置 `Content-Type: application/json; charset=UTF-8`，但**不会覆盖**调用方通过 `Response.header("Content-Type", ...)` 显式设置的值。下载场景同理，详见 [文件下载](/zh/guide/web/download)。

## 验证方式

`example-test-case` 中：

- `SerializationConfigTest` 覆盖日期、数字、布尔、枚举与 null 各类开关；
- `SerializationHttpTest` 验证 `web.serialization` 的覆盖值确实出现在真实 HTTP 响应里。

## 下一步

- [配置体系](/zh/guide/configuration)
- [文件下载](/zh/guide/web/download)
- [配置项速查](/zh/reference/config)
