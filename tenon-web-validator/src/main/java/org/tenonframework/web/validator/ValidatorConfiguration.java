package org.tenonframework.web.validator;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Validator settings, normally created by {@link ValidatorConfigLoader} from the
 * {@code web.validator} section of {@code config.yml}. An instance may also be declared as a
 * {@code @Bean} for programmatic configuration, which takes precedence over the YAML file.
 *
 * @author Tang
 */
public final class ValidatorConfiguration {

    private boolean enabled = true;
    private boolean failFast = false;
    private final Set<Class<?>> groups = new LinkedHashSet<>();

    /**
     * Creates a configuration with conventional defaults.
     */
    public ValidatorConfiguration() {
    }

    /**
     * Returns whether argument validation is enabled.
     * @return the result
     */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * Enables or disables argument validation.
     * @param enabled the enabled flag
     * @return this configuration
     */
    public ValidatorConfiguration setEnabled(boolean enabled) {
        this.enabled = enabled;
        return this;
    }

    /**
     * Returns whether validation stops at the first violation.
     * @return the result
     */
    public boolean isFailFast() {
        return failFast;
    }

    /**
     * Controls whether validation stops at the first violation.
     * @param failFast the fail-fast flag
     * @return this configuration
     */
    public ValidatorConfiguration setFailFast(boolean failFast) {
        this.failFast = failFast;
        return this;
    }

    /**
     * Returns the configured validation groups. An empty set means the default group.
     * @return an unmodifiable view of the groups
     */
    public List<Class<?>> getGroups() {
        return Collections.unmodifiableList(new ArrayList<>(groups));
    }

    /**
     * Adds validation groups.
     * @param groups the group classes
     * @return this configuration
     */
    public ValidatorConfiguration setGroups(Class<?>... groups) {
        return setGroups(Arrays.asList(groups == null ? new Class<?>[0] : groups));
    }

    /**
     * Replaces the validation groups.
     * @param groups the group classes
     * @return this configuration
     */
    public ValidatorConfiguration setGroups(Iterable<Class<?>> groups) {
        this.groups.clear();
        if (groups != null) {
            for (Class<?> group : groups) {
                if (group != null) {
                    this.groups.add(group);
                }
            }
        }
        return this;
    }
}
