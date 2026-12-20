package org.tenonframework.log.config;

/**
 * Common settings shared by all appenders.
 *
 * @author Tang
 */
public class AppenderConfig {

    private String level = "INFO";
    private boolean enabled = true;

    /**
     * Returns the threshold level of this appender.
     * @return the level name
     */
    public String getLevel() {
        return level;
    }

    /**
     * Sets the threshold level of this appender.
     * @param level the level name
     */
    public void setLevel(String level) {
        if (level != null && !level.trim().isEmpty()) {
            this.level = level.trim();
        }
    }

    /**
     * Returns whether this appender is enabled.
     * @return {@code true} when enabled
     */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * Sets whether this appender is enabled.
     * @param enabled the enabled flag
     */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }
}
