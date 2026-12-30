package org.tenonframework.core.convert;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Regression tests for conversion failure message sanitization.
 *
 * @author Tang
 */
class DefaultConversionServiceTest {

    @Test
    void doesNotEchoRawInputInConversionFailureMessage() {
        DefaultConversionService service = new DefaultConversionService();
        IllegalArgumentException number = assertThrows(IllegalArgumentException.class,
                () -> service.convert("jdbc:secret/password", Integer.class));
        assertFalse(number.getMessage().contains("jdbc:secret/password"));

        IllegalArgumentException enumeration = assertThrows(IllegalArgumentException.class,
                () -> service.convert("SECRET_ENUM_VALUE", Mode.class));
        assertFalse(enumeration.getMessage().contains("SECRET_ENUM_VALUE"));
    }

    private enum Mode {
        SAFE
    }
}
