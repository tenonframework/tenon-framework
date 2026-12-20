package org.tenonframework.core.tool;

import java.lang.annotation.Annotation;
import java.lang.reflect.AnnotatedElement;
import java.util.Arrays;
import java.util.Optional;

/**
 * Utilities for finding merged annotations, including meta-annotations and alias attributes.
 *
 * @author Tang
 */
public final class AnnotationUtils {

    /**
     * Creates a new AnnotationUtils.
     */
    private AnnotationUtils() {
    }

    /**
     * Finds an annotation on an element, traversing meta-annotations.
     * @param element the element
     * @param annotationType the annotationType
     * @return the result
     */
    public static <A extends Annotation> A findMergedAnnotation(
            AnnotatedElement element, Class<A> annotationType) {
        // Directly present on the element.
        A direct = element.getAnnotation(annotationType);
        if (direct != null) {
            return direct;
        }
        // Meta-annotation: inspect all annotations on the element for the target annotation.
        for (Annotation candidate : element.getAnnotations()) {
            if (candidate.annotationType().isAnnotationPresent(annotationType)) {
                return annotationType.cast(
                        candidate.annotationType().getAnnotation(annotationType));
            }
        }
        return null;
    }

    /**
     * Checks whether the element is annotated with the given type.
     * @param element the element
     * @param type the type
     * @return the result
     */
    public static boolean isAnnotated(AnnotatedElement element, Class<? extends Annotation> type) {
        /**
         * Finds an annotation on an element, traversing meta-annotations.
         * @param element the element
         * @param type the type
         * @return the result
         */
        return findMergedAnnotation(element, type) != null;
    }

    /**
     * Returns the first annotation of the given type found on the element.
     * @param annotations the annotations
     * @param type the type
     * @return the result
     */
    public static <A extends Annotation> Optional<A> findFirst(
            Annotation[] annotations, Class<A> type) {
        return Arrays.stream(annotations)
                .filter(type::isInstance)
                .map(type::cast)
                .findFirst();
    }
}
