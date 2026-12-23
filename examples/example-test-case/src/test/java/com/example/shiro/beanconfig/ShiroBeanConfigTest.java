package com.example.shiro.beanconfig;

import com.google.inject.Injector;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.tenonframework.ioc.bind.GuiceBeanFactory;
import org.tenonframework.test.context.TenonTestContext;
import org.tenonframework.test.http.TenonHttpServer;
import org.tenonframework.test.mark.TenonTest;
import org.tenonframework.web.shiro.ShiroInterceptor;

import java.net.http.HttpResponse;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies that a {@code @Bean}-declared {@code ShiroConfiguration} takes precedence over
 * {@code web.security.shiro} in config.yml, including over the HTTP filter chains.
 *
 * @author Tang
 */
@TenonTest
class ShiroBeanConfigTest {

    private static TenonHttpServer server;

    @BeforeAll
    static void startServer() {
        server = TenonHttpServer.start(ShiroBeanConfigTest.class, "com.example.shiro.beanconfig");
    }

    @AfterAll
    static void stopServer() {
        if (server != null) {
            server.close();
        }
    }

    @Test
    void beanConfigurationIsPreferred() {
        Injector injector = TenonTestContext.createInjector(ShiroBeanConfigTest.class,
                "com.example.shiro.beanconfig");
        List<ShiroInterceptor> beans = new GuiceBeanFactory(injector).getBeansOfType(ShiroInterceptor.class);
        assertEquals(1, beans.size(), "Shiro interceptor must be registered once via SPI");
        assertEquals("BEANSID", beans.get(0).getConfiguration().getSessionCookieName());
        assertTrue(beans.get(0).getConfiguration().getFilterChains().containsKey("/bean/secure"));
        assertFalse(beans.get(0).getConfiguration().getFilterChains().containsKey("/shiro/secure"));
        assertFalse(beans.get(0).pathMatcher().match("/shiro/public"));
        assertTrue(beans.get(0).pathMatcher().match("/bean/secure"));
    }

    @Test
    void beanChainAllowsAnonymousPath() throws Exception {
        HttpResponse<String> response = server.get("/bean/public");
        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("bean-public"), response.body());
    }

    @Test
    void beanChainProtectsSecurePath() throws Exception {
        HttpResponse<String> response = server.get("/bean/secure");
        assertEquals(401, response.statusCode());
        assertTrue(response.body().contains("unauthenticated"), response.body());
    }
}
