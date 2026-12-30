package org.tenonframework.web.shiro;

import org.apache.shiro.authc.AuthenticationException;
import org.apache.shiro.authc.IncorrectCredentialsException;
import org.apache.shiro.authc.UsernamePasswordToken;
import org.apache.shiro.authc.credential.SimpleCredentialsMatcher;
import org.apache.shiro.mgt.DefaultSecurityManager;
import org.apache.shiro.subject.Subject;
import org.apache.shiro.util.ThreadContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Regression tests for salted digest credential matching in {@link YamlRealm}.
 *
 * @author Tang
 */
class YamlRealmTest {

    @AfterEach
    void clear() {
        ThreadContext.remove();
    }

    @Test
    void clearTextPasswordIsVerifiedByDigestMatcher() {
        ShiroConfiguration config = new ShiroConfiguration()
                .addUser(new ShiroConfiguration.UserDefinition("admin", "secret", "admin"));
        DefaultSecurityManager manager = new DefaultSecurityManager(new YamlRealm(config));
        assertEquals("admin", authenticate(manager, "admin", "secret"));
        assertThrows(IncorrectCredentialsException.class,
                () -> authenticate(manager, "admin", "wrong"));
    }

    @Test
    void preHashedPasswordAuthenticatesWithoutClearText() {
        String encoded = YamlRealm.encodePassword("secret", "admin");
        assertTrue(encoded.startsWith(YamlRealm.HASH_PREFIX));
        ShiroConfiguration config = new ShiroConfiguration()
                .addUser(new ShiroConfiguration.UserDefinition("admin", encoded, "admin"));
        DefaultSecurityManager manager = new DefaultSecurityManager(new YamlRealm(config));
        assertEquals("admin", authenticate(manager, "admin", "secret"));
        assertThrows(IncorrectCredentialsException.class,
                () -> authenticate(manager, "admin", "wrong"));
    }

    @Test
    void customMatcherReceivesDeclaredCredentialVerbatim() {
        ShiroConfiguration config = new ShiroConfiguration()
                .addUser(new ShiroConfiguration.UserDefinition("admin", "custom-secret", "admin"));
        DefaultSecurityManager manager = new DefaultSecurityManager(
                new YamlRealm(config, new SimpleCredentialsMatcher()));
        assertEquals("admin", authenticate(manager, "admin", "custom-secret"));
    }

    @Test
    void malformedHashedCredentialIsRejected() {
        ShiroConfiguration config = new ShiroConfiguration()
                .addUser(new ShiroConfiguration.UserDefinition("admin", "$tenon$broken", "admin"));
        DefaultSecurityManager manager = new DefaultSecurityManager(new YamlRealm(config));
        assertThrows(AuthenticationException.class,
                () -> authenticate(manager, "admin", "secret"));
    }

    private static Object authenticate(DefaultSecurityManager manager,
                                       String username, String password) {
        Subject subject = new Subject.Builder(manager).buildSubject();
        subject.login(new UsernamePasswordToken(username, password));
        return subject.getPrincipal();
    }
}
