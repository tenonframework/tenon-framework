package org.tenonframework.web.validator;

import com.google.inject.Binding;
import com.google.inject.Inject;
import com.google.inject.Injector;
import com.google.inject.Key;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.web.Context;
import org.tenonframework.web.i18n.MessageSource;
import org.tenonframework.web.validation.ArgumentValidator;
import org.tenonframework.web.validation.ValidationError;
import org.tenonframework.web.validation.ValidationException;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.MessageInterpolator;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import jakarta.validation.executable.ExecutableValidator;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * {@link ArgumentValidator} backed by a JSR-303 provider (Hibernate Validator by default).
 *
 * <p>Validation uses the provider's {@link ExecutableValidator} so constraints declared on
 * controller method parameters and cascaded {@code @Valid} request bodies are honored. Violation
 * messages are resolved for the current request locale through the Tenon {@link MessageSource}
 * when available, otherwise through the provider's default interpolator.</p>
 *
 * <p>An explicit {@code @Bean} of {@link ValidatorConfiguration} is preferred over
 * {@code config.yml}, matching the behavior of the CORS and i18n modules.</p>
 *
 * @author Tang
 */
public final class Jsr303ArgumentValidator implements ArgumentValidator {

    private static final Log LOG = LogFactory.getLog(Jsr303ArgumentValidator.class);

    private final ValidatorConfiguration configuration;
    private final ExecutableValidator executableValidator;

    /**
     * Creates a validator, discovering optional {@code @Bean} configuration and message source.
     * @param injector the injector used to discover user-provided beans
     */
    @Inject
    public Jsr303ArgumentValidator(Injector injector) {
        this(resolveConfiguration(injector), resolveMessageSource(injector));
    }

    /**
     * Creates a validator with an explicit configuration and message source.
     * @param configuration the validator configuration
     * @param messageSource the message source, may be {@code null}
     */
    public Jsr303ArgumentValidator(ValidatorConfiguration configuration, MessageSource messageSource) {
        this.configuration = configuration == null ? new ValidatorConfiguration() : configuration;
        ValidatorFactory factory = buildFactory(messageSource);
        this.executableValidator = factory.getValidator().forExecutables();
    }

    @Override
    public void validate(Context context, Object controller, Method method, Object[] arguments) {
        if (!configuration.isEnabled()) {
            return;
        }
        Class<?>[] groups = groupArray();
        Set<ConstraintViolation<Object>> violations;
        try {
            violations = groups.length == 0
                    ? executableValidator.validateParameters(controller, method, arguments)
                    : executableValidator.validateParameters(controller, method, arguments, groups);
        } catch (jakarta.validation.ValidationException e) {
            // Fail closed: a broken validator configuration must never silently bypass
            // constraint checks on controller arguments.
            LOG.error("Executable validation failed for " + method + "; rejecting request", e);
            throw new IllegalStateException("Executable validation failed for " + method, e);
        }
        if (violations.isEmpty()) {
            return;
        }
        List<ValidationError> errors = new ArrayList<>();
        for (ConstraintViolation<Object> violation : violations) {
            // The configured I18nMessageInterpolator has already resolved and localized this
            // message for the current request locale, including {min}/{max}/{value} variables.
            errors.add(new ValidationError(
                    violation.getPropertyPath() == null ? "" : violation.getPropertyPath().toString(),
                    violation.getMessage(),
                    violation.getConstraintDescriptor() == null ? ""
                            : violation.getConstraintDescriptor().getAnnotation().annotationType().getSimpleName(),
                    violation.getInvalidValue()));
            if (configuration.isFailFast()) {
                break;
            }
        }
        throw new ValidationException(errors);
    }

    /**
     * Returns the effective configuration used by this validator.
     * @return the configuration
     */
    public ValidatorConfiguration getConfiguration() {
        return configuration;
    }

    private Class<?>[] groupArray() {
        List<Class<?>> groups = configuration.getGroups();
        return groups.toArray(new Class<?>[0]);
    }

    private static ValidatorFactory buildFactory(MessageSource messageSource) {
        jakarta.validation.Configuration<?> builder = Validation.byDefaultProvider().configure();
        MessageInterpolator delegate = builder.getDefaultMessageInterpolator();
        builder.messageInterpolator(new I18nMessageInterpolator(delegate, messageSource));
        // Fail-fast is applied while converting violations (see validate), keeping this
        // provider-agnostic: the standard Configuration API has no failFast setting.
        return builder.buildValidatorFactory();
    }

    private static ValidatorConfiguration resolveConfiguration(Injector injector) {
        if (injector == null) {
            return ValidatorConfigLoader.load();
        }
        Binding<ValidatorConfiguration> binding =
                injector.getExistingBinding(Key.get(ValidatorConfiguration.class));
        return binding != null ? binding.getProvider().get() : ValidatorConfigLoader.load();
    }

    private static MessageSource resolveMessageSource(Injector injector) {
        if (injector == null) {
            return null;
        }
        Binding<MessageSource> binding = injector.getExistingBinding(Key.get(MessageSource.class));
        return binding == null ? null : binding.getProvider().get();
    }
}
