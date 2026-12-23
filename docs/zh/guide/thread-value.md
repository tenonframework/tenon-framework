# 作用域值 ThreadValue

`org.tenonframework.core.thread.ThreadValue<T>` 是框架**统一**的请求级状态容器。它把 Java 25 的 `ScopedValue` 与 Java 17–24 的 `ThreadLocal` 收敛成同一套 API。

## 为什么需要它

Scoped Value 在其作用域内**不可变**，而框架代码需要 `set` / `remove`。Tenon 的做法是：每个作用域绑定一个**可变 slot**（`Slot<T>`），既保留 ThreadLocal 般的写法，又让绑定在作用域结束时自动消失，不会在线程池或虚拟线程复用时泄漏。

| 运行时 | 后端 | `backend()` 返回 |
| --- | --- | --- |
| Java 25+ | 反射创建 `java.lang.ScopedValue` + 结构化作用域 | `scoped-value` |
| Java 17–24 | `ThreadLocal<Slot<T>>` | `thread-local` |

框架以 `--release 17` 编译，所以必须通过反射调用 JDK 25 API；`Runtime.version().feature() >= 25` 先短路，避免在低版本上做无谓的类加载。

## API

| 方法 | 说明 |
| --- | --- |
| `static <T> ThreadValue<T> newInstance()` | 创建空 holder |
| `static <T> ThreadValue<T> withInitial(Supplier)` | 首次 `get()` 时惰性初始化 |
| `T get()` / `void set(T)` / `void remove()` / `boolean isBound()` | ThreadLocal 风格语义 |
| `void runWhere(T value, Runnable)` / `<V> V callWhere(T value, Callable<V>)` | 单 holder 作用域 |
| `static Scope scope()` | 结构化作用域，支持多个 holder |
| `static boolean scopedValueAvailable()` / `static String backend()` | 运行时后端诊断 |

`Scope` 的链式写法：

```java
Scope scope = ThreadValue.scope();
scope.with(CURRENT, context).run(() -> { ... });
String result = scope.with(NAME, "value").call(() -> NAME.get() + "!");
```

## 基本用法

```java
private static final ThreadValue<Context> CURRENT = ThreadValue.newInstance();
private static final ThreadValue<List<String>> EVENTS = ThreadValue.withInitial(ArrayList::new);

ThreadValue.scope().with(CURRENT, context).run(() -> {
    CURRENT.set(other);          // slot 内可替换
    CURRENT.get();               // 作用域内可见
    EVENTS.get().add("created"); // 惰性初始化
});                              // 绑定自动消失，CURRENT.get() == null

CURRENT.runWhere(other, task);              // 单 holder 简写
String out = CURRENT.callWhere(other, () -> CURRENT.get().path());
```

作用域可嵌套，内层恢复外层的值；异常路径也会恢复，不会污染后续任务：

```java
ThreadValue.scope().with(NAME, "outer").run(() -> {
    ThreadValue.scope().with(NAME, "inner").run(() -> assertEquals("inner", NAME.get()));
    assertEquals("outer", NAME.get());
});
```

## 框架中的使用位置

`HttpHandler` 为**每个业务任务**建立结构化作用域：

```java
businessPool.execute(() -> ThreadValue.scope().run(
        () -> handleBusiness(ctx, nettyRequest, request, match, filterHeaders)));
```

以下 6 处自有 `ThreadLocal` 已全部迁移到 `ThreadValue`：

| 类 | 持有的状态 |
| --- | --- |
| `WebContextHolder` | 当前 `Context` |
| `RequestScopeContext` | 请求作用域的 Guice scope 映射 |
| `PlaceholderResolver` | 占位符解析的属性源覆盖栈 |
| `AbstractTransactionManager` | 当前 `TransactionStatus` |
| `SecurityContext` | 当前安全主体与角色 |
| `SqlSessionContext` | 每个数据源的 `SqlSession` 栈 |

请求结束即自动解绑；同时 `HttpHandler` 的 finally 里仍会显式 `WebContextHolder.clear()` / `RequestScopeContext.end()`，双重保险。

::: tip Shiro 例外
Apache Shiro 自己管理 `ThreadContext`，无法替换成 `ThreadValue`。`ShiroInterceptor` 在 `finalProcess` 中调用 `ThreadContext.remove()`，同样避免跨线程泄漏。
:::

## 生产注意事项

- **务必把 `ThreadValue` 存成 `static final` 字段**：它是 key 的身份，临时 new 出来的 holder 彼此不共享状态。
- **在作用域外** Java 25 也退回线程本地 slot，因此启动阶段与测试代码可以用同一套 API；但跨线程池传递值必须显式包 `ThreadValue.scope()`。
- `withInitial` 的 Supplier 在作用域内外都可能被调用，保持无副作用。
- `scope()` 返回的作用域对象可复用，但 `with(...)` 会累积绑定，通常每次任务新建更清晰。

## 下一步

- [AOP 与事务](/zh/guide/aop)
- [应用上下文](/zh/guide/app-context)
- [核心 API 速查](/zh/reference/api)
