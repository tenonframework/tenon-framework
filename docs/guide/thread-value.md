# Scoped values: ThreadValue

`org.tenonframework.core.thread.ThreadValue<T>` is the framework's **unified** request-level state holder. It converges Java 25 `ScopedValue` and Java 17–24 `ThreadLocal` into a single API.

## Why it exists

A Scoped Value is **immutable** within its scope, but framework code needs `set` / `remove`. Tenon's approach: bind one **mutable slot** (`Slot<T>`) per scope, keeping ThreadLocal-like ergonomics while making the binding disappear automatically at scope end, so it never leaks across pooled or virtual threads.

| Runtime | Backend | `backend()` returns |
| --- | --- | --- |
| Java 25+ | Reflective `java.lang.ScopedValue` + structured scope | `scoped-value` |
| Java 17–24 | `ThreadLocal<Slot<T>>` | `thread-local` |

The framework compiles with `--release 17`, so JDK 25 APIs must be called reflectively; `Runtime.version().feature() >= 25` short-circuits first to avoid unnecessary class loading on older runtimes.

## API

| Method | Description |
| --- | --- |
| `static <T> ThreadValue<T> newInstance()` | Create an empty holder |
| `static <T> ThreadValue<T> withInitial(Supplier)` | Lazily initialize on first `get()` |
| `T get()` / `void set(T)` / `void remove()` / `boolean isBound()` | ThreadLocal-style semantics |
| `void runWhere(T value, Runnable)` / `<V> V callWhere(T value, Callable<V>)` | Single-holder scope |
| `static Scope scope()` | Structured scope supporting multiple holders |
| `static boolean scopedValueAvailable()` / `static String backend()` | Runtime backend diagnostics |

Chained `Scope` usage:

```java
Scope scope = ThreadValue.scope();
scope.with(CURRENT, context).run(() -> { ... });
String result = scope.with(NAME, "value").call(() -> NAME.get() + "!");
```

## Basic usage

```java
private static final ThreadValue<Context> CURRENT = ThreadValue.newInstance();
private static final ThreadValue<List<String>> EVENTS = ThreadValue.withInitial(ArrayList::new);

ThreadValue.scope().with(CURRENT, context).run(() -> {
    CURRENT.set(other);          // replaceable inside the slot
    CURRENT.get();               // visible inside the scope
    EVENTS.get().add("created"); // lazily initialized
});                              // binding gone, CURRENT.get() == null

CURRENT.runWhere(other, task);              // single-holder shorthand
String out = CURRENT.callWhere(other, () -> CURRENT.get().path());
```

Scopes nest, the inner scope restores the outer value, and exception paths also restore, so later tasks are not polluted:

```java
ThreadValue.scope().with(NAME, "outer").run(() -> {
    ThreadValue.scope().with(NAME, "inner").run(() -> assertEquals("inner", NAME.get()));
    assertEquals("outer", NAME.get());
});
```

## Where the framework uses it

`HttpHandler` opens a structured scope for **every business task**:

```java
businessPool.execute(() -> ThreadValue.scope().run(
        () -> handleBusiness(ctx, nettyRequest, request, match, filterHeaders)));
```

These 6 framework-owned `ThreadLocal`s have all been migrated to `ThreadValue`:

| Class | State held |
| --- | --- |
| `WebContextHolder` | Current `Context` |
| `RequestScopeContext` | Guice scope map for the request scope |
| `PlaceholderResolver` | Property source override stack for placeholder resolution |
| `AbstractTransactionManager` | Current `TransactionStatus` |
| `SecurityContext` | Current security principal and roles |
| `SqlSessionContext` | `SqlSession` stack per datasource |

Bindings are automatically released at request end; in addition, `HttpHandler`'s finally block still calls `WebContextHolder.clear()` / `RequestScopeContext.end()` explicitly as a second safeguard.

::: tip Shiro exception
Apache Shiro manages its own `ThreadContext`, which cannot be replaced with `ThreadValue`. `ShiroInterceptor` calls `ThreadContext.remove()` in `finalProcess`, also preventing cross-thread leakage.
:::

## Production notes

- **Always store `ThreadValue` in a `static final` field**: it is the key's identity; a freshly `new`ed holder does not share state with others.
- **Outside a scope**, Java 25 also falls back to a thread-local slot, so startup and test code can use the same API; but passing values across thread pools requires explicitly wrapping in `ThreadValue.scope()`.
- The `withInitial` Supplier may be called inside or outside a scope, so keep it side-effect free.
- The scope object returned by `scope()` is reusable, but `with(...)` accumulates bindings; creating one per task is usually clearer.

## Next steps

- [AOP and transactions](/guide/aop)
- [Application context](/guide/app-context)
- [Core API](/reference/api)
