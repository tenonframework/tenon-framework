package org.tenonframework.server.websocket;

import java.net.URI;
import java.util.Collection;
import java.util.Collections;
import java.util.Locale;

/**
 * Origin validator for WebSocket upgrade requests.
 *
 * <p>When {@code allowedOrigins} is configured, the {@code Origin} header must match one of the
 * configured entries (exact match or {@code https://*.example.com} subdomain wildcard). When no
 * whitelist is configured, the default policy is same-origin: the origin's scheme and host must
 * match the request's {@code Host} header and scheme. Requests without an {@code Origin} header
 * are allowed because non-browser clients do not send one; cross-site WebSocket hijacking is a
 * browser-driven attack that always carries an {@code Origin} header.</p>
 *
 * @author Tang
 */
public final class WebSocketOriginChecker {

    private static final String WILDCARD = "*";

    private WebSocketOriginChecker() {
    }

    /**
     * Returns whether an upgrade request carries the {@code Upgrade: websocket} token.
     * @param upgrade the Upgrade header
     * @param connection the Connection header
     * @return {@code true} for a WebSocket upgrade
     */
    public static boolean isWebSocketUpgrade(String upgrade, String connection) {
        if (upgrade == null || !"websocket".equalsIgnoreCase(upgrade.trim())) {
            return false;
        }
        if (connection == null) {
            return false;
        }
        for (String token : connection.split(",")) {
            if ("upgrade".equalsIgnoreCase(token.trim())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Checks whether the {@code Origin} header is permitted for the given request.
     * @param origin the Origin header, may be {@code null}
     * @param host the Host header, may be {@code null}
     * @param scheme the request scheme, for example {@code http} or {@code https}
     * @param allowedOrigins the explicit whitelist, empty for same-origin policy
     * @return {@code true} when allowed
     */
    public static boolean isAllowed(String origin, String host, String scheme,
                                    Collection<String> allowedOrigins) {
        if (origin == null || origin.trim().isEmpty()) {
            return true;
        }
        String value = origin.trim();
        Collection<String> whitelist = allowedOrigins == null
                ? Collections.emptyList() : allowedOrigins;
        for (String entry : whitelist) {
            if (entry == null || entry.trim().isEmpty()) {
                continue;
            }
            String pattern = entry.trim();
            if (WILDCARD.equals(pattern)) {
                return true;
            }
            if (pattern.equalsIgnoreCase(value)) {
                return true;
            }
            int star = pattern.indexOf('*');
            if (star > 0) {
                String prefix = pattern.substring(0, star);
                String suffix = pattern.substring(star + 1);
                if (value.length() > prefix.length() + suffix.length()
                        && value.regionMatches(true, 0, prefix, 0, prefix.length())
                        && value.regionMatches(true,
                                value.length() - suffix.length(), suffix, 0, suffix.length())) {
                    return true;
                }
            }
        }
        if (host == null || host.trim().isEmpty()) {
            return false;
        }
        return isSameOrigin(value, host.trim(), scheme);
    }

    private static boolean isSameOrigin(String origin, String host, String scheme) {
        URI parsed;
        try {
            parsed = URI.create(origin);
        } catch (IllegalArgumentException e) {
            return false;
        }
        String originScheme = parsed.getScheme();
        if (originScheme == null || parsed.getHost() == null || parsed.getAuthority() == null) {
            return false;
        }
        if (scheme != null && !originScheme.equalsIgnoreCase(scheme)) {
            return false;
        }
        String expectedHost = normalizeHost(host, scheme);
        String actualHost = normalizeHost(parsed.getAuthority(), originScheme);
        return expectedHost != null && expectedHost.equals(actualHost);
    }

    private static String normalizeHost(String authority, String scheme) {
        String value = authority.toLowerCase(Locale.ROOT);
        String defaultPort = "https".equalsIgnoreCase(scheme) || "wss".equalsIgnoreCase(scheme)
                ? ":443" : ":80";
        if (value.endsWith(defaultPort)) {
            return value.substring(0, value.length() - defaultPort.length());
        }
        return value;
    }
}
