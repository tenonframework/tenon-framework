package org.tenonframework.plugin.fixture;

/**
 * Host SPI implemented by test plugins to verify parent-first sharing of host API types.
 *
 * @author Tang
 */
public interface GreeterApi {

    /**
     * Produces a greeting.
     * @param name the visitor name
     * @return the greeting
     */
    String greet(String name);
}
