package org.tenonframework.web.shiro;

import org.apache.shiro.subject.Subject;
import org.apache.shiro.util.ThreadContext;
import org.tenonframework.aop.aspect.SecurityContext;

/**
 * Bridges the thread-bound Shiro subject to {@link SecurityContext} so that Guice AOP advice
 * such as {@link org.tenonframework.aop.aspect.SecurityAdvice} enforces {@code @RequiresRole}
 * against the Shiro login state.
 *
 * <p>Registered via Java SPI. Only authenticated subjects are exposed; remembered-but-not-
 * authenticated subjects are rejected.</p>
 *
 * @author Tang
 */
public final class ShiroSubjectResolver implements SecurityContext.SubjectResolver {

    /**
     * Creates a new resolver.
     */
    public ShiroSubjectResolver() {
    }

    @Override
    public SecurityContext.Subject resolve() {
        Subject subject = ThreadContext.getSubject();
        if (subject == null || !subject.isAuthenticated()) {
            return null;
        }
        Object principal = subject.getPrincipal();
        String name = principal == null ? "" : String.valueOf(principal);
        return new SecurityContext.Subject(name, subject::hasRole);
    }
}
