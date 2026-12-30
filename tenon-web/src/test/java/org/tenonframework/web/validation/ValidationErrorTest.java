package org.tenonframework.web.validation;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Regression tests ensuring validation responses exclude rejected values.
 *
 * @author Tang
 */
class ValidationErrorTest {

    @Test
    void omitsRejectedValueFromExternalResponse() {
        Map<String, Object> body = new ValidationError(
                "password", "must be at least 8 characters", "Size", "my-secret-password").toMap();
        assertFalse(body.containsKey("rejectedValue"));
        assertFalse(body.toString().contains("my-secret-password"));
        assertEquals("password", body.get("field"));
        assertEquals("Size", body.get("code"));
    }
}
