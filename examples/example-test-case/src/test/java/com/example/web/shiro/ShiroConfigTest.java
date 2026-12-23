package com.example.web.shiro;

import com.google.inject.AbstractModule;
import com.google.inject.Guice;
import com.google.inject.Injector;
import org.apache.shiro.mgt.DefaultSecurityManager;
import org.apache.shiro.mgt.SecurityManager;
import org.apache.shiro.realm.Realm;
import org.apache.shiro.realm.SimpleAccountRealm;
import org.junit.jupiter.api.Test;
import org.tenonframework.web.shiro.ShiroChainRule;
import org.tenonframework.web.shiro.ShiroConfigLoader;
import org.tenonframework.web.shiro.ShiroConfiguration;
import org.tenonframework.web.shiro.ShiroInterceptor;
import org.tenonframework.web.shiro.ShiroSecurityManagerFactory;
import org.tenonframework.web.shiro.YamlRealm;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for the YAML Shiro configuration, chain rule parsing and {@code @Bean} precedence.
 *
 * @author Tang
 */
class ShiroConfigTest {

    @Test
    void loadsYamlUsersRolesAndChainsInOrder() {
        ShiroConfiguration config = ShiroConfigLoader.load();
        assertTrue(config.isEnabled());
        assertEquals("TENONSESSIONID", config.getSessionCookieName());
        assertEquals(3, config.getUsers().size());
        assertNotNull(config.findUser("admin"));
        assertEquals("secret", config.findUser("alice").getPassword());
        assertEquals(Arrays.asList("admin"), config.findUser("admin").getRoles());
        assertEquals(Arrays.asList("user:*", "system:*"), config.getRoles().get("admin"));

        List<String> patterns = new ArrayList<>(config.getFilterChains().keySet());
        assertEquals("/shiro/public", patterns.get(0));
        assertEquals("/shiro/**", patterns.get(patterns.size() - 1));
        assertEquals("anon", config.getFilterChains().get("/shiro/public").get(0).getName());
        assertEquals(2, config.getFilterChains().get("/shiro/admin").size());
    }

    @Test
    void parsesBracketedRulesWithoutSplittingArguments() {
        List<ShiroChainRule> rules = ShiroChainRule.parse(
                "authc, roles[admin,ops], perms[user:read,user:write]");
        assertEquals(3, rules.size());
        assertEquals(ShiroChainRule.AUTHC, rules.get(0).getName());
        assertEquals(ShiroChainRule.ROLES, rules.get(1).getName());
        assertEquals(Arrays.asList("admin", "ops"), rules.get(1).getValues());
        assertEquals(ShiroChainRule.PERMS, rules.get(2).getName());
        assertEquals(Arrays.asList("user:read", "user:write"), rules.get(2).getValues());
        assertTrue(ShiroChainRule.parse(null).isEmpty());
    }

    @Test
    void resolvesRoleAndDirectPermissions() {
        ShiroConfiguration config = ShiroConfigLoader.load();
        assertEquals(Arrays.asList("user:read", "report:export"),
                config.findUser("alice").resolvePermissions(config));
        assertTrue(config.findUser("bob").resolvePermissions(config).isEmpty());
        assertEquals(Arrays.asList("user:*", "system:*"),
                config.findUser("admin").resolvePermissions(config));
    }

    @Test
    void beanConfigurationIsPreferred() {
        ShiroConfiguration bean = new ShiroConfiguration().setEnabled(false)
                .addFilterChain("/bean/**", "anon");
        Injector injector = Guice.createInjector(new AbstractModule() {
            @Override
            protected void configure() {
                bind(ShiroConfiguration.class).toInstance(bean);
            }
        });
        assertSame(bean, ShiroSecurityManagerFactory.resolveConfiguration(injector));
    }

    @Test
    void beanRealmReplacesYamlRealm() {
        SimpleAccountRealm realm = new SimpleAccountRealm();
        realm.addAccount("custom", "pwd");
        Injector injector = Guice.createInjector(new AbstractModule() {
            @Override
            protected void configure() {
                bind(Realm.class).toInstance(realm);
            }
        });
        SecurityManager manager = ShiroSecurityManagerFactory.create(injector, new ShiroConfiguration());
        assertTrue(manager instanceof DefaultSecurityManager);
        assertEquals(1, ((DefaultSecurityManager) manager).getRealms().size());
        assertSame(realm, ((DefaultSecurityManager) manager).getRealms().iterator().next());
    }

    @Test
    void beanSecurityManagerIsUsedAsIs() {
        SecurityManager bean = new DefaultSecurityManager(new SimpleAccountRealm());
        Injector injector = Guice.createInjector(new AbstractModule() {
            @Override
            protected void configure() {
                bind(SecurityManager.class).toInstance(bean);
            }
        });
        assertSame(bean, ShiroSecurityManagerFactory.create(injector, new ShiroConfiguration()));
    }

    @Test
    void interceptorMatcherOnlyCoversConfiguredChains() {
        ShiroConfiguration config = new ShiroConfiguration()
                .addFilterChain("/shiro/**", "authc");
        ShiroInterceptor interceptor = new ShiroInterceptor(config,
                new DefaultSecurityManager(new YamlRealm(config)));
        assertNotNull(interceptor.pathMatcher());
        assertTrue(interceptor.pathMatcher().match("/shiro/secure"));
        assertFalse(interceptor.pathMatcher().match("/cors/anything"));
        assertEquals(Integer.MIN_VALUE + 50, interceptor.order());
    }

    @Test
    void emptyChainConfigurationIsANoOp() {
        ShiroConfiguration config = new ShiroConfiguration();
        ShiroInterceptor interceptor = new ShiroInterceptor(config,
                new DefaultSecurityManager(new YamlRealm(config)));
        assertEquals(null, interceptor.pathMatcher());
        assertTrue(interceptor.getConfiguration().getFilterChains().isEmpty());
        Map<String, List<ShiroChainRule>> chains = interceptor.getConfiguration().getFilterChains();
        assertTrue(chains.isEmpty());
    }
}
