package org.tenonframework.web.config;

import org.tenonframework.core.config.ConfigResources;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.core.tool.PlaceholderResolver;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Trust boundary for client IP resolution behind reverse proxies.
 *
 * <p>Forwarded headers are only honored when the immediate peer is explicitly listed in
 * {@code web.trusted-proxies} as an IP address or CIDR block. With an empty default list,
 * {@code X-Forwarded-For} and similar client-supplied headers are ignored and requests are
 * attributed to the socket peer. When a trusted proxy chain is present, the rightmost
 * untrusted address in {@code X-Forwarded-For} is treated as the client IP, so a client
 * cannot spoof its address by prepending arbitrary entries.</p>
 *
 * @author Tang
 */
public final class ProxyTrustConfig {

    private static final Log LOG = LogFactory.getLog(ProxyTrustConfig.class);
    private static final String X_FORWARDED_FOR = "X-Forwarded-For";
    private static final String X_REAL_IP = "X-Real-IP";

    private final List<IpMatcher> trustedProxies;

    private ProxyTrustConfig(List<IpMatcher> trustedProxies) {
        this.trustedProxies = Collections.unmodifiableList(trustedProxies);
    }

    /** @return a configuration that trusts no proxy and ignores all forwarded headers */
    public static ProxyTrustConfig disabled() {
        return from(Collections.emptyList());
    }

    /**
     * Loads trusted proxies from {@code web.trusted-proxies} in the active configuration root.
     * @return the resolved configuration, never {@code null}
     */
    public static ProxyTrustConfig load() {
        return load(ConfigResources.activeRoot());
    }

    /**
     * Loads trusted proxies from an already parsed configuration root.
     * @param root the raw configuration root
     * @return the resolved configuration, never {@code null}
     */
    public static ProxyTrustConfig load(Map<String, Object> root) {
        if (root == null || root.isEmpty()) {
            return disabled();
        }
        Map<String, Object> resolved = PlaceholderResolver.resolveConfig(root);
        Object web = resolved.get("web");
        if (!(web instanceof Map<?, ?> webMap)) {
            return disabled();
        }
        Object value = webMap.get("trusted-proxies");
        if (value == null) {
            value = webMap.get("trustedProxies");
        }
        List<String> entries = new ArrayList<>();
        if (value instanceof List<?> list) {
            for (Object item : list) {
                if (item != null && !String.valueOf(item).trim().isEmpty()) {
                    entries.add(String.valueOf(item).trim());
                }
            }
        } else if (value != null) {
            entries.addAll(Arrays.asList(String.valueOf(value).trim().split(",")));
            entries.removeIf(entry -> entry.trim().isEmpty());
        }
        return from(entries);
    }

    /**
     * Creates a configuration from IP addresses or CIDR blocks.
     * @param entries the trusted proxy entries, may be {@code null}
     * @return the resolved configuration
     */
    public static ProxyTrustConfig from(String... entries) {
        return from(entries == null ? Collections.<String>emptyList() : Arrays.asList(entries));
    }

    /**
     * Creates a configuration from IP addresses or CIDR blocks.
     * @param entries the trusted proxy entries, may be {@code null}
     * @return the resolved configuration
     */
    public static ProxyTrustConfig from(Iterable<String> entries) {
        List<IpMatcher> matchers = new ArrayList<>();
        if (entries != null) {
            for (String entry : entries) {
                if (entry == null || entry.trim().isEmpty()) {
                    continue;
                }
                String text = entry.trim();
                if ("*".equals(text) || "0.0.0.0/0".equals(text) || "::/0".equals(text)) {
                    throw new IllegalArgumentException(
                            "Trusting all proxies is not allowed; configure explicit proxy addresses");
                }
                IpMatcher matcher = IpMatcher.parse(text);
                if (matcher == null) {
                    LOG.warn("Ignoring invalid trusted proxy entry: " + text);
                } else {
                    matchers.add(matcher);
                }
            }
        }
        return new ProxyTrustConfig(matchers);
    }

    /** @return whether any trusted proxy is configured */
    public boolean isEnabled() {
        return !trustedProxies.isEmpty();
    }

    /**
     * Returns whether the given socket peer is a configured trusted proxy.
     * @param address the peer IP address
     * @return {@code true} when trusted
     */
    public boolean isTrusted(String address) {
        byte[] ip = parseIp(address);
        if (ip == null) {
            return false;
        }
        for (IpMatcher matcher : trustedProxies) {
            if (matcher.matches(ip)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Resolves the real client IP from forwarded headers only when the immediate peer is trusted.
     * @param peerAddress the socket peer address
     * @param headerLookup callback returning a request header value
     * @return the resolved client IP, or the peer address when no trusted forward chain applies
     */
    public String resolveClientIp(String peerAddress, Function<String, String> headerLookup) {
        String peer = stripPort(peerAddress);
        if (peer == null || !isTrusted(peer)) {
            return peer;
        }
        String forwarded = headerLookup.apply(X_FORWARDED_FOR);
        if (forwarded != null && !forwarded.isEmpty()) {
            String[] chain = forwarded.split(",");
            // Walk right to left: every hop must be a trusted proxy until the client address.
            for (int i = chain.length - 1; i >= 0; i--) {
                String hop = chain[i].trim();
                if (hop.isEmpty() || "unknown".equalsIgnoreCase(hop)) {
                    continue;
                }
                byte[] ip = parseIp(hop);
                if (ip == null) {
                    return peer;
                }
                if (!matches(ip)) {
                    return formatIp(ip);
                }
            }
            return peer;
        }
        String realIp = headerLookup.apply(X_REAL_IP);
        byte[] ip = parseIp(realIp);
        return ip == null ? peer : formatIp(ip);
    }

    private boolean matches(byte[] ip) {
        for (IpMatcher matcher : trustedProxies) {
            if (matcher.matches(ip)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public String toString() {
        return "ProxyTrustConfig{trustedProxies=" + trustedProxies + "}";
    }

    private static String stripPort(String address) {
        if (address == null || address.isEmpty()) {
            return null;
        }
        String value = address.startsWith("/") ? address.substring(1) : address;
        if (value.startsWith("[") && value.contains("]")) {
            return value.substring(1, value.indexOf(']'));
        }
        int port = value.lastIndexOf(':');
        return port > 0 ? value.substring(0, port) : value;
    }

    private static byte[] parseIp(String address) {
        if (address == null) {
            return null;
        }
        String value = address.trim();
        if (value.startsWith("/")) {
            value = value.substring(1);
        }
        int zone = value.indexOf('%');
        if (zone >= 0) {
            value = value.substring(0, zone);
        }
        if (value.isEmpty()) {
            return null;
        }
        try {
            byte[] bytes = InetAddress.getByName(value).getAddress();
            if (bytes.length == 16 && isIpv4Mapped(bytes)) {
                return Arrays.copyOfRange(bytes, 12, 16);
            }
            return bytes;
        } catch (UnknownHostException e) {
            return null;
        }
    }

    private static boolean isIpv4Mapped(byte[] bytes) {
        for (int i = 0; i < 10; i++) {
            if (bytes[i] != 0) {
                return false;
            }
        }
        return bytes[10] == (byte) 0xFF && bytes[11] == (byte) 0xFF;
    }

    private static String formatIp(byte[] ip) {
        try {
            return InetAddress.getByAddress(ip).getHostAddress();
        } catch (UnknownHostException e) {
            return null;
        }
    }

    private record IpMatcher(byte[] address, int prefixLength) {

        private static IpMatcher parse(String text) {
            int slash = text.indexOf('/');
            String host = slash >= 0 ? text.substring(0, slash).trim() : text.trim();
            byte[] bytes = parseIp(host);
            if (bytes == null) {
                return null;
            }
            int bits = bytes.length * 8;
            int prefix;
            if (slash >= 0) {
                try {
                    prefix = Integer.parseInt(text.substring(slash + 1).trim());
                } catch (NumberFormatException e) {
                    return null;
                }
                if (prefix < 0 || prefix > bits) {
                    return null;
                }
            } else {
                prefix = bits;
            }
            return new IpMatcher(bytes, prefix);
        }

        private boolean matches(byte[] candidate) {
            if (candidate.length != address.length) {
                return false;
            }
            int fullBytes = prefixLength / 8;
            for (int i = 0; i < fullBytes; i++) {
                if (candidate[i] != address[i]) {
                    return false;
                }
            }
            int remaining = prefixLength % 8;
            if (remaining == 0) {
                return true;
            }
            int mask = 0xFF << (8 - remaining);
            return (candidate[fullBytes] & mask) == (address[fullBytes] & mask);
        }

        @Override
        public String toString() {
            return prefixLength == address.length * 8
                    ? formatIp(address) : formatIp(address) + "/" + prefixLength;
        }
    }
}
