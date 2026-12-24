# 核心 API 速查

## 启动与上下文

| 类型 | 关键 API |
| --- | --- |
| `org.tenonframework.app.App` | `static AppContext start(Class<?>)`, `start(Class<?>, String[])` |
| `app.AppConfig` | `getName/getPort/getEnv/getBizThreads/isVirtualThreads/getWeb/getShutdown` |
| `app.ConfigLoader` | `load()`, `loadProperties()`, `loadLogging()` |
| `context.AppContext` | 继承 `BeanFactory` + `MessageSource`；`getEnvironment()`, `publishEvent(event)`, `injectMembers(obj)` |
| `context.ConfigurableAppContext` | 额外 `refresh()`, `close()`；仅启动层持有 |
| `context.env.Environment` | `getProperty(key)`, `getProperty(key, default)`, `resolvePlaceholders(text)` |
| `context.event.ApplicationEvent` | `getTimestamp()`；子类 `ContextRefreshedEvent` |
| `context.event.ApplicationListener<E>` | `onApplicationEvent(E)`, `getEventType()` |
| `context.message.MessageSource` | `getMessage(code, args, locale)`, `getMessage(code, args, defaultMessage, locale)` |
| `ioc.bind.BeanFactory` | `getBean(Class)`, `getBean(String)`, `getBeansOfType(Class)`, `containsBean(String)` |
| `ioc.bind.TenonModuleProvider` | `getModule()`, `order()`（`ServiceLoader` SPI） |

## Web 契约

| 类型 | 关键 API |
| --- | --- |
| `web.Context` | `request()`, `response()`, `static current()` |
| `web.Request` | `method/path/uri/protocol/contentType`, `remoteAddress/realIp`, `isGet/isPost`, `query/queryParams`, `header/headers`, `cookies`, `isMultipart/formFields/formField/files/file/files()`, `pathParam`, `body`, `stream`, `attribute/setAttribute` |
| `web.Response` | `status()/status(int)`, `header()/header(name,value)/headers()`, `body()/body(Object)/hasBody()`, `redirect(location)` |
| `web.UploadedFile` | `name/originalName/contentType/size/isEmpty`, `bytes`, `inputStream`, `transferTo(File)`, `delete` |
| `web.TenonServer` | 多个构造器；`startAsync()`, `boundPort()`, `stop()`；`DEFAULT_DRAIN_TIMEOUT_SECONDS` |
| `web.filter.RequestFilter` | `pathMatcher()`, `matches(Request)`, `filter(Context)`, `order()` |
| `web.intercept.Interceptor` | `pathMatcher()`, `matches(Context, Route)`, `beforeHandle`, `afterHandle`, `finalProcess`, `order()` |
| `web.route.PathMatcher` | `build()`, `include(...)`/`exclude(...)`（varargs 或 Collection）, `match(path)`, `getIncludes/getExcludes`, `static antMatch(pattern, path)` |
| `web.route.Route` | `getHttpMethod()`, `getPath()` 等 |
| `web.mark.Controller` / `web.mark.UploadFile` | 注解 |

## 响应体与 MIME

| 类型 | 关键 API |
| --- | --- |
| `web.adapt.RawBody` | `download(bytes, filename)`, `download(bytes, contentType, filename)`, `utf8(text, contentType)`, `text(text, contentType, charset)`；`content/contentType/filename` |
| `web.adapt.StreamBody` | `of(Path)`, `of(Path, filename)`, `of(Path, contentType, filename)`, `of(InputStream, contentType[, filename])`；`open/contentType/filename/contentLength` |
| `web.adapt.MimeTypes` | `guess(path)` |
| `web.adapt.ContentDisposition` | `attachment(filename)`, `format(type, filename)` |
| `web.view.ModelAndView` | 模型 + 视图名（框架未内置模板引擎） |

## 配置对象

| 类型 | 承载节点 |
| --- | --- |
| `web.config.WebConfig` | `web`（`getMultipart()`, `getSerialization()`） |
| `web.config.MultipartConfig` | `web.multipart` |
| `web.config.SerializationConfig` | `web.serialization` |
| `web.config.ShutdownConfig` | `app.shutdown` |
| `cors.CorsConfiguration` | `web.cors` |
| `i18n.I18nConfiguration` | `web.i18n` |
| `validator.ValidatorConfiguration` | `web.validator` |
| `staticres.StaticConfiguration` | `web.static` |
| `shiro.ShiroConfiguration` | `web.security.shiro` |
| `data.mybatis.config.DataConfig` / `DataSourceConfig` / `MyBatisConfig` | `datasource` |

## 作用域值

| 类型 | API |
| --- | --- |
| `core.thread.ThreadValue<T>` | `newInstance()`, `withInitial(Supplier)`, `get/set/remove/isBound`, `runWhere(value, Runnable)`, `callWhere(value, Callable)`, `scope()`, `scopedValueAvailable()`, `backend()` |
| `ThreadValue.Scope` | `with(ThreadValue<T>, T)`, `run(Runnable)`, `call(Callable)` |

## 校验契约

| 类型 | 作用 |
| --- | --- |
| `web.validation.ArgumentValidator` | 自定义校验器接口 |
| `web.validation.CompositeArgumentValidator` | 汇总全部校验器 |
| `web.validation.ValidationError` | 单条违规 |
| `web.validation.ValidationException` | 携带违规列表 |
| `web.multipart.MultipartException` | 上传解析/超限异常 |

## AOP 与事务

| 类型 | 作用 |
| --- | --- |
| `aop.advice.AnnotationAdvice` | 自定义注解切面接口（`annotationType()`, `invoke(Invocation)`, `order()`） |
| `aop.advice.Invocation` | `proceed()`, `getAnnotation(Class)` |
| `aop.tx.TransactionManager` / `AbstractTransactionManager` | 事务管理 |
| `aop.tx.TransactionStatus` / `TransactionDefinition` | 状态与定义 |
| `aop.aspect.SecurityContext` / `AccessDeniedException` | 方法级安全 |

## 日志与工具

| 类型 | 作用 |
| --- | --- |
| `core.log.Log` / `LogFactory` | 日志门面，`getLog(Class)` |
| `core.convert.ConversionService` / `DefaultConversionService` | 类型转换 |
| `core.source.Resource` / `ClassPathResource` / `ResourceLoader` | 资源加载 |
| `core.tool.PlaceholderResolver` | 占位符解析（含覆盖栈） |
| `core.tool.SizeUtils` | `1MB` 之类大小解析 |
| `core.tool.StringUtils` / `Assert` / `AnnotationUtils` | 通用工具 |

## 数据对象与分页

| 类型 | API |
| --- | --- |
| `data.page.PageRequest` | `of`、`first`、`next`、`previous`、`withPage`、`withSize`、`withSort`、`offset`、`limit`、`endOffset`、`getSort` |
| `data.page.Paging` | `offset`、`totalPages`、`clampPage`、`lastOffset`、`window`、`slice`、`sort` |
| `data.page.Page<T>` | `of`、`empty`、`getContent`、`getTotal`、`getTotalPages`、`getNavPages`、`hasNext`、`hasPrevious`、`map` |
| `data.page.Sort` / `Order` / `Direction` | `parse`、`by`、`and`、`getOrders`、`getDirection`、`from` |
| `data.result.QueryResult<T>` | `of`、`empty`、`withMetadata`、`withElapsedMillis`、`asPage`、`map`、`getRows` |
| `data.mybatis.page.PageQuery` | `query`（可指定数据源以复用事务会话） |
| `data.mybatis.page.OrderBy` | `of`（白名单，可选兜底唯一键） |

完整契约见 [数据对象与分页](/zh/guide/data/data-objects)。

## WebSocket

| 类型 | API |
| --- | --- |
| `web.pipeline.ChannelPipelineCustomizer` | `customize(pipeline, businessPool)`、`order` |
| `websocket.WebSocketHandler` | `getPath`、`matches`、`onOpen`、`onMessage`、`onClose`、`onError` |
| `websocket.WebSocketSession` | `getId`、`getPath`、`getUri`、`getSubprotocol`、`getHeaders`、`getAttributes`、`send`、`ping`、`pong`、`close` |
| `websocket.WebSocketMessage` | `of`、`getType`、`getText`、`getBytes`、`getStatusCode`、`getReason` |
| `websocket.WebSocketSessionRegistry` | `register`、`unregister`、`find`、`sessions`、`broadcast`、`sendTo`、`closeAll` |
| `websocket.WebSocketConfiguration` | `setPath`、`setSubprotocols`、`setMaxFrameSize`、`toProtocolConfig` |
| `websocket.WebSocketPipelineCustomizer` | `customize`、`getConfiguration`、`getRegistry`、`getHandlers` |

完整契约见 [WebSocket](/zh/guide/extensions/websocket)。

## 测试

| 类型 | API |
| --- | --- |
| `test.mark.TenonTest` | `basePackages()`, `properties()` |
| `test.mark.Stub` | 字段标记 |
| `test.junit.TenonExtension` | JUnit 5 扩展 |
| `test.testng.TenonTestListener` | TestNG 监听 |
| `test.http.TenonHttpServer` | `start`, `baseUri`, `url`, `get`, `postJson`, `post`, `appContext`, `server`, `close` |
| `test.context.TenonTestContext` | 测试上下文管理 |

## 下一步

- [配置项速查](/zh/reference/config)
- [注解速查](/zh/reference/annotations)
- [框架简介](/zh/guide/)
