# 参数校验 Validator

`tenon-web-validator` 提供 JSR-303（**Jakarta Bean Validation 3.0** / Hibernate Validator 8）控制器参数校验，并接入 i18n 消息。它通过 SPI 自注册（order 52），并传递依赖 `tenon-web-i18n`。

::: warning 命名空间
使用 `jakarta.validation.constraints.*`，不是 `javax.validation.constraints.*`。
:::

## 启用与配置

```yaml
web:
  validator:
    enabled: true
    fail-fast: false
    groups: []          # 可选，校验分组类全名
```

| 键 | 默认值 | 说明 |
| --- | --- | --- |
| `enabled` | `true` | 开关 |
| `fail-fast` | `false` | 只返回第一条违规 |
| `groups` | 空 | 校验分组类名列表 |

`@Bean ValidatorConfiguration` 优先于 YAML：

```java
@Bean
public ValidatorConfiguration validator() {
    return new ValidatorConfiguration()
            .setEnabled(true)
            .setFailFast(true)
            .setGroups(CreateGroup.class);
}
```

## 使用约束注解

校验发生在**参数解析之后、控制器调用之前**，`Jsr303ArgumentValidator` 调用 provider 的 `ExecutableValidator`：

```java
public class UserForm {
    @NotBlank(message = "{user.name.notblank}")
    private String name;

    @Min(value = 18, message = "{user.age.min}")
    private int age;
    // getters / setters
}

@Controller
@Path("/users")
public class UserController {

    @POST
    public User create(@Valid UserForm form) { ... }

    @GET @Path("/{id}")
    public User get(@PathParam("id") @Min(1) long id) { ... }
}
```

常用约束：`@NotBlank`、`@NotNull`、`@NotEmpty`、`@Min` / `@Max`、`@Size`、`@Email`、`@Pattern`、`@Valid`（级联）。

## 错误响应

任一违规会以 **HTTP 400** 返回稳定结构的 JSON：

```json
{
  "error": "validation failed",
  "violations": [
    {
      "field": "create.form.name",
      "code": "NotBlank",
      "message": "用户名不能为空",
      "rejectedValue": ""
    }
  ]
}
```

- 所有注册进容器的 `ArgumentValidator` Bean 的违规会被**汇总**后一起返回（`CompositeArgumentValidator`）。
- `fail-fast: true` 时只保留第一条。
- `field` 形如 `<方法名>.<参数名>.<属性路径>`，`code` 是约束注解简名。

## 校验消息国际化

约束里的 `{}` 键会在当前请求 Locale 的 `web.i18n` 消息包里查找：

```yaml
web:
  i18n:
    messages:
      zh_CN:
        user.name.notblank: "用户名不能为空"
        user.age.min: "年龄必须大于等于 {value}"
      en_US:
        user.name.notblank: "Name must not be blank"
        user.age.min: "Age must be at least {value}"
```

`I18nMessageInterpolator` 把 Tenon 的 `MessageSource` 接进 Hibernate Validator；i18n 模块提供 `getMessagePattern(...)` 返回原始 pattern，因此 `{min}` / `{value}` 等变量仍由 Validator 插值。若没有配置 Tenon 消息，标准键（如 `{jakarta.validation.constraints.NotBlank.message}`）与 `ValidationMessages.properties` 继续生效。

## 自定义校验器

Web 层拥有 `ArgumentValidator` / `ValidationException` / `ValidationError` 契约，因此可以不依赖任何具体校验 API 就贡献自定义校验器：

```java
@Component
public class TenantArgumentValidator implements ArgumentValidator {
    @Override
    public List<ValidationError> validate(Route route, Object[] args) {
        // 返回违规列表；无违规返回空列表
        return List.of();
    }
}
```

## 契约类型

| 类型 | 位置 | 作用 |
| --- | --- | --- |
| `ArgumentValidator` | `org.tenonframework.web.validation` | 校验器接口 |
| `CompositeArgumentValidator` | 同上 | 汇总所有校验器 |
| `ValidationError` | 同上 | 单条违规 |
| `ValidationException` | 同上 | 携带违规列表的异常 |

## 下一步

- [国际化 i18n](/zh/guide/extensions/i18n)
- [MVC 与路由](/zh/guide/web/mvc)
- [注解速查](/zh/reference/annotations)
