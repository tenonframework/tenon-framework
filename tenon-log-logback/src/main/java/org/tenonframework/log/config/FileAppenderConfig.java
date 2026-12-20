package org.tenonframework.log.config;

/**
 * Settings for the rolling file appender.
 *
 * @author Tang
 */
public final class FileAppenderConfig extends AppenderConfig {

    private String name = "logs/${app.name}";
    private String extension = ".log";
    private String maxFileSize = "10 MB";
    private int maxHistory = 7;

    /**
     * Creates a new FileAppenderConfig with file logging disabled by default.
     */
    public FileAppenderConfig() {
        setEnabled(false);
    }

    /**
     * Returns the base file name, which may contain placeholders such as {@code ${app.name}}.
     * @return the base file name
     */
    public String getName() {
        return name;
    }

    /**
     * Sets the base file name.
     * @param name the base file name
     */
    public void setName(String name) {
        if (name != null && !name.trim().isEmpty()) {
            this.name = name.trim();
        }
    }

    /**
     * Returns the file extension appended to the base name.
     * @return the extension
     */
    public String getExtension() {
        return extension;
    }

    /**
     * Sets the file extension appended to the base name.
     * @param extension the extension
     */
    public void setExtension(String extension) {
        if (extension != null && !extension.trim().isEmpty()) {
            this.extension = extension.trim();
        }
    }

    /**
     * Returns the maximum size of a single log file before rotation.
     * @return the size text
     */
    public String getMaxFileSize() {
        return maxFileSize;
    }

    /**
     * Sets the maximum size of a single log file before rotation.
     * @param maxFileSize the size text, for example {@code 10 MB}
     */
    public void setMaxFileSize(String maxFileSize) {
        if (maxFileSize != null && !maxFileSize.trim().isEmpty()) {
            this.maxFileSize = maxFileSize.trim();
        }
    }

    /**
     * Returns the number of rolled files to keep.
     * @return the history count
     */
    public int getMaxHistory() {
        return maxHistory;
    }

    /**
     * Sets the number of rolled files to keep.
     * @param maxHistory the history count
     */
    public void setMaxHistory(int maxHistory) {
        if (maxHistory > 0) {
            this.maxHistory = maxHistory;
        }
    }
}
