package org.tenonframework.web.validation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Thrown by an {@link ArgumentValidator} when one or more controller arguments violate constraints.
 *
 * <p>The web layer catches this exception and serializes a stable JSON envelope with HTTP 400,
 * so validation failures are never reported as internal server errors.</p>
 *
 * @author Tang
 */
public class ValidationException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final List<ValidationError> violations;

    /**
     * Creates an exception with the given violations.
     * @param violations the violations, one per failed constraint
     */
    public ValidationException(List<ValidationError> violations) {
        super("validation failed");
        this.violations = Collections.unmodifiableList(new ArrayList<>(
                violations == null ? Collections.emptyList() : violations));
    }

    /**
     * Returns the violations in declaration order.
     * @return an unmodifiable list of violations
     */
    public List<ValidationError> getViolations() {
        return violations;
    }

    /**
     * Builds the response body written by the web layer.
     * @return a map with {@code error} and {@code violations} entries
     */
    public Map<String, Object> toResponseBody() {
        List<Map<String, Object>> items = new ArrayList<>(violations.size());
        for (ValidationError error : violations) {
            items.add(error.toMap());
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("error", "validation failed");
        body.put("violations", items);
        return body;
    }
}
