package org.tenonframework.maven;

import java.nio.file.Path;

/**
 * Resolved runtime dependency to be embedded in a Tenon executable archive.
 *
 * @param groupId group identifier
 * @param artifactId artifact identifier
 * @param version artifact version
 * @param file resolved jar file
 * @author Tang
 */
public record Dependency(String groupId, String artifactId, String version, Path file) {

    /**
     * Returns whether the artifact version is a SNAPSHOT.
     * @return {@code true} for snapshot versions
     */
    public boolean isSnapshot() {
        return version != null && version.endsWith("SNAPSHOT");
    }

    /**
     * Returns whether the artifact belongs to the Tenon framework itself.
     * @return {@code true} for {@code org.tenonframework} artifacts
     */
    public boolean isTenonFramework() {
        return "org.tenonframework".equals(groupId);
    }
}
