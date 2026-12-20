package org.tenonframework.core.convert;

import org.tenonframework.core.tool.Assert;

/**
 * ConversionService implementation covering common Java types and enums.
 *
 * @author Tang
 */
public class DefaultConversionService implements ConversionService {

    /**
     * Converts the given value to the target type.
     * @param text the text
     * @param targetType the targetType
     * @return the result
     */
    @Override
    @SuppressWarnings("unchecked")
    public <T> T convert(String text, Class<T> targetType) {
        Assert.notNull(targetType, "targetType must not be null");
        if (text == null) {
            return null;
        }
        // The target is String, or the raw value is already assignable to the target type.
        if (targetType.isInstance(text)) {
            return targetType.cast(text);
        }
        String value = text.trim();
        if (targetType == String.class) {
            return targetType.cast(value);
        }
        if (targetType == int.class || targetType == Integer.class) {
            return (T) Integer.valueOf(value);
        }
        if (targetType == long.class || targetType == Long.class) {
            return (T) Long.valueOf(value);
        }
        if (targetType == double.class || targetType == Double.class) {
            return (T) Double.valueOf(value);
        }
        if (targetType == boolean.class || targetType == Boolean.class) {
            return (T) Boolean.valueOf(value);
        }
        if (targetType == short.class || targetType == Short.class) {
            return (T) Short.valueOf(value);
        }
        if (targetType == byte.class || targetType == Byte.class) {
            return (T) Byte.valueOf(value);
        }
        if (targetType == float.class || targetType == Float.class) {
            return (T) Float.valueOf(value);
        }
        if (targetType.isEnum()) {
            return (T) Enum.valueOf((Class<? extends Enum>) targetType, value);
        }
        throw new IllegalArgumentException(
                "No converter for " + targetType.getName() + " from String '" + value + "'");
    }

    /**
     * Checks whether this converter supports the target type.
     * @param targetType the targetType
     * @return the result
     */
    @Override
    public boolean canConvert(Class<?> targetType) {
        if (targetType == null) {
            return false;
        }
        return targetType == String.class || targetType == int.class || targetType == Integer.class
                || targetType == long.class || targetType == Long.class
                || targetType == double.class || targetType == Double.class
                || targetType == boolean.class || targetType == Boolean.class
                || targetType == short.class || targetType == Short.class
                || targetType == byte.class || targetType == Byte.class
                || targetType == float.class || targetType == Float.class
                || targetType.isEnum();
    }
}
