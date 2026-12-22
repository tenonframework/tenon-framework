package com.example.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.tenonframework.web.codec.JacksonObjectMapperFactory;
import org.tenonframework.web.config.SerializationConfig;

import java.time.Instant;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for the configured Jackson object mapper.
 *
 * @author Tang
 */
class SerializationConfigTest {

    private static final Date DATE = Date.from(Instant.parse("2026-12-22T02:03:04Z"));

    @Test
    void defaultsFormatDatesAndEnumsAsOrdinal() {
        ObjectMapper mapper = JacksonObjectMapperFactory.create(new SerializationConfig());
        JsonNode node = mapper.valueToTree(new SerializationController.Payload());

        assertEquals("2026-12-22 10:03:04", node.get("date").asText());
        assertEquals("2026-12-22 10:03:04", node.get("localDateTime").asText());
        assertEquals(9007199254740993L, node.get("id").asLong());
        assertTrue(node.get("active").isBoolean());
        assertEquals(0, node.get("status").asInt());
        assertFalse(node.has("missingString"));
        assertFalse(node.has("missingBool"));
        assertFalse(node.has("missingNumber"));
        assertFalse(node.has("missingList"));
    }

    @Test
    void millisecondsAndTypeConversions() {
        SerializationConfig config = new SerializationConfig();
        config.setDateAsMillisecond(true);
        config.setLongAsString(true);
        config.setBoolAsInt(true);
        config.setEnumAsName(true);
        ObjectMapper mapper = JacksonObjectMapperFactory.create(config);
        JsonNode node = mapper.valueToTree(new SerializationController.Payload());

        assertEquals(DATE.getTime(), node.get("date").asLong());
        assertEquals(DATE.getTime(), node.get("localDateTime").asLong());
        assertEquals("9007199254740993", node.get("id").asText());
        assertEquals(1, node.get("active").asInt());
        assertEquals("ACTIVE", node.get("status").asText());
    }

    @Test
    void typedNullReplacementsImplicitlyWriteNulls() {
        SerializationConfig config = new SerializationConfig();
        config.setNullStringAsEmpty(true);
        ObjectMapper mapper = JacksonObjectMapperFactory.create(config);
        JsonNode node = mapper.valueToTree(new SerializationController.Payload());

        assertEquals("", node.get("missingString").asText());
        assertTrue(node.has("missingBool"));
        assertTrue(node.get("missingBool").isNull());
        assertTrue(node.has("missingNumber"));
        assertTrue(node.get("missingNumber").isNull());
        assertTrue(node.has("missingList"));
        assertTrue(node.get("missingList").isNull());
    }

    @Test
    void allNullSwitchesUseConfiguredDefaults() {
        SerializationConfig config = new SerializationConfig();
        config.setNullStringAsEmpty(true);
        config.setNullBoolAsFalse(true);
        config.setNullNumberAsZero(true);
        config.setNullArrayAsEmpty(true);
        ObjectMapper mapper = JacksonObjectMapperFactory.create(config);
        JsonNode node = mapper.valueToTree(new SerializationController.Payload());

        assertEquals("", node.get("missingString").asText());
        assertFalse(node.get("missingBool").asBoolean());
        assertEquals(0, node.get("missingNumber").asInt());
        assertTrue(node.get("missingList").isArray());
        assertEquals(0, node.get("missingList").size());
    }

    @Test
    void nullAsWriteableWritesUnmappedNulls() {
        SerializationConfig config = new SerializationConfig();
        config.setNullAsWriteable(true);
        ObjectMapper mapper = JacksonObjectMapperFactory.create(config);
        JsonNode node = mapper.valueToTree(new SerializationController.Payload());

        assertTrue(node.has("missingString"));
        assertTrue(node.get("missingString").isNull());
        assertTrue(node.has("missingBool"));
        assertTrue(node.get("missingBool").isNull());
        assertTrue(node.has("missingNumber"));
        assertTrue(node.get("missingNumber").isNull());
        assertTrue(node.has("missingList"));
        assertTrue(node.get("missingList").isNull());
    }
}
