package org.tenonframework.core.convert;

/**
 * Generic converter from a source type to a target type.
 *
 * @param <S> the source type
 * @param <T> the target type
 * @author Tang
 */
public interface Converter<S, T> {

    /**
     * Converts the given value to the target type.
     * @param source the source
     * @return the result
     */
    T convert(S source);
}
