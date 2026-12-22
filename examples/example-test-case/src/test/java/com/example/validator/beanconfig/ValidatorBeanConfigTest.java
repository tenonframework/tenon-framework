package com.example.validator.beanconfig;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.inject.Injector;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.tenonframework.ioc.bind.GuiceBeanFactory;
import org.tenonframework.test.context.TenonTestContext;
import org.tenonframework.test.http.TenonHttpServer;
import org.tenonframework.test.mark.TenonTest;
import org.tenonframework.web.validation.ArgumentValidator;
import org.tenonframework.web.validator.Jsr303ArgumentValidator;
import org.tenonframework.web.validator.ValidatorConfiguration;

import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies that a {@code @Bean}-declared {@link ValidatorConfiguration} takes precedence over
 * {@code web.validator} in config.yml and that fail-fast limits the reported violations.
 *
 * @author Tang
 */
@TenonTest
class ValidatorBeanConfigTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static TenonHttpServer server;

    @BeforeAll
    static void startServer() {
        server = TenonHttpServer.start(ValidatorBeanConfigTest.class,
                "com.example.validator.beanconfig", "com.example.validator.web");
    }

    @AfterAll
    static void stopServer() {
        if (server != null) {
            server.close();
        }
    }

    @Test
    void beanConfigurationIsPreferred() {
        Injector injector = TenonTestContext.createInjector(ValidatorBeanConfigTest.class,
                "com.example.validator.beanconfig", "com.example.validator.web");
        ValidatorConfiguration config = injector.getInstance(ValidatorConfiguration.class);
        assertTrue(config.isFailFast());
        List<ArgumentValidator> validators =
                new GuiceBeanFactory(injector).getBeansOfType(ArgumentValidator.class);
        assertEquals(1, validators.size());
        Jsr303ArgumentValidator validator = (Jsr303ArgumentValidator) validators.get(0);
        assertTrue(validator.getConfiguration().isFailFast());
    }

    @Test
    void failFastReturnsSingleViolation() throws Exception {
        HttpResponse<String> response = server.postJson("/validate/user",
                "{\"name\":\"\",\"age\":10}");
        assertEquals(400, response.statusCode());
        Map<?, ?> body = MAPPER.readValue(response.body(), Map.class);
        List<?> violations = (List<?>) body.get("violations");
        assertEquals(1, violations.size());
    }
}
