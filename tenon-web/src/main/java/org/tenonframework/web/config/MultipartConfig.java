package org.tenonframework.web.config;

/**
 * Configuration for {@code multipart/form-data} request handling.
 *
 * <p>By default uploads are enabled, a single file may be up to 1 MB, one request may carry up
 * to 10 MB in total, every file is spooled to disk, and the temporary directory is
 * {@code /tmp/tenon-upload}.</p>
 *
 * @author Tang
 */
public final class MultipartConfig {

    /** Default value of the enabled flag. */
    public static final boolean DEFAULT_ENABLED = true;

    /** Default maximum size of a single uploaded file, in bytes. */
    public static final long DEFAULT_MAX_FILE_SIZE = 1024L * 1024L;

    /** Default maximum size of one multipart request, in bytes. */
    public static final long DEFAULT_MAX_REQUEST_SIZE = 10L * 1024L * 1024L;

    /** Default threshold above which a file is written to disk; zero means always on disk. */
    public static final long DEFAULT_FILE_SIZE_THRESHOLD = 0L;

    /** Default directory used for temporary upload files. */
    public static final String DEFAULT_LOCATION = "/tmp/tenon-upload";

    private boolean enabled = DEFAULT_ENABLED;
    private long maxFileSize = DEFAULT_MAX_FILE_SIZE;
    private long maxRequestSize = DEFAULT_MAX_REQUEST_SIZE;
    private long fileSizeThreshold = DEFAULT_FILE_SIZE_THRESHOLD;
    private String location = DEFAULT_LOCATION;

    /**
     * Returns whether multipart uploads are accepted.
     * @return {@code true} when enabled
     */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * Sets whether multipart uploads are accepted.
     * @param enabled the enabled flag
     */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    /**
     * Returns the maximum size of a single uploaded file in bytes.
     * @return the maximum file size
     */
    public long getMaxFileSize() {
        return maxFileSize;
    }

    /**
     * Sets the maximum size of a single uploaded file in bytes. Non-positive values are ignored.
     * @param maxFileSize the maximum file size
     */
    public void setMaxFileSize(long maxFileSize) {
        if (maxFileSize > 0) {
            this.maxFileSize = maxFileSize;
        }
    }

    /**
     * Returns the maximum size of one multipart request in bytes.
     * @return the maximum request size
     */
    public long getMaxRequestSize() {
        return maxRequestSize;
    }

    /**
     * Sets the maximum size of one multipart request in bytes. Non-positive values are ignored.
     * @param maxRequestSize the maximum request size
     */
    public void setMaxRequestSize(long maxRequestSize) {
        if (maxRequestSize > 0) {
            this.maxRequestSize = maxRequestSize;
        }
    }

    /**
     * Returns the size threshold above which a file is spooled to disk.
     * @return the threshold in bytes, zero meaning every file is spooled
     */
    public long getFileSizeThreshold() {
        return fileSizeThreshold;
    }

    /**
     * Sets the size threshold above which a file is spooled to disk.
     * @param fileSizeThreshold the threshold in bytes, zero or greater
     */
    public void setFileSizeThreshold(long fileSizeThreshold) {
        if (fileSizeThreshold >= 0) {
            this.fileSizeThreshold = fileSizeThreshold;
        }
    }

    /**
     * Returns the directory used for temporary upload files.
     * @return the location
     */
    public String getLocation() {
        return location;
    }

    /**
     * Sets the directory used for temporary upload files.
     * @param location the location, blank values are ignored
     */
    public void setLocation(String location) {
        if (location != null && !location.trim().isEmpty()) {
            this.location = location.trim();
        }
    }

    /**
     * Returns a readable representation of this configuration.
     * @return the result
     */
    @Override
    public String toString() {
        return "MultipartConfig{enabled=" + enabled + ", maxFileSize=" + maxFileSize
                + ", maxRequestSize=" + maxRequestSize + ", fileSizeThreshold="
                + fileSizeThreshold + ", location='" + location + "'}";
    }
}
