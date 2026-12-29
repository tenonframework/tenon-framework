package org.tenonframework.doc.swagger;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.media.Schema;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.GenericArrayType;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;
import java.lang.reflect.WildcardType;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Builds OpenAPI 3.1 {@link Schema} objects from Java types using reflection and
 * {@code @Schema} annotations. Complex object types are registered under
 * {@code components.schemas} and referenced with {@code $ref}.
 *
 * @author Tang
 */
public final class OpenApiSchemaBuilder {

    private static final String REF_PREFIX = "#/components/schemas/";

    private final Components components;
    private final Map<Class<?>, String> registered = new IdentityHashMap<>();
    private final Set<Class<?>> building = new HashSet<>();
    private final Set<String> usedNames = new HashSet<>();

    /**
     * Creates a schema builder backed by the given OpenAPI components.
     * @param components the components object
     */
    public OpenApiSchemaBuilder(Components components) {
        this.components = components == null ? new Components() : components;
        if (this.components.getSchemas() == null) {
            this.components.setSchemas(new LinkedHashMap<>());
        }
    }

    /**
     * Builds the schema for a Java type.
     * @param type the type
     * @return the OpenAPI schema, never {@code null}
     */
    public Schema<?> schemaFor(Type type) {
        return schemaFor(type, null);
    }

    /**
     * Builds the schema for a Java type, optionally applying a {@code @Schema} override.
     * @param type the type
     * @param annotation an optional schema annotation from the declaring field, parameter or method
     * @return the OpenAPI schema, never {@code null}
     */
    public Schema<?> schemaFor(Type type, io.swagger.v3.oas.annotations.media.Schema annotation) {
        if (annotation != null) {
            if (annotation.hidden()) {
                return null;
            }
            if (annotation.ref() != null && !annotation.ref().isEmpty()) {
                Schema<?> ref = new Schema<>();
                ref.set$ref(annotation.ref());
                return ref;
            }
            if (annotation.implementation() != Void.class) {
                type = annotation.implementation();
            }
        }
        Class<?> raw = rawClass(type);
        if (raw == null || raw == Object.class) {
            Schema<?> any = new Schema<>();
            any.setTypes(annotationTypes(annotation, Collections.singleton("object")));
            applyAnnotation(any, annotation);
            return any;
        }
        if (isFrameworkType(raw)) {
            return null;
        }

        Schema<?> schema = build(type, raw, annotation);
        if (schema == null) {
            return null;
        }
        applyAnnotation(schema, annotation);
        return schema;
    }

    private Schema<?> build(Type type, Class<?> raw,
                            io.swagger.v3.oas.annotations.media.Schema annotation) {
        if (raw.isEnum()) {
            return enumSchema(raw, annotation);
        }
        if (raw.isArray()) {
            return arraySchema(raw.getComponentType(), annotation);
        }
        if (Collection.class.isAssignableFrom(raw)) {
            Type element = typeArgument(type, 0);
            return arraySchema(element == null ? Object.class : element, annotation);
        }
        if (Map.class.isAssignableFrom(raw)) {
            Schema<?> schema = new Schema<>();
            schema.setTypes(Collections.singleton("object"));
            Type value = typeArgument(type, 1);
            Schema<?> valueSchema = value == null ? new Schema<>() : schemaFor(value);
            if (valueSchema != null) {
                schema.setAdditionalProperties(valueSchema);
            }
            return schema;
        }
        String primitive = primitiveType(raw);
        if (primitive != null) {
            Schema<?> schema = new Schema<>();
            schema.setTypes(Collections.singleton(primitive));
            String format = primitiveFormat(raw);
            if (format != null) {
                schema.setFormat(format);
            }
            return schema;
        }
        return objectSchema(raw, annotation);
    }

    private Schema<?> enumSchema(Class<?> raw,
                                 io.swagger.v3.oas.annotations.media.Schema annotation) {
        Schema<?> schema = new Schema<>();
        boolean numeric = Number.class.isAssignableFrom(raw);
        schema.setTypes(Collections.singleton(numeric ? "integer" : "string"));
        List<Object> values = new ArrayList<>();
        for (Object constant : raw.getEnumConstants()) {
            values.add(numeric ? constant : String.valueOf(constant));
        }
        schema.setEnum((List) values);
        if (annotation != null && annotation.enumAsRef()) {
            return register(raw, schema, annotation);
        }
        return schema;
    }

    private Schema<?> arraySchema(Type element,
                                  io.swagger.v3.oas.annotations.media.Schema annotation) {
        Schema<?> schema = new Schema<>();
        schema.setTypes(Collections.singleton("array"));
        Schema<?> items = schemaFor(element);
        schema.setItems(items == null ? new Schema<>() : items);
        return schema;
    }

    private Schema<?> objectSchema(Class<?> raw,
                                   io.swagger.v3.oas.annotations.media.Schema annotation) {
        io.swagger.v3.oas.annotations.media.Schema classSchema =
                raw.getAnnotation(io.swagger.v3.oas.annotations.media.Schema.class);
        if (annotation == null) {
            annotation = classSchema;
        }
        if (building.contains(raw)) {
            Schema<?> ref = new Schema<>();
            ref.set$ref(REF_PREFIX + schemaName(raw, classSchema));
            return ref;
        }
        Schema<?> schema = new Schema<>();
        schema.setTypes(Collections.singleton("object"));
        Map<String, Schema> properties = new LinkedHashMap<>();
        List<String> required = new ArrayList<>();

        building.add(raw);
        try {
            for (Class<?> current = raw;
                 current != null && current != Object.class;
                 current = current.getSuperclass()) {
                for (Field field : current.getDeclaredFields()) {
                    if (field.isSynthetic() || Modifier.isStatic(field.getModifiers())
                            || Modifier.isTransient(field.getModifiers())) {
                        continue;
                    }
                    io.swagger.v3.oas.annotations.media.Schema fieldSchema =
                            field.getAnnotation(io.swagger.v3.oas.annotations.media.Schema.class);
                    if (fieldSchema != null && fieldSchema.hidden()) {
                        continue;
                    }
                    String propertyName = field.getName();
                    String jsonProperty = jacksonPropertyName(field);
                    if (jsonProperty != null) {
                        propertyName = jsonProperty;
                    } else if (fieldSchema != null && !fieldSchema.name().isEmpty()) {
                        propertyName = fieldSchema.name();
                    }
                    Schema<?> property = schemaFor(field.getGenericType(), fieldSchema);
                    if (property == null) {
                        continue;
                    }
                    properties.put(propertyName, property);
                    if (isRequired(fieldSchema, field)) {
                        required.add(propertyName);
                    }
                }
            }
        } finally {
            building.remove(raw);
        }
        schema.setProperties(properties);
        if (!required.isEmpty()) {
            schema.setRequired(required);
        }
        if (annotation != null && annotation.description() != null
                && !annotation.description().isEmpty()) {
            schema.setDescription(annotation.description());
        }
        return register(raw, schema, classSchema);
    }

    private Schema<?> register(Class<?> raw, Schema<?> schema,
                               io.swagger.v3.oas.annotations.media.Schema classSchema) {
        String name = schemaName(raw, classSchema);
        String existing = registered.get(raw);
        if (existing != null) {
            Schema<?> ref = new Schema<>();
            ref.set$ref(REF_PREFIX + existing);
            return ref;
        }
        registered.put(raw, name);
        components.addSchemas(name, schema);
        Schema<?> ref = new Schema<>();
        ref.set$ref(REF_PREFIX + name);
        return ref;
    }

    private String schemaName(Class<?> raw,
                              io.swagger.v3.oas.annotations.media.Schema classSchema) {
        String base = classSchema != null && !classSchema.name().isEmpty()
                ? classSchema.name() : raw.getSimpleName();
        if (base.isEmpty()) {
            base = "Schema" + usedNames.size();
        }
        String name = base;
        int index = 2;
        while (usedNames.contains(name)) {
            name = base + index++;
        }
        usedNames.add(name);
        return name;
    }

    private void applyAnnotation(Schema<?> schema,
                                 io.swagger.v3.oas.annotations.media.Schema annotation) {
        if (annotation == null) {
            return;
        }
        if (annotation.title() != null && !annotation.title().isEmpty()) {
            schema.setTitle(annotation.title());
        }
        if (annotation.description() != null && !annotation.description().isEmpty()) {
            schema.setDescription(annotation.description());
        }
        if (annotation.format() != null && !annotation.format().isEmpty()) {
            schema.setFormat(annotation.format());
        }
        if (annotation.example() != null && !annotation.example().isEmpty()) {
            schema.setExample(annotation.example());
        }
        if (annotation.defaultValue() != null && !annotation.defaultValue().isEmpty()) {
            schema.setDefault(annotation.defaultValue());
        }
        if (annotation.allowableValues().length > 0) {
            schema.setEnum((List) List.of(annotation.allowableValues()));
        }
        if (annotation.deprecated()) {
            schema.setDeprecated(true);
        }
        if (annotation.nullable()) {
            Set<String> types = schema.getTypes();
            if (types != null && !types.isEmpty()) {
                Set<String> nullableTypes = new java.util.LinkedHashSet<>(types);
                nullableTypes.add("null");
                schema.setTypes(nullableTypes);
            } else if (schema.get$ref() != null) {
                schema.setTypes(new java.util.LinkedHashSet<>(Set.of("object", "null")));
            }
        }
        if (annotation.readOnly() || annotation.accessMode()
                == io.swagger.v3.oas.annotations.media.Schema.AccessMode.READ_ONLY) {
            schema.setReadOnly(true);
        }
        if (annotation.writeOnly() || annotation.accessMode()
                == io.swagger.v3.oas.annotations.media.Schema.AccessMode.WRITE_ONLY) {
            schema.setWriteOnly(true);
        }
        if (annotation.minimum() != null && !annotation.minimum().isEmpty()) {
            schema.setMinimum(new BigDecimal(annotation.minimum()));
        }
        if (annotation.maximum() != null && !annotation.maximum().isEmpty()) {
            schema.setMaximum(new BigDecimal(annotation.maximum()));
        }
        if (annotation.exclusiveMinimum()) {
            schema.setExclusiveMinimumValue(BigDecimal.valueOf(annotation.exclusiveMinimumValue()));
        }
        if (annotation.exclusiveMaximum()) {
            schema.setExclusiveMaximumValue(BigDecimal.valueOf(annotation.exclusiveMaximumValue()));
        }
        if (annotation.minLength() > 0) {
            schema.setMinLength(annotation.minLength());
        }
        if (annotation.maxLength() > 0 && annotation.maxLength() != Integer.MAX_VALUE) {
            schema.setMaxLength(annotation.maxLength());
        }
        if (annotation.pattern() != null && !annotation.pattern().isEmpty()) {
            schema.setPattern(annotation.pattern());
        }
        if (annotation.type() != null && !annotation.type().isEmpty()) {
            schema.setTypes(Collections.singleton(annotation.type()));
        }
        if (annotation.types().length > 0) {
            schema.setTypes(new java.util.LinkedHashSet<>(List.of(annotation.types())));
        }
    }

    private static Set<String> annotationTypes(
            io.swagger.v3.oas.annotations.media.Schema annotation, Set<String> fallback) {
        if (annotation == null) {
            return fallback;
        }
        if (annotation.types().length > 0) {
            return Set.of(annotation.types());
        }
        if (annotation.type() != null && !annotation.type().isEmpty()) {
            return Collections.singleton(annotation.type());
        }
        return fallback;
    }

    private static boolean isRequired(io.swagger.v3.oas.annotations.media.Schema annotation,
                                      Field field) {
        if (annotation != null) {
            if (annotation.requiredMode()
                    == io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED
                    || annotation.required()) {
                return true;
            }
            if (annotation.requiredMode()
                    == io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED) {
                return false;
            }
        }
        for (java.lang.annotation.Annotation ann : field.getAnnotations()) {
            if ("jakarta.validation.constraints.NotNull".equals(ann.annotationType().getName())) {
                return true;
            }
        }
        return false;
    }

    private static String jacksonPropertyName(Field field) {
        for (java.lang.annotation.Annotation ann : field.getAnnotations()) {
            if ("com.fasterxml.jackson.annotation.JsonProperty".equals(
                    ann.annotationType().getName())) {
                try {
                    Object value = ann.annotationType().getMethod("value").invoke(ann);
                    if (value instanceof String text && !text.isEmpty()) {
                        return text;
                    }
                } catch (ReflectiveOperationException ignored) {
                    return null;
                }
            }
        }
        return null;
    }

    private static boolean isFrameworkType(Class<?> raw) {
        String name = raw.getName();
        return name.startsWith("org.tenonframework.web.Context")
                || name.startsWith("org.tenonframework.web.Request")
                || name.startsWith("org.tenonframework.web.Response")
                || name.equals("org.tenonframework.web.adapt.RawBody")
                || name.equals("org.tenonframework.web.adapt.StreamBody")
                || name.equals("org.tenonframework.web.view.ModelAndView")
                || name.equals("jakarta.ws.rs.core.Response")
                || name.equals("java.lang.Class")
                || java.lang.reflect.Proxy.isProxyClass(raw);
    }

    private static String primitiveType(Class<?> raw) {
        if (raw == boolean.class || raw == Boolean.class) {
            return "boolean";
        }
        if (raw == byte.class || raw == Byte.class || raw == short.class || raw == Short.class
                || raw == int.class || raw == Integer.class || raw == long.class
                || raw == Long.class || raw == BigInteger.class) {
            return "integer";
        }
        if (raw == float.class || raw == Float.class || raw == double.class
                || raw == Double.class || raw == BigDecimal.class) {
            return "number";
        }
        if (raw == char.class || raw == Character.class || raw == String.class
                || CharSequence.class.isAssignableFrom(raw) || raw == UUID.class
                || raw == java.net.URI.class || raw == java.net.URL.class
                || raw == LocalDate.class || raw == LocalDateTime.class
                || raw == LocalTime.class || raw == Instant.class
                || raw == OffsetDateTime.class || raw == ZonedDateTime.class
                || raw == Date.class || raw == java.sql.Date.class
                || raw == java.sql.Timestamp.class || raw == byte[].class) {
            return "string";
        }
        return null;
    }

    private static String primitiveFormat(Class<?> raw) {
        if (raw == byte.class || raw == Byte.class || raw == short.class || raw == Short.class) {
            return "int32";
        }
        if (raw == int.class || raw == Integer.class) {
            return "int32";
        }
        if (raw == long.class || raw == Long.class || raw == BigInteger.class) {
            return "int64";
        }
        if (raw == float.class || raw == Float.class) {
            return "float";
        }
        if (raw == double.class || raw == Double.class || raw == BigDecimal.class) {
            return "double";
        }
        if (raw == UUID.class) {
            return "uuid";
        }
        if (raw == LocalDate.class || raw == java.sql.Date.class) {
            return "date";
        }
        if (raw == LocalDateTime.class || raw == Instant.class || raw == OffsetDateTime.class
                || raw == ZonedDateTime.class || raw == Date.class
                || raw == java.sql.Timestamp.class) {
            return "date-time";
        }
        if (raw == LocalTime.class) {
            return "time";
        }
        if (raw == byte[].class) {
            return "byte";
        }
        return null;
    }

    private static Class<?> rawClass(Type type) {
        if (type instanceof Class<?> clazz) {
            return clazz;
        }
        if (type instanceof ParameterizedType parameterized) {
            return rawClass(parameterized.getRawType());
        }
        if (type instanceof GenericArrayType array) {
            Class<?> component = rawClass(array.getGenericComponentType());
            return component == null ? null : Array.newInstance(component, 0).getClass();
        }
        if (type instanceof WildcardType wildcard) {
            Type[] upper = wildcard.getUpperBounds();
            return upper.length > 0 ? rawClass(upper[0]) : Object.class;
        }
        if (type instanceof TypeVariable<?> variable) {
            Type[] bounds = variable.getBounds();
            return bounds.length > 0 ? rawClass(bounds[0]) : Object.class;
        }
        return null;
    }

    private static Type typeArgument(Type type, int index) {
        if (!(type instanceof ParameterizedType parameterized)) {
            return null;
        }
        Type[] args = parameterized.getActualTypeArguments();
        return index < args.length ? args[index] : null;
    }
}
