package org.tenonframework.web.shiro;

import org.apache.shiro.authc.AuthenticationException;
import org.apache.shiro.authc.AuthenticationInfo;
import org.apache.shiro.authc.AuthenticationToken;
import org.apache.shiro.authc.SimpleAuthenticationInfo;
import org.apache.shiro.authc.credential.CredentialsMatcher;
import org.apache.shiro.authc.credential.HashedCredentialsMatcher;
import org.apache.shiro.authz.AuthorizationInfo;
import org.apache.shiro.authz.SimpleAuthorizationInfo;
import org.apache.shiro.crypto.hash.SimpleHash;
import org.apache.shiro.lang.codec.Hex;
import org.apache.shiro.lang.util.ByteSource;
import org.apache.shiro.realm.AuthorizingRealm;
import org.apache.shiro.subject.PrincipalCollection;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * Shiro realm backed by the users, roles and permissions declared in {@code config.yml}.
 *
 * <p>By default this realm uses a salted {@link HashedCredentialsMatcher} instead of clear-text
 * comparison. Password values in {@code config.yml} may be either clear text (hashed on lookup
 * using a username-derived salt and the configured algorithm and iterations) or pre-hashed in
 * the {@code $tenon$<saltHex>$<hashHex>} format produced by
 * {@link #encodePassword(String, String)}. Pre-hashed values are recommended for production.</p>
 *
 * <p>Applications that supply a custom {@code @Bean CredentialsMatcher} keep full control over
 * credential representation; in that case the declared password is passed through verbatim.</p>
 *
 * @author Tang
 */
public final class YamlRealm extends AuthorizingRealm {

    /** Prefix of a pre-hashed YAML password value. */
    public static final String HASH_PREFIX = "$tenon$";

    private final ShiroConfiguration configuration;
    private final boolean hashCredentials;

    /**
     * Creates the realm from a resolved configuration with salted digest credentials matching.
     * @param configuration the Shiro configuration
     */
    public YamlRealm(ShiroConfiguration configuration) {
        super(defaultMatcher(configuration));
        this.configuration = configuration == null ? new ShiroConfiguration() : configuration;
        this.hashCredentials = true;
        setName("tenonYamlRealm");
    }

    /**
     * Creates the realm with a custom credentials matcher.
     * @param configuration the Shiro configuration
     * @param matcher the credentials matcher
     */
    public YamlRealm(ShiroConfiguration configuration, CredentialsMatcher matcher) {
        super(matcher);
        this.configuration = configuration == null ? new ShiroConfiguration() : configuration;
        this.hashCredentials = false;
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
     * Encodes a clear-text password into the {@code $tenon$<saltHex>$<hashHex>} format using the
     * default algorithm and iterations and a username-derived salt.
     * @param rawPassword the clear-text password
     * @param username the username
     * @return the encoded credential suitable for {@code config.yml}
     */
    public static String encodePassword(String rawPassword, String username) {
        return encodePassword(rawPassword, username,
                ShiroConfiguration.DEFAULT_CREDENTIAL_HASH_ALGORITHM,
                ShiroConfiguration.DEFAULT_CREDENTIAL_HASH_ITERATIONS);
    }

    /**
     * Encodes a clear-text password into the {@code $tenon$<saltHex>$<hashHex>} format.
     * @param rawPassword the clear-text password
     * @param username the username
     * @param algorithm the hash algorithm, one of {@code SHA-256}, {@code SHA-384} or {@code SHA-512}
     * @param iterations the hash iterations, between 1 and 1,000,000
     * @return the encoded credential suitable for {@code config.yml}
     */
    public static String encodePassword(String rawPassword, String username,
                                        String algorithm, int iterations) {
        if (rawPassword == null) {
            throw new IllegalArgumentException("Password must not be null");
        }
        if (iterations < 1 || iterations > 1_000_000) {
            throw new IllegalArgumentException("Invalid hash iterations: " + iterations);
        }
        byte[] salt = usernameSalt(username);
        String hash = new SimpleHash(algorithm, rawPassword, ByteSource.Util.bytes(salt), iterations)
                .toHex();
        return HASH_PREFIX + Hex.encodeToString(salt) + "$" + hash;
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
        String stored = user.getPassword();
        if (!hashCredentials || stored == null) {
            return new SimpleAuthenticationInfo(user.getUsername(), stored, getName());
        }
        if (stored.startsWith(HASH_PREFIX)) {
            return hashedInfo(user.getUsername(), stored);
        }
        byte[] salt = usernameSalt(user.getUsername());
        String digest = digest(stored, salt, configuration.getCredentialHashAlgorithm(),
                configuration.getCredentialHashIterations());
        return new SimpleAuthenticationInfo(user.getUsername(), digest,
                ByteSource.Util.bytes(salt), getName());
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

    private static HashedCredentialsMatcher defaultMatcher(ShiroConfiguration configuration) {
        ShiroConfiguration cfg = configuration == null ? new ShiroConfiguration() : configuration;
        HashedCredentialsMatcher matcher =
                new HashedCredentialsMatcher(cfg.getCredentialHashAlgorithm());
        matcher.setHashIterations(cfg.getCredentialHashIterations());
        matcher.setStoredCredentialsHexEncoded(true);
        matcher.setHashSalted(true);
        return matcher;
    }

    private AuthenticationInfo hashedInfo(String username, String stored)
            throws AuthenticationException {
        String[] parts = stored.substring(HASH_PREFIX.length()).split("\\$", -1);
        if (parts.length != 2 || parts[0].isEmpty() || parts[1].isEmpty()) {
            throw new AuthenticationException("Malformed stored credential for user '" + username + "'");
        }
        byte[] salt;
        try {
            salt = Hex.decode(parts[0]);
        } catch (IllegalArgumentException e) {
            throw new AuthenticationException("Malformed credential salt for user '" + username + "'", e);
        }
        return new SimpleAuthenticationInfo(username, parts[1],
                ByteSource.Util.bytes(salt), getName());
    }

    private static byte[] usernameSalt(String username) {
        try {
            return MessageDigest.getInstance("SHA-256")
                    .digest((username == null ? "" : username).getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    private static String digest(String raw, byte[] salt, String algorithm, int iterations) {
        return new SimpleHash(algorithm, raw, ByteSource.Util.bytes(salt), iterations).toHex();
    }
}
