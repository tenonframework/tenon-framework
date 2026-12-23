---
layout: home

hero:
  name: Tenon Framework
  text: Lightweight Java web framework
  tagline: Guice 7 + Netty 4 + Jakarta RESTful Web Services 4.0. No Spring. Started from a single config.yml.
  image:
    src: /logo.svg
    alt: Tenon Framework
  actions:
    - theme: brand
      text: Quick start
      link: /guide/getting-started
    - theme: alt
      text: Architecture
      link: /guide/architecture
    - theme: alt
      text: Configuration keys
      link: /reference/config

features:
  - icon: ⚡
    title: High-performance network layer
    details: Netty 4 event loops handle the protocol, an isolated business pool (virtual threads optional) with Semaphore-based limiting, graceful shutdown and streaming responses.
    link: /guide/web/shutdown
  - icon: 🧩
    title: Lightweight IOC / AOP
    details: Guice-based classpath scanning, @Bean factory methods, four conditional wiring strategies, lifecycle callbacks, and pure method-interceptor AOP without a javaagent.
    link: /guide/ioc
  - icon: 🌐
    title: JAX-RS style MVC
    details: Jakarta RESTful Web Services 4.0 annotated routing, argument binding, Request/Response/Context, filter and interceptor chains.
    link: /guide/web/mvc
  - icon: 📦
    title: Opt-in extensions
    details: CORS, i18n, validation, static resources, Shiro security and MyBatis multi-datasource auto-wire through SPI. Add the dependency and it just works.
    link: /guide/extensions/
  - icon: 🛠️
    title: Configuration is everything
    details: A single config.yml with ${placeholders}, defaults, nested placeholders, plus overrides from environment variables, JVM properties, CLI args and test properties.
    link: /guide/configuration
  - icon: 🧵
    title: Structured scoped values
    details: ScopedValue on Java 25, automatic ThreadLocal fallback on Java 17–24. Request state never leaks across pooled or virtual threads.
    link: /guide/thread-value
---

## Tenon in one paragraph

Tenon combines **Guice's wiring** with **Netty's networking**, driven by a single `config.yml`, to deliver a JAX-RS style MVC experience. It does not depend on Spring. The compile baseline is Java 17 and Java 25 is the recommended runtime.

```java
public class Main {
    public static void main(String[] args) {
        App.start(Main.class, args);
    }
}

@Controller
@Path("/users")
public class UserController {
    @Inject private UserService userService;

    @GET @Path("/{id}")
    public User get(@PathParam("id") long id) {
        return userService.find(id);
    }
}
```

## Documentation map

| Goal | Chapter |
| --- | --- |
| First run and first endpoint | [Quick start](/guide/getting-started) |
| Module layout and dependencies | [Architecture](/guide/architecture) |
| Write `config.yml`, environment overrides | [Configuration](/guide/configuration) |
| Wire beans, conditional creation, lifecycle | [IOC and DI](/guide/ioc) |
| Transactions, roles, custom annotation aspects | [AOP and transactions](/guide/aop) |
| Routing, argument binding, upload / download | [Web layer](/guide/web/mvc) |
| Add CORS / i18n / validation / static / Shiro | [Extensions](/guide/extensions/) |
| Multi-datasource and XML / annotation SQL | [MyBatis](/guide/data/mybatis) |
| Unit and HTTP integration tests | [Testing](/guide/testing) |
| Look up config keys / annotations / API | [Reference](/reference/config) |

> Built with [VitePress](https://vitepress.dev/). Local preview: `cd docs && npm install && npm run docs:dev`.
