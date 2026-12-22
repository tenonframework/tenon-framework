package org.tenonframework.web.validation;

import org.tenonframework.web.Context;

import java.lang.reflect.Method;

/**
 * Extension point that validates resolved controller arguments before the controller is invoked.
 *
 * <p>Implementations are discovered from the IOC container and applied in ascending
 * {@link #order()} order. A validator inspects the target controller, the matched method and the
 * fully resolved argument array, and throws {@link ValidationException} when validation fails.
 * The web layer turns that exception into an HTTP 400 response.</p>
 *
 * <p>This interface deliberately has no dependency on a concrete validation API, so any JSR-303
 * provider or custom validator can plug into the MVC pipeline.</p>
 *
 * @author Tang
 */
public interface ArgumentValidator {

    /**
     * Validates the arguments of a controller invocation.
     * @param context the current web context, giving access to the request locale
     * @param controller the controller instance
     * @param method the matched controller method
     * @param arguments the resolved argument array
     * @throws ValidationException when one or more constraints are violated
     */
    void validate(Context context, Object controller, Method method, Object[] arguments);

    /**
     * Returns whether this validator applies to the given method.
     * @param controller the controller instance
     * @param method the matched controller method
     * @return {@code true} to apply, {@code false} to skip
     */
    default boolean supports(Object controller, Method method) {
        return true;
    }

    /**
     * Returns the execution order; lower values run earlier.
     * @return the order
     */
    default int order() {
        return 0;
    }
}
