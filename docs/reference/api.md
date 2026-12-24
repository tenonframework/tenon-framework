# Core API

## Bootstrap and context

| Type | Key API |
| --- | --- |
| `org.tenonframework.app.App` | `static AppContext start(Class<?>)`, `start(Class<?>, String[])` |
| `app.AppConfig` | `getName/getPort/getEnv/getBizThreads/isVirtualThreads/getWeb/getShutdown` |
| `app.ConfigLoader` | `load()`, `loadProperties()`, `loadLogging()` |
| `context.AppContext` | Extends `BeanFactory` + `MessageSource`; `getEnvironment()`, `publishEvent(event)`, `injectMembers(obj)` |
| `context.ConfigurableAppContext` | Additionally `refresh()`, `close()`; held only by the bootstrap layer |
| `context.env.Environment` | `getProperty(key)`, `getProperty(key, default)`, `resolvePlaceholders(text)` |
| `context.event.ApplicationEvent` | `getTimestamp()`; subclass `ContextRefreshedEvent` |
| `context.event.ApplicationListener<E>` | `onApplicationEvent(E)`, `getEventType()` |
| `context.message.MessageSource` | `getMessage(code, args, locale)`, `getMessage(code, args, defaultMessage, locale)` |
| `ioc.bind.BeanFactory` | `getBean(Class)`, `getBean(String)`, `getBeansOfType(Class)`, `containsBean(String)` |
| `ioc.bind.TenonModuleProvider` | `getModule()`, `order()` (`ServiceLoader` SPI) |

## Web contracts

| Type | Key API |
| --- | --- |
| `web.Context` | `request()`, `response()`, `static current()` |
| `web.Request` | `method/path/uri/protocol/contentType`, `remoteAddress/realIp`, `isGet/isPost`, `query/queryParams`, `header/headers`, `cookies`, `isMultipart/formFields/formField/files/file/files()`, `pathParam`, `body`, `stream`, `attribute/setAttribute` |
| `web.Response` | `status()/status(int)`, `header()/header(name,value)/headers()`, `body()/body(Object)/hasBody()`, `redirect(location)` |
| `web.UploadedFile` | `name/originalName/contentType/size/isEmpty`, `bytes`, `inputStream`, `transferTo(File)`, `delete` |
| `web.TenonServer` | Multiple constructors; `startAsync()`, `boundPort()`, `stop()`; `DEFAULT_DRAIN_TIMEOUT_SECONDS` |
| `web.filter.RequestFilter` | `pathMatcher()`, `matches(Request)`, `filter(Context)`, `order()` |
| `web.intercept.Interceptor` | `pathMatcher()`, `matches(Context, Route)`, `beforeHandle`, `afterHandle`, `finalProcess`, `order()` |
| `web.route.PathMatcher` | `build()`, `include(...)`/`exclude(...)` (varargs or Collection), `match(path)`, `getIncludes/getExcludes`, `static antMatch(pattern, path)` |
| `web.route.Route` | `getHttpMethod()`, `getPath()`, etc. |
| `web.mark.Controller` / `web.mark.UploadFile` | Annotations |

## Response bodies and MIME

| Type | Key API |
| --- | --- |
| `web.adapt.RawBody` | `download(bytes, filename)`, `download(bytes, contentType, filename)`, `utf8(text, contentType)`, `text(text, contentType, charset)`; `content/contentType/filename` |
| `web.adapt.StreamBody` | `of(Path)`, `of(Path, filename)`, `of(Path, contentType, filename)`, `of(InputStream, contentType[, filename])`; `open/contentType/filename/contentLength` |
| `web.adapt.MimeTypes` | `guess(path)` |
| `web.adapt.ContentDisposition` | `attachment(filename)`, `format(type, filename)` |
| `web.view.ModelAndView` | Model + view name (no built-in template engine) |

## Configuration objects

| Type | Carries |
| --- | --- |
| `web.config.WebConfig` | `web` (`getMultipart()`, `getSerialization()`) |
| `web.config.MultipartConfig` | `web.multipart` |
| `web.config.SerializationConfig` | `web.serialization` |
| `web.config.ShutdownConfig` | `app.shutdown` |
| `cors.CorsConfiguration` | `web.cors` |
| `i18n.I18nConfiguration` | `web.i18n` |
| `validator.ValidatorConfiguration` | `web.validator` |
| `staticres.StaticConfiguration` | `web.static` |
| `shiro.ShiroConfiguration` | `web.security.shiro` |
| `data.mybatis.config.DataConfig` / `DataSourceConfig` / `MyBatisConfig` | `datasource` |

## Scoped values

| Type | API |
| --- | --- |
| `core.thread.ThreadValue<T>` | `newInstance()`, `withInitial(Supplier)`, `get/set/remove/isBound`, `runWhere(value, Runnable)`, `callWhere(value, Callable)`, `scope()`, `scopedValueAvailable()`, `backend()` |
| `ThreadValue.Scope` | `with(ThreadValue<T>, T)`, `run(Runnable)`, `call(Callable)` |

## Validation contracts

| Type | Purpose |
| --- | --- |
| `web.validation.ArgumentValidator` | Custom validator interface |
| `web.validation.CompositeArgumentValidator` | Aggregates all validators |
| `web.validation.ValidationError` | A single violation |
| `web.validation.ValidationException` | Carries the violation list |
| `web.multipart.MultipartException` | Upload parsing / limit exception |

## AOP and transactions

| Type | Purpose |
| --- | --- |
| `aop.advice.AnnotationAdvice` | Custom annotation aspect interface (`annotationType()`, `invoke(Invocation)`, `order()`) |
| `aop.advice.Invocation` | `proceed()`, `getAnnotation(Class)` |
| `aop.tx.TransactionManager` / `AbstractTransactionManager` | Transaction management |
| `aop.tx.TransactionStatus` / `TransactionDefinition` | Status and definition |
| `aop.aspect.SecurityContext` / `AccessDeniedException` | Method-level security |

## Logging and utilities

| Type | Purpose |
| --- | --- |
| `core.log.Log` / `LogFactory` | Logging facade, `getLog(Class)` |
| `core.convert.ConversionService` / `DefaultConversionService` | Type conversion |
| `core.source.Resource` / `ClassPathResource` / `ResourceLoader` | Resource loading |
| `core.tool.PlaceholderResolver` | Placeholder resolution (with override stack) |
| `core.tool.SizeUtils` | Parse sizes like `1MB` |
| `core.tool.StringUtils` / `Assert` / `AnnotationUtils` | General utilities |

## Data objects and paging

| Type | API |
| --- | --- |
| `data.page.PageRequest` | `of`, `first`, `next`, `previous`, `withPage`, `withSize`, `withSort`, `offset`, `limit`, `endOffset`, `getSort` |
| `data.page.Paging` | `offset`, `totalPages`, `clampPage`, `lastOffset`, `window`, `slice`, `sort` |
| `data.page.Page<T>` | `of`, `empty`, `getContent`, `getTotal`, `getTotalPages`, `getNavPages`, `hasNext`, `hasPrevious`, `map` |
| `data.page.Sort` / `Order` / `Direction` | `parse`, `by`, `and`, `getOrders`, `getDirection`, `from` |
| `data.result.QueryResult<T>` | `of`, `empty`, `withMetadata`, `withElapsedMillis`, `asPage`, `map`, `getRows` |
| `data.mybatis.page.PageQuery` | `query` (with or without an active datasource session) |
| `data.mybatis.page.OrderBy` | `of` (whitelist, optional tie breaker) |

See [Data objects and paging](/guide/data/data-objects) for the full contract.

## WebSocket

| Type | API |
| --- | --- |
| `web.pipeline.ChannelPipelineCustomizer` | `customize(pipeline, businessPool)`, `order` |
| `websocket.WebSocketHandler` | `getPath`, `matches`, `onOpen`, `onMessage`, `onClose`, `onError` |
| `websocket.WebSocketSession` | `getId`, `getPath`, `getUri`, `getSubprotocol`, `getHeaders`, `getAttributes`, `send`, `ping`, `pong`, `close` |
| `websocket.WebSocketMessage` | `of`, `getType`, `getText`, `getBytes`, `getStatusCode`, `getReason` |
| `websocket.WebSocketSessionRegistry` | `register`, `unregister`, `find`, `sessions`, `broadcast`, `sendTo`, `closeAll` |
| `websocket.WebSocketConfiguration` | `setPath`, `setSubprotocols`, `setMaxFrameSize`, `toProtocolConfig` |
| `websocket.WebSocketPipelineCustomizer` | `customize`, `getConfiguration`, `getRegistry`, `getHandlers` |

See [WebSocket](/guide/extensions/websocket) for the full contract.

## Testing

| Type | API |
| --- | --- |
| `test.mark.TenonTest` | `basePackages()`, `properties()` |
| `test.mark.Stub` | Field marker |
| `test.junit.TenonExtension` | JUnit 5 extension |
| `test.testng.TenonTestListener` | TestNG listener |
| `test.http.TenonHttpServer` | `start`, `baseUri`, `url`, `get`, `postJson`, `post`, `appContext`, `server`, `close` |
| `test.context.TenonTestContext` | Test context management |

## Next steps

- [Configuration keys](/reference/config)
- [Annotations](/reference/annotations)
- [Introduction](/guide/)
