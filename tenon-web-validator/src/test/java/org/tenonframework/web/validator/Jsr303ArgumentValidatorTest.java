package org.tenonframework.web.validator;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import org.junit.jupiter.api.Test;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Regression tests for fail-closed executable validation.
 *
 * @author Tang
 */
class Jsr303ArgumentValidatorTest {

    @Test
    void providerValidationFailureRejectsRequestInsteadOfBypassingValidation() throws Exception {
        Jsr303ArgumentValidator validator = new Jsr303ArgumentValidator(null, null);
        Method method = Controller.class.getMethod("handle", String.class);
        assertThrows(IllegalStateException.class,
                () -> validator.validate(null, new Controller(), method, new Object[]{"value"}));
    }

    @Constraint(validatedBy = {})
    @Target(ElementType.PARAMETER)
    @Retention(RetentionPolicy.RUNTIME)
    private @interface MissingValidator {
        String message() default "invalid";

        Class<?>[] groups() default {};

        Class<? extends Payload>[] payload() default {};
    }

    private static final class Controller {
        @SuppressWarnings("unused")
        public void handle(@MissingValidator String value) {
        }
    }
}
