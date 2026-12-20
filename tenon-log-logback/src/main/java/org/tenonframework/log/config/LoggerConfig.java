package org.tenonframework.log.config;

/**
 * Level settings for a single named logger.
 *
 * @author Tang
 */
public final class LoggerConfig {

    private String level;

    /**
     * Creates a new LoggerConfig with an inherited level.
     */
    public LoggerConfig() {
    }

    /**
     * Creates a new LoggerConfig with the given level.
     * @param level the level name
     */
    public LoggerConfig(String level) {
        setLevel(level);
    }

    /**
     * Returns the configured level name.
     * @return the level, or {@code null} when it should be inherited
     */
    public String getLevel() {
        return level;
    }

    /**
     * Sets the configured level name.
     * @param level the level, or {@code null} to inherit
     */
    public void setLevel(String level) {
        this.level = level == null || level.trim().isEmpty() ? null : level.trim();
    }
}
