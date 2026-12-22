package com.example.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.tenonframework.app.ConfigLoader;
import org.tenonframework.test.http.TenonHttpServer;
import org.tenonframework.test.mark.TenonTest;
import org.tenonframework.web.config.SerializationConfig;

import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * HTTP test proving that {@code web.serialization} reaches the MVC response writer.
 *
 * @author Tang
 */
@TenonTest(properties = {
        "web.serialization.dateFormat=yyyy/MM/dd",
        "web.serialization.longAsString=true",
        "web.serialization.boolAsInt=true",
        "web.serialization.nullStringAsEmpty=true",
        "web.serialization.nullBoolAsFalse=true",
        "web.serialization.nullNumberAsZero=true",
        "web.serialization.nullArrayAsEmpty=true",
        "web.serialization.enumAsName=true"
})
class SerializationHttpTest {

    private static TenonHttpServer server;

    @BeforeAll
    static void startServer() {
        server = TenonHttpServer.start(SerializationHttpTest.class, "com.example.web");
    }

    @AfterAll
    static void stopServer() {
        if (server != null) {
            server.close();
        }
    }

    @Test
    void configLoaderAppliesSerializationOverrides() {
        SerializationConfig config = ConfigLoader.load().getWeb().getSerialization();
        assertEquals("yyyy/MM/dd", config.getDateFormat());
        assertTrue(config.isLongAsString());
        assertTrue(config.isBoolAsInt());
        assertTrue(config.isNullStringAsEmpty());
        assertTrue(config.isNullBoolAsFalse());
        assertTrue(config.isNullNumberAsZero());
        assertTrue(config.isNullArrayAsEmpty());
        assertTrue(config.isEnumAsName());
    }

    @Test
    void httpResponseUsesConfiguredSerialization() throws Exception {
        HttpResponse<String> response = server.get("/serialization/payload");
        assertEquals(200, response.statusCode());

        JsonNode node = new ObjectMapper().readTree(response.body());
        assertEquals("2026/12/22", node.get("date").asText());
        assertEquals("2026/12/22", node.get("localDateTime").asText());
        assertEquals("9007199254740993", node.get("id").asText());
        assertEquals(1, node.get("active").asInt());
        assertEquals("ACTIVE", node.get("status").asText());
        assertEquals("", node.get("missingString").asText());
        assertFalse(node.get("missingBool").asBoolean());
        assertEquals(0, node.get("missingNumber").asInt());
        assertTrue(node.get("missingList").isArray());
        assertEquals(0, node.get("missingList").size());
    }
}
