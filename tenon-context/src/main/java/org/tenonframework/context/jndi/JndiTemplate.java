package org.tenonframework.context.jndi;

import org.tenonframework.core.tool.Assert;

import javax.naming.InitialContext;
import javax.naming.NamingException;

/**
 * Thin wrapper around JNDI lookups with an optional name prefix.
 *
 * @author Tang
 */
public class JndiTemplate {

    private static final String DEFAULT_PREFIX = "java:comp/env/";

    private final String prefix;

    /**
     * Creates a new JndiTemplate.
     */
    public JndiTemplate() {
        this(DEFAULT_PREFIX);
    }

    /**
     * Creates a new JndiTemplate.
     * @param prefix the prefix
     */
    public JndiTemplate(String prefix) {
        this.prefix = prefix == null ? "" : prefix;
    }

    /**
     * Looks up a named object in JNDI and casts it to the required type.
     * @param name the name
     * @param requiredType the requiredType
     * @return the result
     * @throws NamingException if the operation fails
     */
    @SuppressWarnings("unchecked")
    public <T> T lookup(String name, Class<T> requiredType) throws NamingException {
        Assert.hasText(name, "name must not be empty");
        String fullName = name.startsWith("java:") ? name : prefix + name;
        Object obj = new InitialContext().lookup(fullName);
        return requiredType.cast(obj);
    }
}
