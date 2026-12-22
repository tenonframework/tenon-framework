package com.example.i18n.beanconfig;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.inject.Injector;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.tenonframework.ioc.bind.GuiceBeanFactory;
import org.tenonframework.test.context.TenonTestContext;
import org.tenonframework.test.http.TenonHttpServer;
import org.tenonframework.test.mark.TenonTest;
import org.tenonframework.web.filter.RequestFilter;
import org.tenonframework.web.i18n.I18nConfiguration;
import org.tenonframework.web.i18n.I18nFilter;
import org.tenonframework.web.i18n.MessageSource;

import java.net.http.HttpResponse;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies that a {@code @Bean}-declared {@link I18nConfiguration} takes precedence over the
 * {@code web.i18n} section in config.yml and drives the registered {@link I18nFilter}.
 *
 * @author Tang
 */
@TenonTest
class I18nBeanConfigTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static TenonHttpServer server;

    @BeforeAll
    static void startServer() {
        server = TenonHttpServer.start(I18nBeanConfigTest.class,
                "com.example.i18n.beanconfig", "com.example.i18n.web");
    }

    @AfterAll
    static void stopServer() {
        if (server != null) {
            server.close();
        }
    }

    @Test
    void beanConfigurationIsBoundAndPreferred() {
        Injector injector = TenonTestContext.createInjector(I18nBeanConfigTest.class,
                "com.example.i18n.beanconfig", "com.example.i18n.web");
        I18nConfiguration config = injector.getInstance(I18nConfiguration.class);
        assertEquals("en_US", config.getDefaultLocale().toString());
        MessageSource source = injector.getInstance(MessageSource.class);
        assertTrue(config == source.getConfiguration());
        assertEquals("Bean greeting, Ana",
                source.getMessage(Locale.forLanguageTag("en-US"), "greeting", "Ana"));
    }

    @Test
    void requestFilterIsRegisteredFromSpi() {
        Injector injector = TenonTestContext.createInjector(I18nBeanConfigTest.class,
                "com.example.i18n.beanconfig", "com.example.i18n.web");
        List<RequestFilter> filters = new GuiceBeanFactory(injector).getBeansOfType(RequestFilter.class);
        assertTrue(filters.stream().anyMatch(I18nFilter.class::isInstance));
        I18nFilter filter = (I18nFilter) filters.stream()
                .filter(I18nFilter.class::isInstance).findFirst().orElseThrow();
        assertEquals("en_US", filter.getMessageSource().getConfiguration().getDefaultLocale().toString());
    }

    @Test
    void httpRequestUsesBeanConfiguration() throws Exception {
        HttpResponse<String> response = server.get("/i18n/greeting?lang=en-US&name=Ana");
        Map<?, ?> body = MAPPER.readValue(response.body(), Map.class);
        assertEquals(200, response.statusCode());
        assertEquals("Bean greeting, Ana", body.get("greeting"));
        assertEquals("Bean welcome", body.get("welcome"));
    }
}
