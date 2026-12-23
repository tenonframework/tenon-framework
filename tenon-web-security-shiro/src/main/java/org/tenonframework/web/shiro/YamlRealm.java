package org.tenonframework.web.shiro;

import org.apache.shiro.authc.AuthenticationException;
import org.apache.shiro.authc.AuthenticationInfo;
import org.apache.shiro.authc.AuthenticationToken;
import org.apache.shiro.authc.SimpleAuthenticationInfo;
import org.apache.shiro.authc.credential.CredentialsMatcher;
import org.apache.shiro.authz.AuthorizationInfo;
import org.apache.shiro.authz.SimpleAuthorizationInfo;
import org.apache.shiro.realm.AuthorizingRealm;
import org.apache.shiro.subject.PrincipalCollection;

/**
 * Shiro realm backed by the users, roles and permissions declared in {@code config.yml}.
 *
 * <p>The default {@link org.apache.shiro.authc.credential.SimpleCredentialsMatcher} compares
 * clear-text passwords. Applications that store hashed credentials can contribute a
 * {@code @Bean Realm} (or a {@code @Bean CredentialsMatcher}) instead of using this realm.</p>
 *
 * @author Tang
 */
public final class YamlRealm extends AuthorizingRealm {

    private final ShiroConfiguration configuration;

    /**
     * Creates the realm from a resolved configuration.
     * @param configuration the Shiro configuration
     */
    public YamlRealm(ShiroConfiguration configuration) {
        this.configuration = configuration;
        setName("tenonYamlRealm");
    }

    /**
     * Creates the realm with a custom credentials matcher.
     * @param configuration the Shiro configuration
     * @param matcher the credentials matcher
     */
    public YamlRealm(ShiroConfiguration configuration, CredentialsMatcher matcher) {
        super(matcher);
        this.configuration = configuration;
        setName("tenonYamlRealm");
    }

    /**
     * Returns the configuration backing this realm.
     * @return the configuration
     */
    public ShiroConfiguration getConfiguration() {
        return configuration;
    }

    /**
     * Looks up the declared account for the token principal.
     * @param token the authentication token
     * @return the authentication info, or {@code null} for an unknown user
     * @throws AuthenticationException when lookup fails
     */
    @Override
    protected AuthenticationInfo doGetAuthenticationInfo(AuthenticationToken token)
            throws AuthenticationException {
        if (token == null || token.getPrincipal() == null) {
            return null;
        }
        String username = String.valueOf(token.getPrincipal());
        ShiroConfiguration.UserDefinition user = configuration.findUser(username);
        if (user == null) {
            return null;
        }
        return new SimpleAuthenticationInfo(user.getUsername(), user.getPassword(), getName());
    }

    /**
     * Resolves the roles and permissions of the primary principal.
     * @param principals the subject principals
     * @return the authorization info, or {@code null} for an unknown user
     */
    @Override
    protected AuthorizationInfo doGetAuthorizationInfo(PrincipalCollection principals) {
        if (principals == null || principals.getPrimaryPrincipal() == null) {
            return null;
        }
        ShiroConfiguration.UserDefinition user =
                configuration.findUser(String.valueOf(principals.getPrimaryPrincipal()));
        if (user == null) {
            return null;
        }
        SimpleAuthorizationInfo info = new SimpleAuthorizationInfo();
        info.addRoles(user.getRoles());
        info.addStringPermissions(user.resolvePermissions(configuration));
        return info;
    }
}
