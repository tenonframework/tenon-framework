# AOP and transactions

Tenon's AOP is built entirely on **Guice method interception (MethodInterceptor)** — no AspectJ, no bytecode weaving, no `-javaagent`.

## Scope and limits

| Item | Detail |
| --- | --- |
| Applies to | Guice-managed beans |
| Applies to methods | public / protected, non-final instance methods |
| Does not apply | Self-invocation (`this.method()`), private / static / final methods, objects created with `new` |
| Extension mechanism | Register an `AnnotationAdvice` component; any RUNTIME-retained annotation can become a pointcut |

## Built-in annotations

| Annotation | Target | Purpose |
| --- | --- | --- |
| `@Transactional` | Class / method | Declare propagation, isolation, read-only |
| `@RequiresRole({"admin"})` | Class / method | Declare required roles |
| `@Loggable` | Class / method | Method invocation logging |
| `@Order(int)` | Class / method | Advice order; smaller values run first |

### @Transactional

```java
@Service
public class OrderService {

    @Transactional
    public void create(Order order) { /* ... */ }

    @Transactional(propagation = Propagation.REQUIRES_NEW,
                   isolation = Isolation.READ_COMMITTED,
                   readOnly = false)
    public void audit(Order order) { /* ... */ }
}
```

| Attribute | Default | Values |
| --- | --- | --- |
| `propagation` | `REQUIRED` | `REQUIRED`, `REQUIRES_NEW`, `SUPPORTS`, `MANDATORY`, `NEVER`, `NOT_SUPPORTED` |
| `isolation` | `DEFAULT` | `DEFAULT`, `READ_UNCOMMITTED`, `READ_COMMITTED`, `REPEATABLE_READ`, `SERIALIZABLE` |
| `readOnly` | `false` | boolean |

`TransactionAdvice` uses `TransactionManager` to begin / commit / roll back; `AbstractTransactionManager` keeps the current transaction status in a `ThreadValue<TransactionStatus>`, so it is automatically unbound when the request ends. `MyBatisTransactionManager` picks the `SqlSessionFactory` by the datasource of the invoked Mapper — see [MyBatis multi-datasource](/guide/data/mybatis).

### @RequiresRole and SecurityContext

```java
@RequiresRole({"admin"})
public void deleteAll() { /* ... */ }
```

`SecurityAdvice` reads the current principal and roles from `SecurityContext` (also `ThreadValue`-based) and throws `AccessDeniedException` when they do not match. This is **method-level** authorization, independent from the URL-level authorization of [Shiro filter chains](/guide/extensions/shiro); the two can be combined.

## Custom annotation aspects

Any runtime-retained annotation can become a pointcut by registering an `AnnotationAdvice` component.

**1. Define the annotation**

```java
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface Audit {
    String value() default "";
}
```

**2. Implement `AnnotationAdvice`**

```java
@Component
public class AuditAdvice implements AnnotationAdvice {

    @Override
    public Class<? extends Annotation> annotationType() {
        return Audit.class;
    }

    @Override
    public Object invoke(Invocation invocation) throws Throwable {
        long start = System.nanoTime();
        try {
            return invocation.proceed();       // continue to the target method
        } finally {
            long costMs = (System.nanoTime() - start) / 1_000_000L;
            Audit audit = invocation.getAnnotation(Audit.class);
            LOG.info("audited " + audit.value() + " in " + costMs + " ms");
        }
    }

    @Override
    public int order() { return 10; }
}
```

**3. Use it**

```java
@GET @Path("/audited")
@Audit("method-level")
public Object audited() { return auditService.describe(); }
```

`AnnotationAdviceRegistry` collects all `AnnotationAdvice` components; `AopModule` binds them to their annotations with `bindInterceptor`; `AnnotationAdviceInterceptor` chains them by `order()`. `Invocation` wraps the target method and `proceed()`.

::: tip Example project
`com.example.mvc.aop.Audit` / `AuditAdvice` in `example-mvc` is a runnable example of this mechanism, showing both method-level and class-level annotations.
:::

## Difference from MVC interceptors

| Dimension | AOP (Advice) | Web Interceptor |
| --- | --- | --- |
| Scope | Methods of any Guice bean | Only the controller invocation chain |
| Trigger | When a method is called | After argument resolution / validation, before and after the controller |
| Available data | `Invocation`, annotations | `Context`, `Route`, return value, exception |
| Typical use | Transactions, logging, authorization | Auth, timing, header rewriting, Shiro Subject |

See [Filters, interceptors and path matching](/guide/web/filter-interceptor).

## Common pitfalls

| Symptom | Cause |
| --- | --- |
| `@Transactional` does not apply | Self-invocation within the same class; private/final method; object is not a Guice bean |
| Transaction crosses datasources | Factory was not chosen by the Mapper's datasource, see [MyBatis](/guide/data/mybatis) |
| Custom annotation is not intercepted | Annotation is not `@Retention(RUNTIME)`; advice class lacks `@Component` or is outside the scan package |

## Next steps

- [Scoped values: ThreadValue](/guide/thread-value): the storage substrate for transaction / security state
- [MyBatis multi-datasource](/guide/data/mybatis)
- [Annotations](/reference/annotations)
