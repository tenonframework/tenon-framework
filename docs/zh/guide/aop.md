# AOP 与事务

Tenon 的 AOP 完全基于 **Guice 方法拦截（MethodInterceptor）**，不需要 AspectJ、字节码织入或 `-javaagent`。

## 能力边界

| 项 | 说明 |
| --- | --- |
| 生效对象 | Guice 管理的 Bean |
| 生效方法 | public / protected、非 final 的实例方法 |
| 不生效 | 自调用（this.method()）、private / static / final 方法、自己 `new` 出来的对象 |
| 扩展方式 | 注册 `AnnotationAdvice` 组件，任意 RUNTIME 保留的注解都能成为切点 |

## 内置注解

| 注解 | 目标 | 作用 |
| --- | --- | --- |
| `@Transactional` | 类 / 方法 | 声明事务传播、隔离、只读 |
| `@RequiresRole({"admin"})` | 类 / 方法 | 声明所需角色 |
| `@Loggable` | 类 / 方法 | 方法调用日志 |
| `@Order(int)` | 类 / 方法 | 切面顺序，值越小越先执行 |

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

| 属性 | 默认值 | 取值 |
| --- | --- | --- |
| `propagation` | `REQUIRED` | `REQUIRED`, `REQUIRES_NEW`, `SUPPORTS`, `MANDATORY`, `NEVER`, `NOT_SUPPORTED` |
| `isolation` | `DEFAULT` | `DEFAULT`, `READ_UNCOMMITTED`, `READ_COMMITTED`, `REPEATABLE_READ`, `SERIALIZABLE` |
| `readOnly` | `false` | 布尔 |

`TransactionAdvice` 通过 `TransactionManager` 开启/提交/回滚；`AbstractTransactionManager` 用 `ThreadValue<TransactionStatus>` 保存当前事务状态，因此请求结束自动解绑。`MyBatisTransactionManager` 按被调用 Mapper 所属的数据源选择 `SqlSessionFactory`，详见 [MyBatis 多数据源](/zh/guide/data/mybatis)。

### @RequiresRole 与 SecurityContext

```java
@RequiresRole({"admin"})
public void deleteAll() { /* ... */ }
```

`SecurityAdvice` 从 `SecurityContext`（同样基于 `ThreadValue`）读取当前主体与角色；不满足时抛 `AccessDeniedException`。这是**方法级**鉴权，与 [Shiro 过滤链](/zh/guide/extensions/shiro) 的 URL 级鉴权是两套独立机制，可叠加使用。

## 自定义注解切面

任意运行时保留的注解都能变成切点，注册一个 `AnnotationAdvice` 组件即可。

**1. 定义注解**

```java
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface Audit {
    String value() default "";
}
```

**2. 实现 `AnnotationAdvice`**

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
            return invocation.proceed();       // 继续执行目标方法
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

**3. 使用**

```java
@GET @Path("/audited")
@Audit("method-level")
public Object audited() { return auditService.describe(); }
```

`AnnotationAdviceRegistry` 收集所有 `AnnotationAdvice` 组件，`AopModule` 用 `bindInterceptor` 把它们绑定到对应注解；`AnnotationAdviceInterceptor` 负责按 `order()` 串成链。`Invocation` 封装了目标方法与 `proceed()`。

::: tip 示例工程
`example-mvc` 里的 `com.example.mvc.aop.Audit` / `AuditAdvice` 就是这套机制的可运行示例，同时演示了方法级与类级注解。
:::

## 与 MVC 拦截器的区别

| 维度 | AOP（Advice） | Web 拦截器（Interceptor） |
| --- | --- | --- |
| 作用范围 | 任意 Guice Bean 的方法 | 仅控制器调用链 |
| 触发时机 | 方法被调用时 | 参数解析/校验之后、控制器之前后 |
| 可拿到 | `Invocation`、注解 | `Context`、`Route`、返回值、异常 |
| 典型用途 | 事务、日志、权限 | 鉴权、计时、请求头改写、Shiro Subject |

详见 [过滤器、拦截器与路径匹配](/zh/guide/web/filter-interceptor)。

## 常见坑

| 现象 | 原因 |
| --- | --- |
| `@Transactional` 不生效 | 同类内部自调用；方法 private/final；对象不是 Guice Bean |
| 事务跨数据源串了 | 未通过 Mapper 所属数据源选择工厂，见 [MyBatis](/zh/guide/data/mybatis) |
| 自定义注解没拦截 | 注解不是 `@Retention(RUNTIME)`；Advice 类没标 `@Component` 或不在扫描包内 |

## 下一步

- [作用域值 ThreadValue](/zh/guide/thread-value)：事务/安全状态的存储底座
- [MyBatis 多数据源](/zh/guide/data/mybatis)
- [注解速查](/zh/reference/annotations)
