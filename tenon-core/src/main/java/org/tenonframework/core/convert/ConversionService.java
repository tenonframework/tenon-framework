package org.tenonframework.core.convert;

/**
 * Strategy for converting textual values into target types.
 *
 * @author Tang
 */
public interface ConversionService {

    /**
     * Converts the given value to the target type.
     * @param text the text
     * @param targetType the targetType
     * @return the result
     */
    <T> T convert(String text, Class<T> targetType);

    /**
     * Checks whether this converter supports the target type.
     * @param targetType the targetType
     * @return the result
     */
    boolean canConvert(Class<?> targetType);
}
