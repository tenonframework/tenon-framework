package org.tenonframework.maven;

import java.util.List;

/**
 * Determines the Docker layer of each archive entry. Layers are ordered from least likely to
 * change to most likely so that Docker reuses unchanged layers on rebuild.
 *
 * @author Tang
 */
public final class LayerRules {

    /** Loader and manifest layer. */
    public static final String LOADER = "loader";

    /** Third-party release dependency layer. */
    public static final String DEPENDENCIES = "dependencies";

    /** Tenon framework release dependency layer. */
    public static final String TENON_FRAMEWORK = "tenon-framework";

    /** SNAPSHOT dependency layer. */
    public static final String SNAPSHOT_DEPENDENCIES = "snapshot-dependencies";

    /** Application classes, resources and metadata layer. */
    public static final String APPLICATION = "application";

    /** Default layer copy order. */
    public static final List<String> DEFAULT_ORDER = List.of(
            LOADER, DEPENDENCIES, TENON_FRAMEWORK, SNAPSHOT_DEPENDENCIES, APPLICATION);

    private LayerRules() {
    }

    /**
     * Returns the layer for the given dependency.
     * @param dependency the resolved dependency
     * @return the layer name
     */
    public static String layerOf(Dependency dependency) {
        if (dependency.isSnapshot()) {
            return SNAPSHOT_DEPENDENCIES;
        }
        if (dependency.isTenonFramework()) {
            return TENON_FRAMEWORK;
        }
        return DEPENDENCIES;
    }
}
