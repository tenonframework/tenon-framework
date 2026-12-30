package org.tenonframework.ioc.condition;

import com.googlecode.aviator.AviatorEvaluator;
import com.googlecode.aviator.AviatorEvaluatorInstance;
import com.googlecode.aviator.Feature;
import com.googlecode.aviator.Options;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.core.tool.AnnotationUtils;
import org.tenonframework.core.tool.PlaceholderResolver;
import org.tenonframework.ioc.mark.ConditionalOnBean;
import org.tenonframework.ioc.mark.ConditionalOnExpression;
import org.tenonframework.ioc.mark.ConditionalOnMissingBean;
import org.tenonframework.ioc.mark.ConditionalOnProperty;

import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Evaluates the conditional annotations that guard component and {@code @Bean} registration.
 *
 * @author Tang
 */
public final class ConditionEvaluator {

    private static final Log LOG = LogFactory.getLog(ConditionEvaluator.class);

    private static final Pattern PLACEHOLDER = Pattern.compile("\\$\\{([^{}]+)\\}");
    private static final Pattern INTEGER = Pattern.compile("[+-]?\\d+");
    private static final Pattern DECIMAL = Pattern.compile("[+-]?\\d+\\.\\d+");
    private static final int MAX_EXPRESSION_LENGTH = 1024;
    private static final int MAX_PLACEHOLDERS = 32;

    private static final AviatorEvaluatorInstance EVALUATOR = createEvaluator();

    private ConditionEvaluator() {
    }

    private static AviatorEvaluatorInstance createEvaluator() {
        AviatorEvaluatorInstance instance = AviatorEvaluator.newInstance();
        instance.setOption(Options.FEATURE_SET,
                Feature.asSet(Feature.If, Feature.Fn, Feature.LexicalScope));
        instance.setOption(Options.ALLOWED_CLASS_SET, Collections.emptySet());
        instance.setOption(Options.ASSIGNABLE_ALLOWED_CLASS_SET, Collections.emptySet());
        instance.setOption(Options.EVAL_TIMEOUT_MS, 1000L);
        instance.setOption(Options.MAX_LOOP_COUNT, 1000);
        return instance;
    }

    /**
     * Checks whether every condition source matches.
     * @param sources the annotated elements, may be {@code null}
     * @param fallbackType the type used when a source has no obvious type
     * @param properties the resolved application properties, may be {@code null}
     * @param registry the registered bean definitions, may be {@code null}
     * @return {@code true} when all conditions match or no condition is declared
     */
    public static boolean matches(List<AnnotatedElement> sources, Class<?> fallbackType,
                                  Map<String, Object> properties, BeanRegistry registry) {
        if (sources == null || sources.isEmpty()) {
            return true;
        }
        for (AnnotatedElement source : sources) {
            if (!matches(source, inferredType(source, fallbackType), properties, registry)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Checks whether every condition declared on a single element matches.
     * @param source the annotated element
     * @param fallbackType the type used when no bean type is declared
     * @param properties the resolved application properties, may be {@code null}
     * @param registry the registered bean definitions, may be {@code null}
     * @return {@code true} when all conditions match or no condition is declared
     */
    public static boolean matches(AnnotatedElement source, Class<?> fallbackType,
                                  Map<String, Object> properties, BeanRegistry registry) {
        if (source == null) {
            return true;
        }
        Map<String, Object> props = properties == null ? Collections.emptyMap() : properties;
        BeanRegistry beans = registry == null ? new BeanRegistry() : registry;
        Map<String, String> flat = PlaceholderResolver.flatten(props);

        ConditionalOnProperty onProperty =
                AnnotationUtils.findMergedAnnotation(source, ConditionalOnProperty.class);
        if (onProperty != null && !matchesOnProperty(onProperty, flat)) {
            LOG.debug("Skip '" + describe(source) + "' because @ConditionalOnProperty did not match");
            return false;
        }

        ConditionalOnBean onBean =
                AnnotationUtils.findMergedAnnotation(source, ConditionalOnBean.class);
        if (onBean != null && !matchesOnBean(onBean, fallbackType, flat, beans)) {
            LOG.debug("Skip '" + describe(source) + "' because @ConditionalOnBean did not match");
            return false;
        }

        ConditionalOnMissingBean onMissingBean =
                AnnotationUtils.findMergedAnnotation(source, ConditionalOnMissingBean.class);
        if (onMissingBean != null && !matchesOnMissingBean(onMissingBean, fallbackType, flat, beans)) {
            LOG.debug("Skip '" + describe(source) + "' because @ConditionalOnMissingBean did not match");
            return false;
        }

        ConditionalOnExpression onExpression =
                AnnotationUtils.findMergedAnnotation(source, ConditionalOnExpression.class);
        if (onExpression != null && !matchesOnExpression(onExpression, props, flat)) {
            LOG.debug("Skip '" + describe(source) + "' because @ConditionalOnExpression did not match");
            return false;
        }
        return true;
    }

    /**
     * Evaluates {@link ConditionalOnProperty}.
     * @param annotation the annotation
     * @param flat the flattened configuration values
     * @return {@code true} when the condition matches
     */
    private static boolean matchesOnProperty(ConditionalOnProperty annotation,
                                              Map<String, String> flat) {
        Set<String> names = new LinkedHashSet<>();
        names.addAll(resolveNames(annotation.value(), flat));
        names.addAll(resolveNames(annotation.name(), flat));
        if (names.isEmpty()) {
            return true;
        }
        String havingValue = PlaceholderResolver.resolve(annotation.havingValue(),
                PlaceholderResolver.defaultLookup(flat));
        for (String name : names) {
            String value = lookup(flat, name);
            if (value == null) {
                if (!annotation.matchIfMissing()) {
                    return false;
                }
                continue;
            }
            if (havingValue == null || havingValue.isEmpty()) {
                if ("false".equalsIgnoreCase(value.trim())) {
                    return false;
                }
            } else if (!havingValue.equalsIgnoreCase(value)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Evaluates {@link ConditionalOnBean}.
     * @param annotation the annotation
     * @param fallbackType the inferred bean type
     * @param flat the flattened configuration values
     * @param registry the bean registry
     * @return {@code true} when the condition matches
     */
    private static boolean matchesOnBean(ConditionalOnBean annotation, Class<?> fallbackType,
                                         Map<String, String> flat, BeanRegistry registry) {
        Set<Class<?>> types = unique(annotation.value());
        Set<String> names = resolveNames(annotation.name(), flat);
        if (types.isEmpty() && names.isEmpty() && fallbackType != null) {
            types.add(fallbackType);
        }
        for (Class<?> type : types) {
            if (!registry.containsType(type)) {
                return false;
            }
        }
        for (String name : names) {
            if (!registry.containsName(name)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Evaluates {@link ConditionalOnMissingBean}.
     * @param annotation the annotation
     * @param fallbackType the inferred bean type
     * @param flat the flattened configuration values
     * @param registry the bean registry
     * @return {@code true} when the condition matches
     */
    private static boolean matchesOnMissingBean(ConditionalOnMissingBean annotation,
                                                Class<?> fallbackType, Map<String, String> flat,
                                                BeanRegistry registry) {
        Set<Class<?>> types = unique(annotation.value());
        Set<String> names = resolveNames(annotation.name(), flat);
        if (types.isEmpty() && names.isEmpty() && fallbackType != null) {
            types.add(fallbackType);
        }
        for (Class<?> type : types) {
            if (registry.containsType(type)) {
                return false;
            }
        }
        for (String name : names) {
            if (registry.containsName(name)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Evaluates {@link ConditionalOnExpression} with Aviator.
     * @param annotation the annotation
     * @param properties the configuration properties
     * @param flat the flattened configuration values
     * @return {@code true} when the condition matches
     */
    private static boolean matchesOnExpression(ConditionalOnExpression annotation,
                                               Map<String, Object> properties,
                                               Map<String, String> flat) {
        String[] expressions = annotation.value();
        if (expressions == null || expressions.length == 0) {
            return true;
        }
        for (String expression : expressions) {
            if (expression == null || expression.length() > MAX_EXPRESSION_LENGTH) {
                throw new IllegalStateException("Invalid @ConditionalOnExpression");
            }
            Map<String, Object> environment = buildEnvironment(properties);
            String safeExpression = bindPlaceholders(expression, flat, environment);
            if (safeExpression.trim().isEmpty()) {
                throw new IllegalStateException("@ConditionalOnExpression must not be empty");
            }
            try {
                Object value = EVALUATOR.execute(safeExpression, environment);
                if (!truthy(value)) {
                    return false;
                }
            } catch (RuntimeException e) {
                throw new IllegalStateException("Failed to evaluate @ConditionalOnExpression", e);
            }
        }
        return true;
    }

    /**
     * Replaces configuration placeholders with bound variable names so that configuration values
     * never become part of the expression source code.
     * @param expression the declared expression
     * @param flat the flattened configuration values
     * @param environment the Aviator environment to populate
     * @return the expression with placeholders replaced by bound variables
     */
    private static String bindPlaceholders(String expression, Map<String, String> flat,
                                           Map<String, Object> environment) {
        Matcher matcher = PLACEHOLDER.matcher(expression);
        StringBuilder result = new StringBuilder(expression.length());
        int last = 0;
        int index = 0;
        while (matcher.find()) {
            String resolved = PlaceholderResolver.resolve(matcher.group(),
                    PlaceholderResolver.defaultLookup(flat));
            if (++index > MAX_PLACEHOLDERS) {
                throw new IllegalStateException("Too many placeholders in @ConditionalOnExpression");
            }
            String variable = "__tenon_prop_" + index + "__";
            environment.put(variable, coerceScalar(resolved));
            result.append(expression, last, matcher.start()).append(variable);
            last = matcher.end();
        }
        result.append(expression, last, expression.length());
        return result.toString();
    }

    private static Object coerceScalar(String value) {
        if (value == null) {
            return "";
        }
        String text = value.trim();
        if ("true".equalsIgnoreCase(text)) {
            return Boolean.TRUE;
        }
        if ("false".equalsIgnoreCase(text)) {
            return Boolean.FALSE;
        }
        if (INTEGER.matcher(text).matches()) {
            try {
                return Long.valueOf(text);
            } catch (NumberFormatException ignored) {
                return text;
            }
        }
        if (DECIMAL.matcher(text).matches()) {
            try {
                return Double.valueOf(text);
            } catch (NumberFormatException ignored) {
                return text;
            }
        }
        return text;
    }

    /**
     * Resolves placeholder-aware string names.
     * @param names the declared names
     * @param flat the flattened configuration values
     * @return the resolved names
     */
    private static Set<String> resolveNames(String[] names, Map<String, String> flat) {
        Set<String> result = new LinkedHashSet<>();
        if (names == null) {
            return result;
        }
        for (String name : names) {
            if (name == null) {
                continue;
            }
            String value = PlaceholderResolver.resolve(name,
                    PlaceholderResolver.defaultLookup(flat));
            if (value != null && !value.trim().isEmpty()) {
                result.add(value.trim());
            }
        }
        return result;
    }

    /**
     * Returns unique classes preserving declaration order.
     * @param types the declared types
     * @return the unique types
     */
    private static Set<Class<?>> unique(Class<?>[] types) {
        Set<Class<?>> result = new LinkedHashSet<>();
        if (types != null) {
            Collections.addAll(result, types);
        }
        result.remove(null);
        return result;
    }

    /**
     * Looks up a configuration value by exact, normalized or uppercase normalized key.
     * @param flat the flattened values
     * @param key the requested key
     * @return the value, or {@code null} when absent
     */
    private static String lookup(Map<String, String> flat, String key) {
        if (key == null) {
            return null;
        }
        String value = flat.get(key);
        if (value != null) {
            return value;
        }
        String normalized = normalize(key);
        value = flat.get(normalized);
        if (value == null) {
            value = flat.get(normalized.toUpperCase(Locale.ROOT));
        }
        return value;
    }

    /**
     * Normalizes dots and dashes to underscores.
     * @param key the key
     * @return the normalized key
     */
    private static String normalize(String key) {
        return key.trim().replace('.', '_').replace('-', '_');
    }

    /**
     * Converts an expression result to a boolean.
     * @param value the result
     * @return the boolean view
     */
    private static boolean truthy(Object value) {
        if (value instanceof Boolean) {
            return (Boolean) value;
        }
        if (value instanceof Number) {
            return ((Number) value).doubleValue() != 0;
        }
        if (value instanceof CharSequence) {
            String text = value.toString().trim();
            return !text.isEmpty() && !"false".equalsIgnoreCase(text);
        }
        return value != null;
    }

    /**
     * Builds the Aviator environment from resolved application properties.
     * @param properties the properties
     * @return the environment
     */
    private static Map<String, Object> buildEnvironment(Map<String, Object> properties) {
        Map<String, Object> environment = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : properties.entrySet()) {
            String key = entry.getKey();
            if (key == null) {
                continue;
            }
            if (entry.getValue() instanceof Map) {
                environment.put(key, entry.getValue());
            }
        }
        Map<String, Object> scalars = new LinkedHashMap<>();
        flattenScalars(properties, "", scalars);
        for (Map.Entry<String, Object> entry : scalars.entrySet()) {
            String variable = entry.getKey().replace('.', '_').replace('-', '_');
            environment.put(variable, entry.getValue());
            environment.put(variable.toUpperCase(Locale.ROOT), entry.getValue());
        }
        return environment;
    }

    /**
     * Flattens nested maps into dotted paths while preserving scalar types.
     * @param source the source map
     * @param prefix the current prefix
     * @param result the result map
     */
    private static void flattenScalars(Map<?, ?> source, String prefix, Map<String, Object> result) {
        for (Map.Entry<?, ?> entry : source.entrySet()) {
            if (entry.getKey() == null) {
                continue;
            }
            String key = String.valueOf(entry.getKey());
            String path = prefix.isEmpty() ? key : prefix + "." + key;
            Object value = entry.getValue();
            if (value instanceof Map) {
                flattenScalars((Map<?, ?>) value, path, result);
            } else {
                result.put(path, value);
            }
        }
    }

    /**
     * Infers the bean type associated with a condition source.
     * @param source the source
     * @param fallbackType the fallback type
     * @return the inferred type
     */
    private static Class<?> inferredType(AnnotatedElement source, Class<?> fallbackType) {
        if (source instanceof Class<?>) {
            return (Class<?>) source;
        }
        if (source instanceof Method) {
            return ((Method) source).getReturnType();
        }
        return fallbackType;
    }

    /**
     * Returns a readable name for log messages.
     * @param source the source
     * @return the description
     */
    private static String describe(AnnotatedElement source) {
        if (source instanceof Class<?>) {
            return ((Class<?>) source).getName();
        }
        return String.valueOf(source);
    }
}
