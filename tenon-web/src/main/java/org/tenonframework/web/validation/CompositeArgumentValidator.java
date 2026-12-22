package org.tenonframework.web.validation;

import org.tenonframework.web.Context;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Combines multiple {@link ArgumentValidator} beans into a single validator for the MVC pipeline.
 *
 * <p>Each delegate is applied in ascending {@link ArgumentValidator#order()} order. Violations
 * from all applicable validators are collected and reported together, so a single bad request
 * returns every problem at once rather than only the first failure.</p>
 *
 * @author Tang
 */
public final class CompositeArgumentValidator implements ArgumentValidator {

    private final List<ArgumentValidator> delegates;

    /**
     * Creates a composite validator. The supplied list is sorted by order and copied.
     * @param validators the delegate validators
     */
    public CompositeArgumentValidator(List<ArgumentValidator> validators) {
        List<ArgumentValidator> copy = new ArrayList<>();
        if (validators != null) {
            for (ArgumentValidator validator : validators) {
                if (validator != null && !(validator instanceof CompositeArgumentValidator)) {
                    copy.add(validator);
                }
            }
        }
        copy.sort(Comparator.comparingInt(ArgumentValidator::order));
        this.delegates = Collections.unmodifiableList(copy);
    }

    @Override
    public void validate(Context context, Object controller, Method method, Object[] arguments) {
        List<ValidationError> all = new ArrayList<>();
        for (ArgumentValidator delegate : delegates) {
            if (!delegate.supports(controller, method)) {
                continue;
            }
            try {
                delegate.validate(context, controller, method, arguments);
            } catch (ValidationException e) {
                all.addAll(e.getViolations());
            }
        }
        if (!all.isEmpty()) {
            throw new ValidationException(all);
        }
    }

    /**
     * Returns the delegate validators in execution order.
     * @return an unmodifiable list of delegates
     */
    public List<ArgumentValidator> getDelegates() {
        return delegates;
    }
}
