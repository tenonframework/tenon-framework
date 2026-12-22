package com.example.i18n.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.tenonframework.test.http.TenonHttpServer;
import org.tenonframework.test.mark.TenonTest;
import org.tenonframework.web.i18n.I18nConfigLoader;
import org.tenonframework.web.i18n.I18nConfiguration;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies i18n settings, inline YAML messages, external YAML resources and per-request locale
 * resolution driven by {@code web.i18n} in config.yml.
 *
 * @author Tang
 */
@TenonTest(properties = {
        "web.i18n.messages.en_US.greeting=Hi, {0}"
})
class I18nConfigFileTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static TenonHttpServer server;
    private static HttpClient client;

    @BeforeAll
    static void startServer() {
        server = TenonHttpServer.start(I18nConfigFileTest.class, "com.example.i18n.web");
        client = HttpClient.newHttpClient();
    }

    @AfterAll
    static void stopServer() {
        if (server != null) {
            server.close();
        }
    }

    @Test
    void configLoaderReadsI18nSection() {
        I18nConfiguration config = I18nConfigLoader.load();
        assertTrue(config.isEnabled());
        assertEquals("zh_CN", config.getDefaultLocale().toString());
        assertEquals("lang", config.getLocaleParameter());
        assertEquals("Accept-Language", config.getLocaleHeader());
        assertTrue(config.getSupportedLocales().stream()
                .anyMatch(locale -> "en_US".equals(locale.toString())));
        assertTrue(config.getMessages().containsKey(config.getDefaultLocale()));
        assertTrue(config.getMessages().get(config.getDefaultLocale()).containsKey("from.resource"));
        assertEquals("Hi, {0}", config.getMessages().get(
                I18nConfiguration.parseLocale("en-US")).get("greeting"));
    }

    @Test
    void localeParameterOverridesDefaultLocale() throws Exception {
        HttpResponse<String> response = client.send(
                HttpRequest.newBuilder(URI.create(server.url("/i18n/greeting?lang=en-US&name=Tenon")))
                        .GET().build(),
                HttpResponse.BodyHandlers.ofString());
        Map<?, ?> body = MAPPER.readValue(response.body(), Map.class);
        assertEquals(200, response.statusCode());
        assertEquals("en-US", body.get("locale"));
        assertEquals("Hi, Tenon", body.get("greeting"));
        assertEquals("Welcome to Tenon", body.get("welcome"));
        assertEquals("From resource: Tenon", body.get("resource"));
        assertEquals("en-US", response.headers().firstValue("Content-Language").orElse(null));
    }

    @Test
    void acceptLanguageHeaderSelectsLocale() throws Exception {
        HttpResponse<String> response = client.send(
                HttpRequest.newBuilder(URI.create(server.url("/i18n/greeting?name=Tenon")))
                        .header("Accept-Language", "zh-CN,zh;q=0.9")
                        .GET().build(),
                HttpResponse.BodyHandlers.ofString());
        Map<?, ?> body = MAPPER.readValue(response.body(), Map.class);
        assertEquals("zh-CN", body.get("locale"));
        assertEquals("你好，Tenon", body.get("greeting"));
        assertEquals("来自资源文件：Tenon", body.get("resource"));
    }

    @Test
    void requestWithoutLocaleUsesDefault() throws Exception {
        HttpResponse<String> response = client.send(
                HttpRequest.newBuilder(URI.create(server.url("/i18n/greeting")))
                        .GET().build(),
                HttpResponse.BodyHandlers.ofString());
        Map<?, ?> body = MAPPER.readValue(response.body(), Map.class);
        assertEquals("zh-CN", body.get("locale"));
        assertEquals("你好，Tenon", body.get("greeting"));
    }

    @Test
    void unsupportedLocaleFallsBackToDefault() throws Exception {
        HttpResponse<String> response = client.send(
                HttpRequest.newBuilder(URI.create(server.url("/i18n/greeting?lang=fr-FR")))
                        .GET().build(),
                HttpResponse.BodyHandlers.ofString());
        Map<?, ?> body = MAPPER.readValue(response.body(), Map.class);
        assertEquals("zh-CN", body.get("locale"));
    }

    @Test
    void missingKeyReturnsKeyItself() throws Exception {
        HttpResponse<String> response = client.send(
                HttpRequest.newBuilder(URI.create(server.url("/i18n/greeting")))
                        .GET().build(),
                HttpResponse.BodyHandlers.ofString());
        Map<?, ?> body = MAPPER.readValue(response.body(), Map.class);
        assertEquals("does.not.exist", body.get("missing"));
    }
}
