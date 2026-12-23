package org.tenonframework.aop.aspect;

import org.tenonframework.core.thread.ThreadValue;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * Holder for the current security subject and its roles, backed by {@link ThreadValue}.
 *
 * @author Tang
 */
public final class SecurityContext {

    private static final ThreadValue<Subject> CURRENT = ThreadValue.newInstance();

    /**
     * Creates a new SecurityContext.
     */
    private SecurityContext() {
    }

    /**
     * Sets the current security subject.
     * @param subject the subject
     */
    public static void setSubject(Subject subject) {
        CURRENT.set(subject);
    }

    /**
     * Returns the current security subject.
     * @return the result
     */
    public static Subject getSubject() {
        return CURRENT.get();
    }

    /**
     * Clears the value associated with the current context.
     */
    public static void clear() {
        CURRENT.remove();
    }

    /**
     * Tenon framework class Subject.
     *
     * @author Tang
     */
    public static final class Subject {
        private final String name;
        private final Set<String> roles;

        /**
         * Creates a new Subject.
         * @param name the name
         * @param roles the roles
         */
        public Subject(String name, Set<String> roles) {
            this.name = name;
            this.roles = roles == null ? Collections.emptySet() : new HashSet<>(roles);
        }

        /**
         * Returns the name of this subject.
         * @return the result
         */
        public String getName() {
            return name;
        }

        /**
         * Checks whether the subject has the given role.
         * @param role the role
         * @return the result
         */
        public boolean hasRole(String role) {
            return roles.contains(role);
        }
    }
}
