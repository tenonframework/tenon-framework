package org.tenonframework.maven;

import org.apache.maven.artifact.Artifact;
import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugins.annotations.LifecyclePhase;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;
import org.apache.maven.project.MavenProject;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Extracts Docker layer directories and a Dockerfile from an existing Tenon executable archive.
 *
 * @author Tang
 */
@Mojo(name = "layers", defaultPhase = LifecyclePhase.PACKAGE, threadSafe = true)
public class LayersMojo extends AbstractMojo {

    /**
     * Creates the layers goal.
     */
    public LayersMojo() {
    }

    @Parameter(defaultValue = "${project}", readonly = true, required = true)
    private MavenProject project;

    /** Classifier of the executable archive; empty means the primary artifact. */
    @Parameter(property = "tenon.classifier")
    private String classifier;

    /** Skip layer generation. */
    @Parameter(property = "tenon.skip", defaultValue = "false")
    private boolean skip;

    /** Output directory for Docker layer directories and Dockerfile. */
    @Parameter(defaultValue = "${project.build.directory}/tenon-layers")
    private File layersDirectory;

    /** Base JRE image used in the generated Dockerfile. */
    @Parameter(property = "tenon.dockerfile.baseImage", defaultValue = "eclipse-temurin:25-jre")
    private String baseImage;

    /** Explicit HTTP port for the generated Dockerfile; auto-detected when {@code <= 0}. */
    @Parameter(property = "tenon.dockerfile.port", defaultValue = "0")
    private int dockerfilePort;

    @Override
    public void execute() throws MojoExecutionException {
        if (skip) {
            getLog().info("Tenon layers skipped");
            return;
        }
        Artifact artifact = project.getArtifact();
        Path archive;
        if (classifier == null || classifier.isBlank()) {
            if (artifact.getFile() != null && artifact.getFile().isFile()) {
                archive = artifact.getFile().toPath();
            } else {
                archive = Path.of(project.getBuild().getDirectory(),
                        project.getBuild().getFinalName() + ".jar");
            }
            if (!Files.isRegularFile(archive)) {
                throw new MojoExecutionException("No executable jar found: " + archive);
            }
        } else {
            archive = Path.of(project.getBuild().getDirectory(),
                    project.getBuild().getFinalName() + "-" + classifier + ".jar");
            if (!Files.isRegularFile(archive)) {
                throw new MojoExecutionException("Executable jar not found: " + archive);
            }
        }
        try {
            if (ExternalArchive.isExternal(archive)) {
                throw new MojoExecutionException("The layers goal only supports layered layout; "
                        + archive.getFileName() + " uses external layout");
            }
            List<String> layers = LayerLayout.generate(archive, layersDirectory.toPath(),
                    baseImage, dockerfilePort);
            getLog().info("Generated Docker layers in " + layersDirectory + ": "
                    + String.join(", ", layers));
        } catch (IOException | RuntimeException e) {
            throw new MojoExecutionException("Failed to generate Docker layers", e);
        }
    }
}
