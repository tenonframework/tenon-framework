# Shiro security

`tenon-web-security-shiro` integrates **Apache Shiro 3.0.2**, self-registers through SPI (order 54), and supports declaring users, roles and URL filter chains in YAML.

::: info Why an Interceptor
Tenon's `RequestFilter` runs on the Netty event loop while controllers run on a separate business pool. Shiro's `Subject` relies on the thread-local `ThreadContext`, so the integration is an **`Interceptor`**: it creates and binds the `Subject` on the controller thread so `SecurityUtils.getSubject()` works in business code, and clears all `ThreadContext` state in `finalProcess` to prevent cross-request leakage when threads are reused.
:::

## YAML configuration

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

The shorter `web.shiro` alias is also accepted.

| Key | Default | Description |
| --- | --- | --- |
| `enabled` | `true` | Switch |
| `login-url` | null | Redirect address when not logged in (401 JSON when unset) |
| `unauthorized-url` | null | Redirect address when unauthorized (403 JSON when unset) |
| `session-cookie-name` | `TENONSESSIONID` | Session cookie name |
| `session-timeout` | `1800000` (30 min) | Session timeout in milliseconds |
| `users` | empty | Plaintext account list with `username` / `password` / `roles` / `permissions` |
| `roles` | empty | Role → permission string mapping |
| `filter-chains` | empty | Ordered Ant path → rule mapping |

## Filter chain rules

`filter-chains` is an **ordered, first-match-wins** map whose values are comma-separated rules (parsed by `ShiroChainRule`):

| Rule | Meaning |
| --- | --- |
| `anon` | Anonymous access allowed |
| `authc` | Authenticated required |
| `user` | Authenticated or remember-me |
| `guest` | Must not be authenticated |
| `logout` | Terminate the session and expire the cookie |
| `roles[admin,ops]` | Requires the listed roles |
| `perms[user:read,report:export]` | Requires the listed permissions |

Permissions support Shiro wildcard syntax; writing `user:*` in `roles` covers `user:read`, `user:write` and so on.

::: tip With no filter-chains
The interceptor is a no-op — adding the dependency alone does not change existing routing behavior.
:::

## Login and session

Native Shiro sessions are bridged to HTTP through the `session-cookie-name` cookie: login writes `Set-Cookie`, and later requests rebuild the Subject from that session id.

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

Rejected requests return `401` / `403` JSON errors; configuring `login-url` / `unauthorized-url` switches to redirects. The `logout` rule stops the session and expires the cookie.

## @Bean configuration (takes priority)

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

`@Bean` override chain (highest to lowest priority):

```text
SecurityManager  >  Realm  >  CredentialsMatcher  >  YamlRealm
```

Contributing a full `@Bean SecurityManager` takes over completely; contributing only a `@Bean Realm` replaces the YAML user/role source; contributing only a `@Bean CredentialsMatcher` replaces `YamlRealm`'s `SimpleCredentialsMatcher`.

## Production recommendations

| Item | Recommendation |
| --- | --- |
| Passwords | The YAML realm compares **plaintext** with `SimpleCredentialsMatcher` and is only suitable for examples; in production use a `@Bean Realm` with a salted-hash `CredentialsMatcher` |
| Sessions | Native sessions use in-memory `MemorySessionDAO`; for clustered deployment plug in a distributed `SessionDAO` via a custom `SecurityManager` |
| Scope | As an Interceptor, the filter chain only applies to **matched controller routes**; static resources short-circuited by a `RequestFilter` bypass it |
| With AOP authorization | Can be combined with method-level `@RequiresRole`; the two mechanisms are independent |

## Related types

`ShiroConfiguration`, `ShiroConfigLoader`, `ShiroChainRule`, `YamlRealm`, `ShiroSecurityManagerFactory`, `ShiroInterceptor`, `ShiroModule`, `ShiroModuleProvider`.

## Next steps

- [AOP and transactions](/guide/aop) (method-level `@RequiresRole`)
- [Extension overview](/guide/extensions/)
- [Configuration keys](/reference/config)
