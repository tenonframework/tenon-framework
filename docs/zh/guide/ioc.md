# IOC 与依赖注入

Tenon 的容器基于 **Guice 7** 与 JSR-330。核心类型在 `org.tenonframework.ioc`：

- `ClassPathScanner`：扫描目录与 jar 内的类资源
- `TenonModule`：把扫描结果绑定进 Guice
- `BeanFactory` / `GuiceBeanFactory`：只读 Bean 查找
- `TenonTypeListener`：`@PostConstruct` / `@PreDestroy` 生命周期
- `ConditionEvaluator` + `BeanRegistry`：条件装配

## 组件标记

| 注解 | 目标 | 作用 |
| --- | --- | --- |
| `@Component("name")` | 类 | 注册为单例 Bean，`value` 可作名字 |
| `@Controller` | 类 | 组件 + 被 `ResourceScanner` 识别为路由来源 |
| `@Config` | 类 | 配置类，其 `@Bean` 方法会被扫描 |
| `@Bean("name")` | 方法 | 工厂方法创建单例，`value` 额外注册命名别名 |
| `@Value("${key}")` | 字段 / 参数 / 方法 | 注入解析后的配置值 |
| `@PostConstruct` | 无参方法 | 实例化后执行 |
| `@PreDestroy` | 无参方法 | 容器关闭时执行 |
| `@RequestScope` | 类 / 方法 | 请求作用域 |
| `@Inject`（JSR-330） | 字段 / 构造器 / 方法 | Guice 注入点 |

```java
@Component
public class UserService {
    @Value("${app.name}")
    private String appName;

    @PostConstruct
    public void init() { /* 实例化后 */ }

    @PreDestroy
    public void destroy() { /* 容器关闭时 */ }
}
```

::: tip 组件扫描根
扫描根是 `App.start(Main.class)` 中入口类所在的包。所有组件必须在该包或其子包下。`ClassPathScanner` 同时支持目录与 jar 资源，因此用 reactor 产物或已安装 jar 跑测试都能发现组件。
:::

## @Bean 工厂方法

```java
@Config
public class AppBeans {

    @Bean("clock")
    public Clock clock() { return new Clock(); }

    @Bean
    public Greeter greeter(@Value("${app.name}") String appName, Clock clock) {
        return new Greeter(appName, clock);
    }
}
```

规则：

- 方法所在类必须是扫描到的组件（通常标 `@Config`）。
- 返回对象注册为单例；`@Bean("clock")` 同时注册命名别名，可用 `getBean("clock")`。
- 参数先按 Guice 注入，带 `@Value` 的参数从配置解析。
- 工厂方法按**稳定的字母序**扫描，因此依赖"之前注册的 Bean"的条件注解结果可预测。
- `@PostConstruct` / `@PreDestroy` 对 `@Bean` 返回的对象同样生效，销毁注册表按应用上下文隔离。

## 条件装配

四个注解可标在**组件类**或 **`@Bean` 方法**上，同一处声明的多个条件必须全部满足。

### @ConditionalOnProperty

```java
@Bean
@ConditionalOnProperty(name = "app.env", havingValue = "dev")
public DevService devService() { return new DevService(); }

@Bean
@ConditionalOnProperty(name = "feature.cache", matchIfMissing = true)
public CacheService cacheService() { return new CacheService(); }
```

- 属性按点式路径、规范化别名（点/横线转下划线）和大写别名查找。
- `havingValue` 为空时，只要值不是 `false` 就匹配。
- `matchIfMissing = true` 表示属性不存在也算匹配。

### @ConditionalOnBean / @ConditionalOnMissingBean

```java
@Bean
@ConditionalOnMissingBean(Clock.class)
public FallbackClock fallbackClock() { return new FallbackClock(); }

@Bean
@ConditionalOnBean(name = "clock")
public ClockReporter reporter() { return new ClockReporter(); }
```

检查的是**容器中更早注册**的 Bean 定义（按类型或名字）。配合稳定的工厂方法扫描顺序，可写出"有则覆盖、无则兜底"的装配逻辑。

### @ConditionalOnExpression

```java
@Bean
@ConditionalOnExpression("app.env == 'dev'")
public DevOnlyService devOnlyService() { return new DevOnlyService(); }
```

在上下文创建时用 **Aviator** 求值，支持：

- 嵌套配置值：`app.env`
- 规范化别名：`app_env`
- 占位符：`'${app.env}' == 'dev'`

## 生命周期

```text
扫描组件 → 条件求值 → Guice 绑定 → refresh()
   → 实例化 → TenonTypeListener 触发 @PostConstruct
   → 应用运行
   → TenonServer.stop() → close() → @PreDestroy（幂等）
```

| 要点 | 说明 |
| --- | --- |
| `@PostConstruct` / `@PreDestroy` 方法必须无参 | 有参会被忽略或报错 |
| 关闭是幂等的 | 多次 `close()` 只触发一次销毁 |
| 关闭顺序 | 先停服务器排空请求，再关上下文，所以 `@PreDestroy` 时服务仍可用 |
| 业务代码不要自己 `close()` | `AppContext` / `BeanFactory` 都是只读接口，不暴露生命周期方法 |

## 请求作用域

```java
@Component
@RequestScope
public class RequestTrace {
    private final String id = UUID.randomUUID().toString();
    public String id() { return id; }
}
```

`RequestScopeContext` 用 `ThreadValue` 保存每个请求的 Guice scope 映射；`HttpHandler` 在业务任务结束时调用 `RequestScopeContext.end()`，因此不会在线程池复用时串请求。

## 拿到 Bean

```java
@Inject private AppContext appContext;

UserService service = appContext.getBean(UserService.class);
Clock clock = (Clock) appContext.getBean("clock");
List<RequestFilter> filters = appContext.getBeansOfType(RequestFilter.class);
boolean has = appContext.containsBean("clock");
```

`BeanFactory` 只读，没有 `close()`。

## 自定义模块（SPI）

框架外的 Guice 模块可通过 `META-INF/services/org.tenonframework.ioc.bind.TenonModuleProvider` 注册：

```java
public class MyModuleProvider implements TenonModuleProvider {
    @Override public Module getModule() { return new MyGuiceModule(); }
    @Override public int order() { return 60; }
}
```

`App` 用 `ServiceLoader` 按 `order()` 升序装配。内置顺序：CORS 50、AOP 50、i18n 51、Validator 52、Static 53、Shiro 54、MyBatis 100。详见 [扩展机制总览](/zh/guide/extensions/)。

## 常见坑

| 现象 | 原因 |
| --- | --- |
| `@Inject` 字段为 null | 类不是 Guice 管理的 Bean；或用了 `new` 自己创建实例 |
| 自调用时 AOP / 事务不生效 | Guice 方法拦截只对通过代理发起的调用生效，见 [AOP](/zh/guide/aop) |
| 条件注解结果不稳定 | 依赖了扫描顺序之外的 Bean；工厂方法已按字母序稳定化 |
| `@PreDestroy` 不触发 | 直接 `System.exit` 或 kill -9，未走 shutdown hook / `TenonServer.stop()` |

## 下一步

- [应用上下文](/zh/guide/app-context)
- [AOP 与事务](/zh/guide/aop)
- [注解速查](/zh/reference/annotations)
