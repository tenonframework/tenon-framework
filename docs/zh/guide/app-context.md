# 应用上下文

Tenon 把上下文分成**只读契约**与**可配置契约**两层，避免业务代码意外拆掉容器。

## 接口分层

| 接口 | 继承 | 暴露的能力 |
| --- | --- | --- |
| `BeanFactory` | — | `getBean(Class)`、`getBean(String)`、`getBeansOfType`、`containsBean` |
| `MessageSource` | — | `getMessage(code, args, locale)`、带默认值的重载 |
| `AppContext` | `BeanFactory`, `MessageSource` | 上述能力 + `getEnvironment()`、`publishEvent()`、`injectMembers()` |
| `ConfigurableAppContext` | `AppContext`, `AutoCloseable` | 额外 `refresh()`、`close()` |

```java
public interface AppContext extends BeanFactory, MessageSource {
    Environment getEnvironment();
    void publishEvent(ApplicationEvent event);
    void injectMembers(Object instance);
}
```

::: warning 不要自己 close
`App.start()` 返回的是只读 `AppContext`；`refresh()` / `close()` 只存在于 `ConfigurableAppContext`，由启动层与 `TenonServer` 内部持有。停机请用 `TenonServer.stop()`（或 JVM shutdown hook），它会先排空在途请求再关上下文。
:::

`DefaultAppContext` 用 `AtomicBoolean` 保证 `refresh()` 只执行一次：先检查 closed 状态，再 CAS 抢刷新权。

## 获取上下文

```java
// 方式一：启动返回值
AppContext context = App.start(Main.class, args);

// 方式二：容器注入
@Inject private AppContext appContext;

// 方式三：静态持有（框架内部使用）
AppContext ctx = AppContextHolder.get();
```

## Environment

```java
Environment env = appContext.getEnvironment();

env.getProperty("app.name");                  // 可能为 null
env.getProperty("app.port", "8080");          // 带默认值
env.resolvePlaceholders("${app.name}-${app.env:dev}");
```

`StandardEnvironment` 承载解析后的属性 Map，外部覆盖（测试属性 / CLI / 系统属性 / 环境变量）已在此生效。占位符解析规则见 [配置体系](/zh/guide/configuration)。

## 事件

```java
// 定义事件
public class UserCreatedEvent extends ApplicationEvent {
    private final long userId;
    public UserCreatedEvent(Object source, long userId) {
        super(source);
        this.userId = userId;
    }
    public long getUserId() { return userId; }
}

// 定义监听器（作为组件注册）
@Component
public class UserCreatedListener implements ApplicationListener<UserCreatedEvent> {
    @Override public void onApplicationEvent(UserCreatedEvent event) {
        // 处理事件
    }
    @Override public Class<UserCreatedEvent> getEventType() {
        return UserCreatedEvent.class;
    }
}

// 发布
appContext.publishEvent(new UserCreatedEvent(this, 42L));
```

- `ApplicationEvent` 继承 `EventObject`，自带 `getTimestamp()`。
- `ApplicationEventMulticaster` 用 `CopyOnWriteArrayList` 保存监听器，按 `getEventType()` 判断是否派发；可传入 `Executor` 做异步派发。
- 内置事件：`ContextRefreshedEvent`（上下文刷新完成）。

## 消息源

`AppContext` 本身是 `MessageSource`，可直接解析消息；`tenon-web-i18n` 在此基础上提供按请求 Locale 的 `DefaultMessageSource`：

```java
String text = appContext.getMessage("greeting", new Object[]{"Ada"}, Locale.SIMPLIFIED_CHINESE);
String fallback = appContext.getMessage("missing.key", null, "默认文案", Locale.US);
```

`ResourceBundleMessageSource` 支持标准 `ValidationMessages.properties` 之类的 ResourceBundle。与 Web 国际化结合的细节见 [国际化 i18n](/zh/guide/extensions/i18n)。

## 手动注入成员

对不是由 Guice 创建的对象（例如反序列化出来的实例），可以补注入：

```java
MyCommand command = new MyCommand();
appContext.injectMembers(command);   // @Inject 字段与方法此时生效
```

## JNDI 模板

`JndiTemplate` 提供简单的 JNDI 查找封装，供需要对接容器资源的场景使用：

```java
JndiTemplate jndi = new JndiTemplate();
Object ds = jndi.lookup("java:comp/env/jdbc/MyDS");
```

## 生命周期与停机顺序

```text
TenonServer.stop()
  1. accepting=false，拒绝新请求（HTTP 503）
  2. 关闭监听 channel
  3. 等待在途业务任务排空（drain-timeout-seconds）
  4. 停止 Netty event loops（shutdownGracefully）
  5. 关闭 ConfigurableAppContext → 触发 @PreDestroy
```

事件循环会一直保留到业务池排空，保证在途 handler 还能写出响应；只有超过排空宽限期才强制中断任务。详见 [优雅停机](/zh/guide/web/shutdown)。

## 下一步

- [IOC 与依赖注入](/zh/guide/ioc)
- [AOP 与事务](/zh/guide/aop)
- [核心 API 速查](/zh/reference/api)
