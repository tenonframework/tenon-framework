# Validator

`tenon-web-validator` provides JSR-303 (**Jakarta Bean Validation 3.0** / Hibernate Validator 8) controller argument validation with i18n messages. It self-registers through SPI (order 52) and depends transitively on `tenon-web-i18n`.

::: warning Namespace
Use `jakarta.validation.constraints.*`, not `javax.validation.constraints.*`.
:::

## Enable and configure

```yaml
web:
  validator:
    enabled: true
    fail-fast: false
    groups: []          # optional, fully qualified validation group class names
```

| Key | Default | Description |
| --- | --- | --- |
| `enabled` | `true` | Switch |
| `fail-fast` | `false` | Return only the first violation |
| `groups` | empty | Validation group class name list |

A `@Bean ValidatorConfiguration` takes priority over YAML:

```java
@Bean
public ValidatorConfiguration validator() {
    return new ValidatorConfiguration()
            .setEnabled(true)
            .setFailFast(true)
            .setGroups(CreateGroup.class);
}
```

## Using constraint annotations

Validation happens **after argument resolution and before the controller call**; `Jsr303ArgumentValidator` invokes the provider's `ExecutableValidator`:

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

Common constraints: `@NotBlank`, `@NotNull`, `@NotEmpty`, `@Min` / `@Max`, `@Size`, `@Email`, `@Pattern`, `@Valid` (cascading).

## Error response

Any violation returns **HTTP 400** with a stable JSON structure:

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

- Violations from **all** `ArgumentValidator` beans in the container are **aggregated** and returned together (`CompositeArgumentValidator`).
- With `fail-fast: true`, only the first is kept.
- `field` has the form `<method>.<parameter>.<property path>` and `code` is the constraint annotation's simple name.

## Internationalized validation messages

`{}` keys in constraints are looked up in the `web.i18n` message bundle of the current request Locale:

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

`I18nMessageInterpolator` connects Tenon's `MessageSource` into Hibernate Validator; the i18n module's `getMessagePattern(...)` returns the raw pattern, so variables like `{min}` / `{value}` are still interpolated by Validator. Without Tenon messages configured, standard keys (e.g. `{jakarta.validation.constraints.NotBlank.message}`) and `ValidationMessages.properties` continue to work.

## Custom validators

The web layer owns the `ArgumentValidator` / `ValidationException` / `ValidationError` contracts, so you can contribute a custom validator without depending on any concrete validation API:

```java
@Component
public class TenantArgumentValidator implements ArgumentValidator {
    @Override
    public List<ValidationError> validate(Route route, Object[] args) {
        // return the violation list; empty when there are none
        return List.of();
    }
}
```

## Contract types

| Type | Location | Purpose |
| --- | --- | --- |
| `ArgumentValidator` | `org.tenonframework.web.validation` | Validator interface |
| `CompositeArgumentValidator` | same | Aggregates all validators |
| `ValidationError` | same | A single violation |
| `ValidationException` | same | Exception carrying the violation list |

## Next steps

- [i18n](/guide/extensions/i18n)
- [MVC and routing](/guide/web/mvc)
- [Annotations](/reference/annotations)
