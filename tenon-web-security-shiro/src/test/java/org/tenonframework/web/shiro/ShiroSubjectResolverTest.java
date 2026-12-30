package org.tenonframework.web.shiro;

import org.apache.shiro.authc.UsernamePasswordToken;
import org.apache.shiro.mgt.DefaultSecurityManager;
import org.apache.shiro.realm.SimpleAccountRealm;
import org.apache.shiro.subject.Subject;
import org.apache.shiro.util.ThreadContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.tenonframework.aop.aspect.AccessDeniedException;
import org.tenonframework.aop.aspect.SecurityAdvice;
import org.tenonframework.aop.aspect.SecurityContext;
import org.tenonframework.aop.advice.Invocation;
import org.tenonframework.aop.mark.RequiresRole;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Regression tests for the bridge between Guice AOP security advice and Shiro.
 *
 * @author Tang
 */
class ShiroSubjectResolverTest {

    @AfterEach
    void clear() {
        ThreadContext.remove();
        SecurityContext.clear();
    }

    @Test
    void requiresRoleReadsAuthenticatedShiroSubject() throws Throwable {
        SimpleAccountRealm realm = new SimpleAccountRealm("test");
        realm.addAccount("admin", "secret", "admin");
        DefaultSecurityManager manager = new DefaultSecurityManager(realm);
        Subject shiro = new Subject.Builder(manager).buildSubject();
        shiro.login(new UsernamePasswordToken("admin", "secret"));
        ThreadContext.bind(manager);
        ThreadContext.bind(shiro);

        SecurityContext.Subject resolved = SecurityContext.getSubject();
        assertEquals("admin", resolved.getName());
        assertTrue(resolved.hasRole("admin"));
        assertFalse(resolved.hasRole("guest"));

        RequiresRole required = Annotated.class.getMethod("restricted").getAnnotation(RequiresRole.class);
        assertEquals("ok", SecurityAdvice.INSTANCE.around(invocation(), required));
        assertThrows(AccessDeniedException.class, () -> SecurityAdvice.INSTANCE.around(
                invocation(), Annotated.class.getMethod("other").getAnnotation(RequiresRole.class)));
    }

    @Test
    void unauthenticatedSubjectIsNotExposed() {
        assertNull(SecurityContext.getSubject());

        DefaultSecurityManager manager = new DefaultSecurityManager(new SimpleAccountRealm("test"));
        Subject shiro = new Subject.Builder(manager).buildSubject();
        ThreadContext.bind(manager);
        ThreadContext.bind(shiro);
        assertNull(SecurityContext.getSubject());
    }

    @Test
    void explicitSubjectTakesPrecedenceOverShiro() {
        SecurityContext.setSubject(new SecurityContext.Subject("local", java.util.Set.of("ops")));
        assertEquals("local", SecurityContext.getSubject().getName());
        assertTrue(SecurityContext.getSubject().hasRole("ops"));
    }

    private static Invocation invocation() {
        return new Invocation() {
            @Override
            public Method method() {
                return null;
            }

            @Override
            public Object target() {
                return null;
            }

            @Override
            public Object[] arguments() {
                return new Object[0];
            }

            @Override
            public Object proceed() {
                return "ok";
            }

            @Override
            public Object proceed(Object[] arguments) {
                return "ok";
            }
        };
    }

    private static final class Annotated {
        @RequiresRole("admin")
        public void restricted() {
        }

        @RequiresRole("guest")
        public void other() {
        }
    }
}
