package org.tenonframework.web.shiro;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Apache Shiro settings for the Tenon web layer.
 *
 * <p>An instance can be declared as a {@code @Bean} for programmatic configuration, or built by
 * {@link ShiroConfigLoader} from the {@code web.security.shiro} section of {@code config.yml}.
 * Adding the module to the classpath activates the integration; when no filter chain is
 * configured the interceptor is a no-op, so existing routes remain untouched.</p>
 *
 * @author Tang
 */
public final class ShiroConfiguration {

    /** Default session cookie name, deliberately different from servlet containers. */
    public static final String DEFAULT_SESSION_COOKIE = "TENONSESSIONID";

    /** Default native session timeout in milliseconds (30 minutes). */
    public static final long DEFAULT_SESSION_TIMEOUT = 1_800_000L;

    /** Default hash algorithm for YAML-declared credentials. */
    public static final String DEFAULT_CREDENTIAL_HASH_ALGORITHM = "SHA-256";

    /** Default hash iterations for YAML-declared credentials. */
    public static final int DEFAULT_CREDENTIAL_HASH_ITERATIONS = 10_000;

    private boolean enabled = true;
    private String loginUrl;
    private String unauthorizedUrl;
    private String sessionCookieName = DEFAULT_SESSION_COOKIE;
    private boolean sessionCookieSecure = true;
    private long sessionTimeout = DEFAULT_SESSION_TIMEOUT;
    private String credentialHashAlgorithm = DEFAULT_CREDENTIAL_HASH_ALGORITHM;
    private int credentialHashIterations = DEFAULT_CREDENTIAL_HASH_ITERATIONS;
    private final List<UserDefinition> users = new ArrayList<>();
    private final Map<String, List<String>> roles = new LinkedHashMap<>();
    private final Map<String, List<ShiroChainRule>> filterChains = new LinkedHashMap<>();

    /**
     * Returns whether Shiro handling is enabled.
     * @return the result
     */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * Enables or disables Shiro handling.
     * @param enabled the enabled flag
     * @return this configuration
     */
    public ShiroConfiguration setEnabled(boolean enabled) {
        this.enabled = enabled;
        return this;
    }

    /**
     * Returns the redirect target for unauthenticated requests, or {@code null} for a 401 response.
     * @return the URL
     */
    public String getLoginUrl() {
        return loginUrl;
    }

    /**
     * Sets the redirect target for unauthenticated requests.
     * @param loginUrl the URL, may be {@code null}
     * @return this configuration
     */
    public ShiroConfiguration setLoginUrl(String loginUrl) {
        this.loginUrl = blankToNull(loginUrl);
        return this;
    }

    /**
     * Returns the redirect target for unauthorized requests, or {@code null} for a 403 response.
     * @return the URL
     */
    public String getUnauthorizedUrl() {
        return unauthorizedUrl;
    }

    /**
     * Sets the redirect target for unauthorized requests.
     * @param unauthorizedUrl the URL, may be {@code null}
     * @return this configuration
     */
    public ShiroConfiguration setUnauthorizedUrl(String unauthorizedUrl) {
        this.unauthorizedUrl = blankToNull(unauthorizedUrl);
        return this;
    }

    /**
     * Returns the cookie name used to carry the Shiro native session id.
     * @return the cookie name
     */
    public String getSessionCookieName() {
        return sessionCookieName;
    }

    /**
     * Sets the cookie name used to carry the Shiro native session id.
     * @param sessionCookieName the cookie name
     * @return this configuration
     */
    public ShiroConfiguration setSessionCookieName(String sessionCookieName) {
        if (sessionCookieName != null && !sessionCookieName.trim().isEmpty()) {
            this.sessionCookieName = sessionCookieName.trim();
        }
        return this;
    }

    /**
     * Returns whether the session cookie carries the {@code Secure} attribute.
     * @return {@code true} by default; set to {@code false} only for plain HTTP deployments
     */
    public boolean isSessionCookieSecure() {
        return sessionCookieSecure;
    }

    /**
     * Sets whether the session cookie carries the {@code Secure} attribute.
     * @param sessionCookieSecure the secure flag
     * @return this configuration
     */
    public ShiroConfiguration setSessionCookieSecure(boolean sessionCookieSecure) {
        this.sessionCookieSecure = sessionCookieSecure;
        return this;
    }

    /**
     * Returns the native session timeout in milliseconds.
     * @return the timeout
     */
    public long getSessionTimeout() {
        return sessionTimeout;
    }

    /**
     * Sets the native session timeout in milliseconds.
     * @param sessionTimeout the timeout, values below one second are ignored
     * @return this configuration
     */
    public ShiroConfiguration setSessionTimeout(long sessionTimeout) {
        if (sessionTimeout >= 1000L) {
            this.sessionTimeout = sessionTimeout;
        }
        return this;
    }

    /**
     * Returns an unmodifiable view of the configured users.
     * @return the users
     */
    public List<UserDefinition> getUsers() {
        return Collections.unmodifiableList(users);
    }

    /**
     * Replaces the configured users.
     * @param users the users
     * @return this configuration
     */
    public ShiroConfiguration setUsers(Iterable<UserDefinition> users) {
        this.users.clear();
        if (users != null) {
            for (UserDefinition user : users) {
                if (user != null) {
                    this.users.add(user);
                }
            }
        }
        return this;
    }

    /**
     * Adds a user definition.
     * @param user the user
     * @return this configuration
     */
    public ShiroConfiguration addUser(UserDefinition user) {
        if (user != null) {
            users.add(user);
        }
        return this;
    }

    /**
     * Finds a configured user by name.
     * @param username the username
     * @return the user, or {@code null} when unknown
     */
    public UserDefinition findUser(String username) {
        if (username == null) {
            return null;
        }
        for (UserDefinition user : users) {
            if (username.equals(user.getUsername())) {
                return user;
            }
        }
        return null;
    }

    /**
     * Returns an unmodifiable view of the role-to-permissions mapping.
     * @return the roles
     */
    public Map<String, List<String>> getRoles() {
        return Collections.unmodifiableMap(roles);
    }

    /**
     * Replaces the role-to-permissions mapping.
     * @param roles the roles
     * @return this configuration
     */
    public ShiroConfiguration setRoles(Map<String, ? extends Iterable<String>> roles) {
        this.roles.clear();
        if (roles != null) {
            for (Map.Entry<String, ? extends Iterable<String>> entry : roles.entrySet()) {
                addRole(entry.getKey(), entry.getValue());
            }
        }
        return this;
    }

    /**
     * Adds or replaces a role with its permissions.
     * @param role the role name
     * @param permissions the permission strings
     * @return this configuration
     */
    public ShiroConfiguration addRole(String role, Iterable<String> permissions) {
        if (role == null || role.trim().isEmpty()) {
            return this;
        }
        List<String> values = new ArrayList<>();
        if (permissions != null) {
            for (String permission : permissions) {
                if (permission != null && !permission.trim().isEmpty()) {
                    values.add(permission.trim());
                }
            }
        }
        roles.put(role.trim(), Collections.unmodifiableList(values));
        return this;
    }

    /**
     * Resolves the permissions granted to the given roles, including directly declared ones.
     * @param roleNames the role names
     * @return the permission strings
     */
    public List<String> permissionsOf(Iterable<String> roleNames) {
        List<String> result = new ArrayList<>();
        if (roleNames == null) {
            return result;
        }
        for (String role : roleNames) {
            List<String> permissions = roles.get(role);
            if (permissions != null) {
                for (String permission : permissions) {
                    if (!result.contains(permission)) {
                        result.add(permission);
                    }
                }
            }
        }
        return result;
    }

    /**
     * Returns the ordered, first-match-wins filter chain definitions.
     * @return an unmodifiable view of pattern to rules
     */
    public Map<String, List<ShiroChainRule>> getFilterChains() {
        return Collections.unmodifiableMap(filterChains);
    }

    /**
     * Replaces the filter chain definitions, preserving insertion order.
     * @param chains pattern to definition text
     * @return this configuration
     */
    public ShiroConfiguration setFilterChains(Map<String, String> chains) {
        filterChains.clear();
        if (chains != null) {
            for (Map.Entry<String, String> entry : chains.entrySet()) {
                addFilterChain(entry.getKey(), entry.getValue());
            }
        }
        return this;
    }

    /**
     * Adds a filter chain definition.
     * @param pattern the Ant-style path pattern
     * @param definition the comma-separated rule definition
     * @return this configuration
     */
    public ShiroConfiguration addFilterChain(String pattern, String definition) {
        if (pattern == null || pattern.trim().isEmpty()) {
            return this;
        }
        String normalized = pattern.trim();
        filterChains.put(normalized, Collections.unmodifiableList(ShiroChainRule.parse(definition)));
        return this;
    }

    /**
     * Adds a filter chain definition from already parsed rules.
     * @param pattern the Ant-style path pattern
     * @param rules the rules
     * @return this configuration
     */
    public ShiroConfiguration addFilterChain(String pattern, List<ShiroChainRule> rules) {
        if (pattern == null || pattern.trim().isEmpty()) {
            return this;
        }
        filterChains.put(pattern.trim(), rules == null ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(rules)));
        return this;
    }

    /**
     * Returns the hash algorithm used for YAML-declared credentials.
     * @return the algorithm name
     */
    public String getCredentialHashAlgorithm() {
        return credentialHashAlgorithm;
    }

    /**
     * Sets the hash algorithm used for YAML-declared credentials.
     * @param algorithm one of {@code SHA-256}, {@code SHA-384} or {@code SHA-512}
     * @return this configuration
     */
    public ShiroConfiguration setCredentialHashAlgorithm(String algorithm) {
        if (algorithm == null || !("SHA-256".equalsIgnoreCase(algorithm.trim())
                || "SHA-384".equalsIgnoreCase(algorithm.trim())
                || "SHA-512".equalsIgnoreCase(algorithm.trim()))) {
            throw new IllegalArgumentException(
                    "Unsupported credential hash algorithm: " + algorithm);
        }
        this.credentialHashAlgorithm = algorithm.trim().toUpperCase(java.util.Locale.ROOT);
        return this;
    }

    /**
     * Returns the hash iteration count used for YAML-declared credentials.
     * @return the iteration count
     */
    public int getCredentialHashIterations() {
        return credentialHashIterations;
    }

    /**
     * Sets the hash iteration count used for YAML-declared credentials.
     * @param iterations the iteration count, between 1 and 1,000,000
     * @return this configuration
     */
    public ShiroConfiguration setCredentialHashIterations(int iterations) {
        if (iterations < 1 || iterations > 1_000_000) {
            throw new IllegalArgumentException("Invalid credential hash iterations: " + iterations);
        }
        this.credentialHashIterations = iterations;
        return this;
    }

    /**
     * Returns a readable representation of this configuration.
     * @return the result
     */
    @Override
    public String toString() {
        return "ShiroConfiguration{enabled=" + enabled + ", loginUrl=" + loginUrl
                + ", unauthorizedUrl=" + unauthorizedUrl + ", sessionCookieName=" + sessionCookieName
                + ", sessionCookieSecure=" + sessionCookieSecure
                + ", sessionTimeout=" + sessionTimeout
                + ", credentialHashAlgorithm=" + credentialHashAlgorithm
                + ", credentialHashIterations=" + credentialHashIterations
                + ", users=" + users.size()
                + ", roles=" + roles.keySet() + ", filterChains=" + filterChains.keySet() + "}";
    }

    private static String blankToNull(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    /**
     * A YAML-declared user with its roles and direct permissions.
     *
     * @author Tang
     */
    public static final class UserDefinition {

        private String username;
        private String password;
        private final List<String> roles = new ArrayList<>();
        private final List<String> permissions = new ArrayList<>();

        /**
         * Creates an empty user definition.
         */
        public UserDefinition() {
        }

        /**
         * Creates a user definition.
         * @param username the username
         * @param password the clear-text password
         * @param roles the role names
         */
        public UserDefinition(String username, String password, String... roles) {
            this.username = username;
            this.password = password;
            if (roles != null) {
                this.roles.addAll(Arrays.asList(roles));
            }
        }

        /**
         * Returns the username.
         * @return the username
         */
        public String getUsername() {
            return username;
        }

        /**
         * Sets the username.
         * @param username the username
         * @return this definition
         */
        public UserDefinition setUsername(String username) {
            this.username = blankToNull(username);
            return this;
        }

        /**
         * Returns the clear-text password.
         * @return the password
         */
        public String getPassword() {
            return password;
        }

        /**
         * Sets the clear-text password.
         * @param password the password
         * @return this definition
         */
        public UserDefinition setPassword(String password) {
            this.password = password;
            return this;
        }

        /**
         * Returns an unmodifiable view of the role names.
         * @return the roles
         */
        public List<String> getRoles() {
            return Collections.unmodifiableList(roles);
        }

        /**
         * Replaces the role names.
         * @param roles the roles
         * @return this definition
         */
        public UserDefinition setRoles(Iterable<String> roles) {
            this.roles.clear();
            addAll(this.roles, roles);
            return this;
        }

        /**
         * Returns an unmodifiable view of the direct permissions.
         * @return the permissions
         */
        public List<String> getPermissions() {
            return Collections.unmodifiableList(permissions);
        }

        /**
         * Replaces the direct permissions.
         * @param permissions the permissions
         * @return this definition
         */
        public UserDefinition setPermissions(Iterable<String> permissions) {
            this.permissions.clear();
            addAll(this.permissions, permissions);
            return this;
        }

        /**
         * Resolves all permissions of this user using the given role mapping.
         * @param configuration the configuration holding role permissions
         * @return the permission strings
         */
        public List<String> resolvePermissions(ShiroConfiguration configuration) {
            List<String> result = configuration.permissionsOf(roles);
            for (String permission : permissions) {
                if (!result.contains(permission)) {
                    result.add(permission);
                }
            }
            return result;
        }

        /**
         * Returns a readable representation of this user.
         * @return the result
         */
        @Override
        public String toString() {
            return "UserDefinition{username=" + username + ", roles=" + roles
                    + ", permissions=" + permissions + "}";
        }

        private static void addAll(List<String> target, Iterable<String> values) {
            if (values != null) {
                for (String value : values) {
                    if (value != null && !value.trim().isEmpty()) {
                        target.add(value.trim());
                    }
                }
            }
        }
    }
}
