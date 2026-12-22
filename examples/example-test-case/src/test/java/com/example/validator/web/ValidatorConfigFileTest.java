package com.example.validator.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.tenonframework.test.http.TenonHttpServer;
import org.tenonframework.test.mark.TenonTest;
import org.tenonframework.web.validator.ValidatorConfigLoader;
import org.tenonframework.web.validator.ValidatorConfiguration;

import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies JSR-303 validation wired through config.yml, including i18n messages for violations.
 *
 * @author Tang
 */
@TenonTest
class ValidatorConfigFileTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static TenonHttpServer server;

    @BeforeAll
    static void startServer() {
        server = TenonHttpServer.start(ValidatorConfigFileTest.class, "com.example.validator.web");
    }

    @AfterAll
    static void stopServer() {
        if (server != null) {
            server.close();
        }
    }

    @Test
    void configLoaderReadsValidatorSection() {
        ValidatorConfiguration config = ValidatorConfigLoader.load();
        assertTrue(config.isEnabled());
        assertFalse(config.isFailFast());
        assertTrue(config.getGroups().isEmpty());
    }

    @Test
    void invalidBodyReturnsAllViolationsInChinese() throws Exception {
        HttpResponse<String> response = server.postJson("/validate/user",
                "{\"name\":\"\",\"age\":10}");
        assertEquals(400, response.statusCode());
        Map<?, ?> body = MAPPER.readValue(response.body(), Map.class);
        assertEquals("validation failed", body.get("error"));
        List<?> violations = (List<?>) body.get("violations");
        assertEquals(2, violations.size());
        Map<?, ?> nameError = violationByCode(violations, "NotBlank");
        assertEquals("用户名不能为空", nameError.get("message"));
        assertTrue(String.valueOf(nameError.get("field")).contains("name"));
        Map<?, ?> ageError = violationByCode(violations, "Min");
        assertEquals("年龄必须大于等于 18", ageError.get("message"));
        assertTrue(String.valueOf(ageError.get("field")).contains("age"));
    }

    @Test
    void invalidBodyUsesEnglishLocaleFromQueryParam() throws Exception {
        HttpResponse<String> response = server.postJson("/validate/user?lang=en-US",
                "{\"name\":\"\",\"age\":10}");
        assertEquals(400, response.statusCode());
        Map<?, ?> body = MAPPER.readValue(response.body(), Map.class);
        List<?> violations = (List<?>) body.get("violations");
        assertEquals(2, violations.size());
        Map<?, ?> nameError = violationByCode(violations, "NotBlank");
        assertEquals("Name must not be blank", nameError.get("message"));
        Map<?, ?> ageError = violationByCode(violations, "Min");
        assertEquals("Age must be at least 18", ageError.get("message"));
    }

    @Test
    void validBodyPassesValidation() throws Exception {
        HttpResponse<String> response = server.postJson("/validate/user",
                "{\"name\":\"Tom\",\"age\":20}");
        assertEquals(200, response.statusCode());
        Map<?, ?> body = MAPPER.readValue(response.body(), Map.class);
        assertEquals("Tom", body.get("name"));
        assertEquals(20, body.get("age"));
    }

    private static Map<?, ?> violationByCode(List<?> violations, String code) {
        for (Object item : violations) {
            Map<?, ?> violation = (Map<?, ?>) item;
            if (code.equals(violation.get("code"))) {
                return violation;
            }
        }
        throw new AssertionError("No violation with code " + code);
    }
}
