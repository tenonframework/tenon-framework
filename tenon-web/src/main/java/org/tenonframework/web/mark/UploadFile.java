package org.tenonframework.web.mark;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Binds an uploaded file to a controller method parameter of type {@code UploadedFile} or
 * {@code List<UploadedFile>}. The optional value selects the multipart form field name; when
 * omitted, the parameter name is used.
 *
 * @author Tang
 */
@Documented
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
public @interface UploadFile {

    /**
     * Returns the multipart form field name.
     * @return the field name, or an empty string to use the parameter name
     */
    String value() default "";
}
