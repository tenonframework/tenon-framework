package org.tenonframework.web.shiro;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * A single rule inside a Shiro filter chain definition.
 *
 * <p>Rule names follow Shiro's INI convention: {@code anon}, {@code authc}, {@code user},
 * {@code guest}, {@code logout}, {@code roles[a,b]} and {@code perms[a,b]}. Bracketed
 * arguments are split on commas so a definition such as
 * {@code authc, roles[admin,ops], perms[user:read]} becomes three rules.</p>
 *
 * @author Tang
 */
public final class ShiroChainRule {

    /** Anonymous access, always allowed. */
    public static final String ANON = "anon";
    /** Requires an authenticated subject. */
    public static final String AUTHC = "authc";
    /** Requires a known principal (authenticated or remembered). */
    public static final String USER = "user";
    /** Requires the subject to be a guest. */
    public static final String GUEST = "guest";
    /** Logs the subject out and clears its session. */
    public static final String LOGOUT = "logout";
    /** Requires all listed roles. */
    public static final String ROLES = "roles";
    /** Requires all listed permissions. */
    public static final String PERMS = "perms";

    private final String name;
    private final List<String> values;

    /**
     * Creates a rule.
     * @param name the lowercase rule name
     * @param values the bracketed arguments, never {@code null}
     */
    public ShiroChainRule(String name, List<String> values) {
        this.name = name;
        this.values = values == null ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(values));
    }

    /**
     * Returns the lowercase rule name.
     * @return the name
     */
    public String getName() {
        return name;
    }

    /**
     * Returns an unmodifiable view of the bracketed arguments.
     * @return the arguments
     */
    public List<String> getValues() {
        return values;
    }

    /**
     * Parses a comma-separated chain definition into ordered rules.
     * @param definition the definition text
     * @return the parsed rules, never {@code null}
     */
    public static List<ShiroChainRule> parse(String definition) {
        List<ShiroChainRule> rules = new ArrayList<>();
        if (definition == null || definition.trim().isEmpty()) {
            return rules;
        }
        for (String token : splitTopLevel(definition)) {
            String text = token.trim();
            if (text.isEmpty()) {
                continue;
            }
            int bracket = text.indexOf('[');
            if (bracket >= 0 && text.endsWith("]")) {
                String name = text.substring(0, bracket).trim().toLowerCase(Locale.ROOT);
                String arguments = text.substring(bracket + 1, text.length() - 1);
                rules.add(new ShiroChainRule(name, splitValues(arguments)));
            } else if (!text.isEmpty()) {
                rules.add(new ShiroChainRule(text.toLowerCase(Locale.ROOT), Collections.emptyList()));
            }
        }
        return rules;
    }

    /**
     * Splits a definition on commas that are not inside {@code [...]} brackets.
     * @param text the text
     * @return the tokens
     */
    private static List<String> splitTopLevel(String text) {
        List<String> parts = new ArrayList<>();
        int depth = 0;
        int start = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '[') {
                depth++;
            } else if (c == ']' && depth > 0) {
                depth--;
            } else if (c == ',' && depth == 0) {
                parts.add(text.substring(start, i));
                start = i + 1;
            }
        }
        parts.add(text.substring(start));
        return parts;
    }

    /**
     * Splits bracketed arguments on commas and trims them.
     * @param text the argument text
     * @return the values
     */
    private static List<String> splitValues(String text) {
        List<String> values = new ArrayList<>();
        for (String value : text.split(",")) {
            String trimmed = value.trim();
            if (!trimmed.isEmpty()) {
                values.add(trimmed);
            }
        }
        return values;
    }

    /**
     * Returns a readable representation of this rule.
     * @return the result
     */
    @Override
    public String toString() {
        return values.isEmpty() ? name : name + values;
    }
}
