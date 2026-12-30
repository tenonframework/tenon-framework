package org.tenonframework.aop.aspect;

import org.tenonframework.core.thread.ThreadValue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.ServiceLoader;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Holder for the current security subject and its roles, backed by {@link ThreadValue}.
 *
 * <p>An explicitly set subject takes precedence. When none is set, implementations of
 * {@link SubjectResolver} registered through Java SPI are consulted so that advice such as
 * {@link SecurityAdvice} can read the authentication state of the active security framework
 * (for example Apache Shiro) without coupling this module to it.</p>
 *
 * @author Tang
 */
public final class SecurityContext {

    private static final ThreadValue<Subject> CURRENT = ThreadValue.newInstance();
    private static volatile List<SubjectResolver> resolvers;

    /**
     * Creates a new SecurityContext.
     */
    private SecurityContext() {
    }

    /**
     * Sets the current security subject.
     * @param subject the subject, or {@code null} to remove the explicit value
     */
    public static void setSubject(Subject subject) {
        if (subject == null) {
            CURRENT.remove();
        } else {
            CURRENT.set(subject);
        }
    }

    /**
     * Returns the current security subject, falling back to SPI resolvers when no explicit
     * subject has been set on this thread.
     * @return the subject, or {@code null} when unauthenticated or unavailable
     */
    public static Subject getSubject() {
        Subject explicit = CURRENT.get();
        if (explicit != null) {
            return explicit;
        }
        for (SubjectResolver resolver : resolvedResolvers()) {
            Subject subject = resolver.resolve();
            if (subject != null) {
                return subject;
            }
        }
        return null;
    }

    /**
     * Clears the explicit subject associated with the current context. Framework-managed
     * thread state is owned by the framework and is not modified.
     */
    public static void clear() {
        CURRENT.remove();
    }

    private static List<SubjectResolver> resolvedResolvers() {
        List<SubjectResolver> loaded = resolvers;
        if (loaded == null) {
            loaded = new ArrayList<>();
            for (SubjectResolver resolver : ServiceLoader.load(SubjectResolver.class)) {
                loaded.add(resolver);
            }
            resolvers = List.copyOf(loaded);
            loaded = resolvers;
        }
        return loaded;
    }

    /**
     * Resolves the active subject from a security framework's thread-local state.
     *
     * @author Tang
     */
    public interface SubjectResolver {

        /**
         * Returns the authenticated subject for the current execution, or {@code null}.
         * @return the subject, or {@code null}
         */
        Subject resolve();
    }

    /**
     * Tenon framework class Subject.
     *
     * @author Tang
     */
    public static final class Subject {
        private final String name;
        private final Predicate<String> roleChecker;

        /**
         * Creates a new Subject from a fixed set of roles.
         * @param name the name
         * @param roles the roles
         */
        public Subject(String name, Set<String> roles) {
            Set<String> copy = roles == null ? Collections.emptySet() : new HashSet<>(roles);
            this.name = name;
            this.roleChecker = copy::contains;
        }

        /**
         * Creates a new Subject whose role checks are delegated to an external source.
         * @param name the name
         * @param roleChecker the role predicate
         */
        public Subject(String name, Predicate<String> roleChecker) {
            this.name = name;
            this.roleChecker = roleChecker == null ? role -> false : roleChecker;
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
            return role != null && roleChecker.test(role);
        }
    }
}
