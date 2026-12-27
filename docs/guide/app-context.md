# Application context

Tenon splits the context into a **read-only contract** and a **configurable contract** so business code cannot accidentally tear down the container.

## Interface layers

| Interface | Extends | Exposed capabilities |
| --- | --- | --- |
| `BeanFactory` | — | `getBean(Class)`, `getBean(String)`, `getBeansOfType`, `containsBean` |
| `MessageSource` | — | `getMessage(code, args, locale)` plus an overload with a default message |
| `AppContext` | `BeanFactory`, `MessageSource` | The above + `getEnvironment()`, `publishEvent()`, `injectMembers()` |
| `ConfigurableAppContext` | `AppContext`, `AutoCloseable` | Additionally `refresh()`, `close()` |

```java
public interface AppContext extends BeanFactory, MessageSource {
    Environment getEnvironment();
    void publishEvent(ApplicationEvent event);
    void injectMembers(Object instance);
}
```

::: warning Do not close it yourself
`App.start()` returns the read-only `AppContext`; `refresh()` / `close()` exist only on `ConfigurableAppContext`, held by the bootstrap layer and `Server` internally. For shutdown use `Server.stop()` (or the JVM shutdown hook), which drains in-flight requests before closing the context.
:::

`DefaultAppContext` uses an `AtomicBoolean` to guarantee `refresh()` runs once: it checks the closed state first, then CAS-es for the refresh right.

## Obtaining the context

```java
// Option 1: startup return value
AppContext context = App.start(Main.class, args);

// Option 2: container injection
@Inject private AppContext appContext;

// Option 3: static holder (framework internals)
AppContext ctx = AppContextHolder.get();
```

## Environment

```java
Environment env = appContext.getEnvironment();

env.getProperty("app.name");                  // may be null
env.getProperty("app.port", "8080");          // with default
env.resolvePlaceholders("${app.name}-${app.env:dev}");
```

`StandardEnvironment` holds the resolved property map with external overrides (test properties / CLI / system properties / environment variables) already applied. Placeholder rules are in [Configuration](/guide/configuration).

## Events

```java
// Define an event
public class UserCreatedEvent extends ApplicationEvent {
    private final long userId;
    public UserCreatedEvent(Object source, long userId) {
        super(source);
        this.userId = userId;
    }
    public long getUserId() { return userId; }
}

// Define a listener (registered as a component)
@Component
public class UserCreatedListener implements ApplicationListener<UserCreatedEvent> {
    @Override public void onApplicationEvent(UserCreatedEvent event) {
        // handle the event
    }
    @Override public Class<UserCreatedEvent> getEventType() {
        return UserCreatedEvent.class;
    }
}

// Publish
appContext.publishEvent(new UserCreatedEvent(this, 42L));
```

- `ApplicationEvent` extends `EventObject` and provides `getTimestamp()`.
- `ApplicationEventMulticaster` keeps listeners in a `CopyOnWriteArrayList`, dispatches based on `getEventType()`, and accepts an `Executor` for asynchronous dispatch.
- Built-in event: `ContextRefreshedEvent` (context refresh complete).

## Message source

`AppContext` itself is a `MessageSource` and can resolve messages directly; `tenon-web-i18n` builds a per-request Locale `DefaultMessageSource` on top of it:

```java
String text = appContext.getMessage("greeting", new Object[]{"Ada"}, Locale.SIMPLIFIED_CHINESE);
String fallback = appContext.getMessage("missing.key", null, "fallback text", Locale.US);
```

`ResourceBundleMessageSource` supports standard ResourceBundles such as `ValidationMessages.properties`. Details on integration with web i18n are in [i18n](/guide/extensions/i18n).

## Injecting members manually

For objects not created by Guice (for example a deserialized instance), you can inject afterwards:

```java
MyCommand command = new MyCommand();
appContext.injectMembers(command);   // @Inject fields and methods now apply
```

## JNDI template

`JndiTemplate` provides a simple JNDI lookup wrapper for scenarios that need container resources:

```java
JndiTemplate jndi = new JndiTemplate();
Object ds = jndi.lookup("java:comp/env/jdbc/MyDS");
```

## Lifecycle and shutdown order

```text
Server.stop()
  1. Stop admitting new requests (Undertow GracefulShutdownHandler / Tomcat connector)
  2. Wait for in-flight exchanges to write their responses
  3. Release container resources (doStop)
  4. Close ConfigurableAppContext → fire @PreDestroy
```

The container stays alive until in-flight requests finish so handlers can still write responses. See [Graceful shutdown](/guide/web/shutdown).

## Next steps

- [IOC and DI](/guide/ioc)
- [AOP and transactions](/guide/aop)
- [Core API](/reference/api)
