---
layout: home

hero:
  name: Tenon Framework
  text: 轻量级 Java Web 框架
  tagline: Guice 7 + Undertow / Tomcat + Jakarta RESTful Web Services 4.0，从一份 config.yml 启动。
  image:
    src: /logo.svg
    alt: Tenon Framework
  actions:
    - theme: brand
      text: 快速开始
      link: /zh/guide/getting-started
    - theme: alt
      text: 架构与模块
      link: /zh/guide/architecture
    - theme: alt
      text: 配置项速查
      link: /zh/reference/config

features:
  - icon: ⚡
    title: 高性能网络层
    details: Undertow / Tomcat 工作线程直接执行共享 MVC 分发器，并发由容器管理，支持优雅停机与流式响应。
    link: /zh/guide/web/shutdown
  - icon: 🧩
    title: 轻量 IOC / AOP
    details: 基于 Guice 的组件扫描、@Bean 工厂方法、四种条件装配、生命周期回调，以及纯方法拦截式 AOP（无需 javaagent）。
    link: /zh/guide/ioc
  - icon: 🌐
    title: JAX-RS 风格 MVC
    details: Jakarta RESTful Web Services 4.0 注解路由、参数绑定、Request/Response/Context、过滤器与拦截器链。
    link: /zh/guide/web/mvc
  - icon: 📦
    title: 按需扩展
    details: CORS、i18n、参数校验、静态资源、Shiro 安全、MyBatis 多数据源通过 SPI 自动装配，加依赖即用。
    link: /zh/guide/extensions/
  - icon: 🛠️
    title: 配置即一切
    details: config.yml 与 config-<app.env>.yml 深度合并，支持外部 -Dconfig.path / --config.path、${占位符}、默认值、嵌套占位符，以及环境变量 / JVM 参数 / CLI / 测试属性覆盖。
    link: /zh/guide/configuration
  - icon: 🧵
    title: 结构化作用域值
    details: Java 25 使用 ScopedValue，Java 17–24 自动降级 ThreadLocal，请求级状态不会在容器线程池间泄漏。
    link: /zh/guide/thread-value
---

## 一句话认识 Tenon

Tenon 把 **Guice 的装配能力** 和 **可插拔的 Undertow / Tomcat HTTP 服务** 拼在一起，用一份 `config.yml` 驱动，提供 JAX-RS 风格的 MVC 开发体验。编译基线为 Java 17，推荐运行在 Java 25 上。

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

## 文档导航

| 想做什么 | 去哪一章 |
| --- | --- |
| 第一次运行、写第一个接口 | [快速开始](/zh/guide/getting-started) |
| 了解模块划分与依赖关系 | [架构与模块](/zh/guide/architecture) |
| 写 `config.yml`、做环境覆盖 | [配置体系](/zh/guide/configuration) |
| 装配 Bean、条件创建、生命周期 | [IOC 与依赖注入](/zh/guide/ioc) |
| 事务、权限、自定义注解切面 | [AOP 与事务](/zh/guide/aop) |
| 路由、参数绑定、上传下载 | [Web 层](/zh/guide/web/mvc) |
| 接入 CORS / i18n / 校验 / 静态资源 / Shiro | [扩展模块](/zh/guide/extensions/) |
| 多数据源与 XML/注解 SQL | [MyBatis 多数据源](/zh/guide/data/mybatis) |
| 写单测与 HTTP 集成测试 | [测试](/zh/guide/testing) |
| 查配置项 / 注解 / API | [参考手册](/zh/reference/config) |

> 本站使用 [VitePress](https://vitepress.dev/) 构建。本地预览：`cd docs && npm install && npm run docs:dev`。
