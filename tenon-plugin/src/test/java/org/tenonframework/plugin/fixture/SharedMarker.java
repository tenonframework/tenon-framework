package org.tenonframework.plugin.fixture;

/**
 * Host class also bundled by a test plugin to verify child-first loading.
 *
 * @author Tang
 */
public final class SharedMarker {

    private SharedMarker() {
    }

    /**
     * Returns the host marker value.
     * @return the host value
     */
    public static String value() {
        return "host";
    }
}
