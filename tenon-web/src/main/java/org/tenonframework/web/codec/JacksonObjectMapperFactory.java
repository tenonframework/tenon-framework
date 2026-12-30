package org.tenonframework.web.codec;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.ser.BeanPropertyWriter;
import com.fasterxml.jackson.databind.ser.BeanSerializerModifier;
import com.fasterxml.jackson.databind.ser.std.StdSerializer;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.fasterxml.jackson.datatype.jsr310.deser.LocalDateDeserializer;
import com.fasterxml.jackson.datatype.jsr310.deser.LocalDateTimeDeserializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateSerializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateTimeSerializer;
import org.tenonframework.web.config.SerializationConfig;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Builds the shared {@link ObjectMapper} instances used by the MVC request and response paths.
 *
 * @author Tang
 */
public final class JacksonObjectMapperFactory {

    private JacksonObjectMapperFactory() {
    }

    /**
     * Creates an object mapper configured from the given serialization settings.
     * @param config the serialization configuration, never {@code null}
     * @return a configured object mapper
     */
    public static ObjectMapper create(SerializationConfig config) {
        SerializationConfig settings = config == null ? new SerializationConfig() : config;
        ObjectMapper mapper = new ObjectMapper();
        TimeZone zone = resolveTimeZone(settings.getTimeZone());

        mapper.setTimeZone(zone);
        mapper.configure(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS,
                settings.isDateAsMillisecond());
        mapper.configure(SerializationFeature.WRITE_DATE_TIMESTAMPS_AS_NANOSECONDS, false);
        mapper.configure(SerializationFeature.WRITE_ENUMS_USING_INDEX, !settings.isEnumAsName());
        mapper.configure(SerializationFeature.WRITE_ENUMS_USING_TO_STRING, false);
        mapper.setDefaultPropertyInclusion(JsonInclude.Value.construct(
                settings.isWriteNulls() ? JsonInclude.Include.ALWAYS : JsonInclude.Include.NON_NULL,
                JsonInclude.Include.ALWAYS));

        JavaTimeModule javaTime = new JavaTimeModule();
        DateTimeFormatter dateTimeFormatter = null;
        if (settings.isDateAsMillisecond()) {
            javaTime.addSerializer(LocalDateTime.class, new EpochMillisSerializer<>(
                    LocalDateTime.class, zone.toZoneId()));
            javaTime.addSerializer(LocalDate.class, new EpochMillisSerializer<>(
                    LocalDate.class, zone.toZoneId()));
        } else {
            dateTimeFormatter = formatter(settings.getDateFormat(), zone);
            DateTimeFormatter dateFormatter = formatter(dateOnlyPattern(settings.getDateFormat()), zone);
            javaTime.addSerializer(LocalDateTime.class,
                    new LocalDateTimeSerializer(dateTimeFormatter));
            javaTime.addDeserializer(LocalDateTime.class,
                    new LocalDateTimeDeserializer(dateTimeFormatter));
            javaTime.addSerializer(LocalDate.class, new LocalDateSerializer(dateFormatter));
            javaTime.addDeserializer(LocalDate.class, new LocalDateDeserializer(dateFormatter));

            SimpleDateFormat dateFormat = new SimpleDateFormat(settings.getDateFormat(), Locale.ROOT);
            dateFormat.setTimeZone(zone);
            mapper.setDateFormat(dateFormat);
        }
        mapper.registerModule(javaTime);

        SimpleModule values = new SimpleModule();
        if (dateTimeFormatter != null) {
            // Jackson clones SimpleDateFormat on every java.util.Date write; an immutable
            // DateTimeFormatter keeps the same output without allocating DateFormatSymbols.
            values.addSerializer(Date.class, new FormattedDateSerializer(dateTimeFormatter));
        }
        if (settings.isLongAsString()) {
            values.addSerializer(Long.class, ToStringSerializer.instance);
            values.addSerializer(Long.TYPE, ToStringSerializer.instance);
        }
        if (settings.isBoolAsInt()) {
            values.addSerializer(Boolean.class, new BooleanAsIntSerializer());
            values.addSerializer(Boolean.TYPE, new BooleanAsIntSerializer());
        }
        if (settings.isWriteNulls()) {
            values.setSerializerModifier(new NullSerializerModifier(settings));
        }
        mapper.registerModule(values);
        return mapper;
    }

    /**
     * Resolves a time zone id, falling back to the default when the id is invalid.
     */
    private static TimeZone resolveTimeZone(String id) {
        TimeZone zone = TimeZone.getTimeZone(id == null ? SerializationConfig.DEFAULT_TIME_ZONE : id);
        if ("GMT".equals(zone.getID()) && !"GMT".equalsIgnoreCase(id)) {
            return TimeZone.getTimeZone(SerializationConfig.DEFAULT_TIME_ZONE);
        }
        return zone;
    }

    /**
     * Creates a formatter with the configured time zone applied.
     */
    private static DateTimeFormatter formatter(String pattern, TimeZone zone) {
        String effective = pattern == null || pattern.trim().isEmpty()
                ? SerializationConfig.DEFAULT_DATE_FORMAT : pattern.trim();
        return DateTimeFormatter.ofPattern(effective, Locale.ROOT).withZone(zone.toZoneId());
    }

    /**
     * Derives a date-only pattern from a date-time pattern.
     */
    private static String dateOnlyPattern(String pattern) {
        if (pattern == null || pattern.trim().isEmpty()) {
            return "yyyy-MM-dd";
        }
        StringBuilder result = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < pattern.length(); i++) {
            char c = pattern.charAt(i);
            if (c == '\'') {
                quoted = !quoted;
                result.append(c);
                continue;
            }
            if (!quoted && (c == 'H' || c == 'h' || c == 'm' || c == 's' || c == 'S')) {
                while (result.length() > 0
                        && Character.isWhitespace(result.charAt(result.length() - 1))) {
                    result.deleteCharAt(result.length() - 1);
                }
                break;
            }
            result.append(c);
        }
        String derived = result.toString().trim();
        return derived.isEmpty() ? "yyyy-MM-dd" : derived;
    }

    /**
     * Returns whether a raw property type should be rendered as an empty array when null.
     */
    private static boolean isArrayLike(Class<?> type) {
        return type != null && (type.isArray() || Collection.class.isAssignableFrom(type)
                || Iterable.class.isAssignableFrom(type));
    }

    /**
     * Writes {@link Date} with the configured immutable {@link DateTimeFormatter}.
     */
    private static final class FormattedDateSerializer extends StdSerializer<Date> {

        private static final long serialVersionUID = 1L;

        private final DateTimeFormatter formatter;

        private FormattedDateSerializer(DateTimeFormatter formatter) {
            super(Date.class);
            this.formatter = formatter;
        }

        @Override
        public void serialize(Date value, JsonGenerator gen, SerializerProvider provider)
                throws IOException {
            gen.writeString(formatter.format(value.toInstant()));
        }
    }

    /**
     * Writes booleans as {@code 1} and {@code 0}.
     */
    private static final class BooleanAsIntSerializer extends StdSerializer<Boolean> {

        private static final long serialVersionUID = 1L;

        private BooleanAsIntSerializer() {
            super(Boolean.class);
        }

        @Override
        public void serialize(Boolean value, JsonGenerator gen, SerializerProvider provider)
                throws IOException {
            gen.writeNumber(Boolean.TRUE.equals(value) ? 1 : 0);
        }
    }

    /**
     * Writes java.time values as epoch milliseconds in the configured time zone.
     *
     * @param <T> the value type
     */
    private static final class EpochMillisSerializer<T> extends StdSerializer<T> {

        private static final long serialVersionUID = 1L;

        private final ZoneId zone;

        private EpochMillisSerializer(Class<T> type, ZoneId zone) {
            super(type);
            this.zone = zone;
        }

        @Override
        public void serialize(T value, JsonGenerator gen, SerializerProvider provider)
                throws IOException {
            if (value instanceof LocalDateTime) {
                gen.writeNumber(((LocalDateTime) value).atZone(zone).toInstant().toEpochMilli());
            } else if (value instanceof LocalDate) {
                gen.writeNumber(((LocalDate) value).atStartOfDay(zone).toInstant().toEpochMilli());
            } else {
                gen.writeNull();
            }
        }
    }

    /**
     * Writes a configured replacement value for a null bean property.
     */
    private static final class NullValueSerializer extends StdSerializer<Object> {

        private static final long serialVersionUID = 1L;

        private final SerializationConfig config;
        private final Class<?> rawType;

        private NullValueSerializer(SerializationConfig config, Class<?> rawType) {
            super(Object.class);
            this.config = config;
            this.rawType = rawType;
        }

        @Override
        public void serialize(Object value, JsonGenerator gen, SerializerProvider provider)
                throws IOException {
            if (config.isNullStringAsEmpty() && String.class.equals(rawType)) {
                gen.writeString("");
            } else if (config.isNullBoolAsFalse() && Boolean.class.equals(rawType)) {
                gen.writeBoolean(false);
            } else if (config.isNullNumberAsZero() && Number.class.isAssignableFrom(rawType)) {
                gen.writeNumber(0);
            } else if (config.isNullArrayAsEmpty() && isArrayLike(rawType)) {
                gen.writeStartArray();
                gen.writeEndArray();
            } else {
                gen.writeNull();
            }
        }
    }

    /**
     * Assigns null serializers to bean properties so configured replacements take effect.
     */
    private static final class NullSerializerModifier extends BeanSerializerModifier {

        private final SerializationConfig config;

        private NullSerializerModifier(SerializationConfig config) {
            this.config = config;
        }

        @Override
        public List<BeanPropertyWriter> changeProperties(com.fasterxml.jackson.databind.SerializationConfig config,
                                                         com.fasterxml.jackson.databind.BeanDescription beanDesc,
                                                         List<BeanPropertyWriter> beanProperties) {
            Iterator<BeanPropertyWriter> iterator = beanProperties.iterator();
            while (iterator.hasNext()) {
                BeanPropertyWriter writer = iterator.next();
                Class<?> rawType = writer.getType() == null ? Object.class
                        : writer.getType().getRawClass();
                writer.assignNullSerializer(new NullValueSerializer(this.config, rawType));
            }
            return beanProperties;
        }
    }
}
