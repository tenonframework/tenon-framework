package org.tenonframework.web.multipart;

/**
 * Raised when a multipart request is rejected by the framework.
 *
 * <p>The status code is intended for the HTTP response writer, for example {@code 400} when
 * uploads are disabled and {@code 413} when a configured size limit is exceeded.</p>
 *
 * @author Tang
 */
public class MultipartException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final int status;

    /**
     * Creates a multipart exception.
     * @param status the HTTP status code
     * @param message the detail message
     */
    public MultipartException(int status, String message) {
        super(message);
        this.status = status;
    }

    /**
     * Creates a multipart exception with a cause.
     * @param status the HTTP status code
     * @param message the detail message
     * @param cause the underlying cause
     */
    public MultipartException(int status, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
    }

    /**
     * Returns the HTTP status code associated with this rejection.
     * @return the status code
     */
    public int status() {
        return status;
    }
}
