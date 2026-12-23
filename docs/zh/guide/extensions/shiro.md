# Shiro 安全

`tenon-web-security-shiro` 集成 **Apache Shiro 3.0.2**，通过 SPI 自注册（order 54），支持 YAML 声明用户、角色与 URL 过滤链。

::: info 为什么是 Interceptor
Tenon 的 `RequestFilter` 跑在 Netty 事件循环，控制器跑在独立业务池。Shiro 的 `Subject` 依赖线程本地 `ThreadContext`，所以集成实现为 **`Interceptor`**：在控制器线程上创建并绑定 `Subject`，`SecurityUtils.getSubject()` 才能在业务代码里用；`finalProcess` 中清理全部 `ThreadContext` 状态，避免线程池复用串号。
:::

## YAML 配置

```yaml
web:
  security:
    shiro:
      enabled: true
      login-url: /login
      unauthorized-url: /403
      session-cookie-name: TENONSESSIONID
      session-timeout: 1800000
      users:
        - username: admin
          password: admin123
          roles: [admin]
        - username: alice
          password: secret
          roles: [user]
          permissions: [report:export]
      roles:
        admin: [user:*, system:*]
        user: [user:read]
      filter-chains:
        /login: anon
        /public/**: anon
        /logout: logout
        /admin/**: authc, roles[admin]
        /api/**: authc, perms[user:read]
        /**: authc
```

也接受更短的 `web.shiro` 别名。

| 键 | 默认值 | 说明 |
| --- | --- | --- |
| `enabled` | `true` | 开关 |
| `login-url` | null | 未登录时重定向地址（不设则返回 401 JSON） |
| `unauthorized-url` | null | 无权限时重定向地址（不设则返回 403 JSON） |
| `session-cookie-name` | `TENONSESSIONID` | 会话 cookie 名 |
| `session-timeout` | `1800000`（30 分钟） | 会话超时（毫秒） |
| `users` | 空 | 明文账号列表，含 `username` / `password` / `roles` / `permissions` |
| `roles` | 空 | 角色 → 权限字符串映射 |
| `filter-chains` | 空 | 有序的 Ant 路径 → 规则映射 |

## 过滤链规则

`filter-chains` 是**有序、首个匹配胜出**的映射，值为逗号分隔规则（`ShiroChainRule` 解析）：

| 规则 | 含义 |
| --- | --- |
| `anon` | 匿名可访问 |
| `authc` | 需已认证 |
| `user` | 需已认证或 remember-me |
| `guest` | 必须未认证 |
| `logout` | 终止会话并让 cookie 过期 |
| `roles[admin,ops]` | 需具备所列角色 |
| `perms[user:read,report:export]` | 需具备所列权限 |

权限支持 Shiro 通配符语法，`roles` 里写 `user:*` 即可覆盖 `user:read`、`user:write`。

::: tip 无 filter-chains 时
拦截器是 no-op——只加依赖不会改变现有路由行为。
:::

## 登录与会话

Shiro 原生会话通过 `session-cookie-name` 的 cookie 桥接到 HTTP：登录写 `Set-Cookie`，后续请求用该 session id 重建 Subject。

```java
@POST @Path("/login")
public Map<String, Object> login(LoginForm form) {
    SecurityUtils.getSubject().login(
            new UsernamePasswordToken(form.username, form.password));
    return Collections.singletonMap("status", "ok");
}
```

```bash
curl -c cookies.txt -H 'Content-Type: application/json' \
     -d '{"username":"admin","password":"admin123"}' \
     http://localhost:8080/login
curl -b cookies.txt http://localhost:8080/admin/panel
```

被拒绝的请求返回 `401` / `403` JSON 错误；配置了 `login-url` / `unauthorized-url` 时改为重定向。`logout` 规则会停止会话并让 cookie 过期。

## @Bean 配置（优先）

```java
@Config
public class SecurityBeans {
    @Bean
    public ShiroConfiguration shiro() {
        return new ShiroConfiguration()
                .setEnabled(true)
                .setSessionCookieName("MYSESSIONID")
                .addUser(new ShiroConfiguration.UserDefinition("admin", "admin123", "admin"))
                .addRole("admin", List.of("user:*", "system:*"))
                .addFilterChain("/admin/**", "authc, roles[admin]")
                .addFilterChain("/**", "authc");
    }
}
```

`@Bean` 覆盖链（优先级从高到低）：

```text
SecurityManager  >  Realm  >  CredentialsMatcher  >  YamlRealm
```

即贡献完整的 `@Bean SecurityManager` 会完全接管；只贡献 `@Bean Realm` 则替换 YAML 中的用户/角色来源；只贡献 `@Bean CredentialsMatcher` 则替换 `YamlRealm` 的 `SimpleCredentialsMatcher`。

## 生产建议

| 项 | 建议 |
| --- | --- |
| 口令 | YAML realm 用 `SimpleCredentialsMatcher` 比对**明文**，仅适合示例；生产用 `@Bean Realm` + 加盐哈希的 `CredentialsMatcher` |
| 会话 | 原生会话是内存 `MemorySessionDAO`；集群部署通过自定义 `SecurityManager` 接入分布式 `SessionDAO` |
| 作用范围 | 作为 Interceptor，过滤链只作用于**匹配到的控制器路由**；被 `RequestFilter` 短路的静态资源不走过滤链 |
| 与 AOP 鉴权 | 可与 `@RequiresRole` 方法级鉴权叠加，两套机制独立 |

## 相关类型

`ShiroConfiguration`、`ShiroConfigLoader`、`ShiroChainRule`、`YamlRealm`、`ShiroSecurityManagerFactory`、`ShiroInterceptor`、`ShiroModule`、`ShiroModuleProvider`。

## 下一步

- [AOP 与事务](/zh/guide/aop)（方法级 `@RequiresRole`）
- [扩展机制总览](/zh/guide/extensions/)
- [配置项速查](/zh/reference/config)
