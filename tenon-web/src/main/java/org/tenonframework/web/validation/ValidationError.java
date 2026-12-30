package org.tenonframework.web.validation;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A single constraint violation reported by an {@link ArgumentValidator}.
 *
 * <p>The {@code message} is already resolved for the current request locale by the validator
 * implementation, so the web layer can serialize it directly without knowing about i18n.</p>
 *
 * @author Tang
 */
public final class ValidationError {

    private final String field;
    private final String message;
    private final String code;
    private final Object rejectedValue;

    /**
     * Creates a validation error.
     * @param field the property path of the offending value, for example {@code user.name}
     * @param message the resolved, human-readable message
     * @param code the constraint code, for example {@code NotBlank}
     * @param rejectedValue the value that failed validation, may be {@code null}
     */
    public ValidationError(String field, String message, String code, Object rejectedValue) {
        this.field = field == null ? "" : field;
        this.message = message == null ? "" : message;
        this.code = code == null ? "" : code;
        this.rejectedValue = rejectedValue;
    }

    /**
     * Returns the property path of the offending value.
     * @return the field path
     */
    public String getField() {
        return field;
    }

    /**
     * Returns the resolved message.
     * @return the message
     */
    public String getMessage() {
        return message;
    }

    /**
     * Returns the constraint code.
     * @return the code
     */
    public String getCode() {
        return code;
    }

    /**
     * Returns the rejected value.
     * @return the rejected value, may be {@code null}
     */
    public Object getRejectedValue() {
        return rejectedValue;
    }

    /**
     * Converts this error into a JSON-friendly map for external responses. The rejected value is
     * deliberately excluded so that invalid input containing sensitive data is never echoed.
     * @return a map containing field, message and code
     */
    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("field", field);
        map.put("message", message);
        map.put("code", code);
        return Collections.unmodifiableMap(map);
    }
}
