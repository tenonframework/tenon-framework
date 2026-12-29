package org.tenonframework.maven;

import org.apache.maven.artifact.Artifact;
import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugins.annotations.Component;
import org.apache.maven.plugins.annotations.LifecyclePhase;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;
import org.apache.maven.plugins.annotations.ResolutionScope;
import org.apache.maven.project.MavenProject;
import org.apache.maven.project.MavenProjectHelper;
import org.tenonframework.loader.TenonLauncher;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Repackages the project's thin jar into a Tenon executable layered archive.
 *
 * <p>The generated archive can be launched with {@code java -jar}. When layer generation is
 * enabled, Docker-ready layer directories and a Dockerfile are also written.</p>
 *
 * @author Tang
 */
@Mojo(name = "repackage", defaultPhase = LifecyclePhase.PACKAGE,
        requiresDependencyResolution = ResolutionScope.RUNTIME, threadSafe = true)
public class RepackageMojo extends AbstractMojo {

    /**
     * Creates the repackage goal.
     */
    public RepackageMojo() {
    }

    @Parameter(defaultValue = "${project}", readonly = true, required = true)
    private MavenProject project;

    @Component
    private MavenProjectHelper projectHelper;

    /** Explicit application entry class; auto-detected when omitted. */
    @Parameter(property = "tenon.mainClass")
    private String mainClass;

    /** Attach the executable jar under this classifier instead of replacing the primary artifact. */
    @Parameter(property = "tenon.classifier")
    private String classifier;

    /** Classifier for the attached original thin jar when the primary artifact is replaced. */
    @Parameter(property = "tenon.originalClassifier", defaultValue = "original")
    private String originalClassifier;

    /** Attach the original thin jar under {@link #originalClassifier} when the primary artifact is replaced. */
    @Parameter(property = "tenon.attachOriginal", defaultValue = "true")
    private boolean attachOriginal;

    /** Skip repackaging. */
    @Parameter(property = "tenon.skip", defaultValue = "false")
    private boolean skip;

    /** Generate Docker layer directories and a Dockerfile. */
    @Parameter(property = "tenon.generateLayers", defaultValue = "true")
    private boolean generateLayers;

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
            getLog().info("Tenon repackage skipped");
            return;
        }
        Artifact artifact = project.getArtifact();
        if (artifact.getFile() == null || !artifact.getFile().isFile()) {
            throw new MojoExecutionException("No primary jar found; bind repackage after maven-jar-plugin");
        }
        try {
            Path source = artifact.getFile().toPath();
            Path buildDir = Path.of(project.getBuild().getDirectory());
            String finalName = project.getBuild().getFinalName();
            if ((classifier == null || classifier.isBlank()) && TenonArchive.isExecutable(source)) {
                getLog().warn("Skipping repackage: " + source.getFileName()
                        + " is already a Tenon executable jar; run a clean build to repackage");
                attachOriginalArtifact(buildDir.resolve(finalName + ".jar.original"));
                if (generateLayers) {
                    generateLayers(source);
                }
                return;
            }
            List<Dependency> dependencies = resolveDependencies();
            String entryClass = TenonArchive.resolveMainClass(mainClass, source, dependencies);
            Path loader = resolveLoaderLocation();
            Path output = classifier == null || classifier.isBlank()
                    ? source
                    : buildDir.resolve(finalName + "-" + classifier + ".jar");
            Path temporary = buildDir.resolve(finalName + "-tenon-repackaged.jar");
            TenonArchive.repackage(source, temporary, loader, dependencies, entryClass);
            if (output.equals(source)) {
                Path backup = buildDir.resolve(finalName + ".jar.original");
                Files.move(source, backup, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                Files.move(temporary, output, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                artifact.setFile(output.toFile());
                attachOriginalArtifact(backup);
            } else {
                Files.move(temporary, output, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                projectHelper.attachArtifact(project, "jar", classifier, output.toFile());
            }
            getLog().info("Repackaged " + output.getFileName() + " (Start-Class: " + entryClass
                    + ", " + dependencies.size() + " nested dependencies)");
            if (generateLayers) {
                generateLayers(output);
            }
        } catch (IOException | RuntimeException e) {
            throw new MojoExecutionException("Failed to repackage Tenon application", e);
        }
    }

    private void attachOriginalArtifact(Path backup) throws IOException {
        if (!attachOriginal || originalClassifier == null || originalClassifier.isBlank()) {
            return;
        }
        if (!Files.isRegularFile(backup) || TenonArchive.isExecutable(backup)) {
            getLog().warn("Original thin jar is unavailable; cannot attach classifier "
                    + originalClassifier);
            return;
        }
        projectHelper.attachArtifact(project, "jar", originalClassifier, backup.toFile());
    }

    private void generateLayers(Path archive) throws IOException {
        List<String> layers = LayerLayout.generate(archive, layersDirectory.toPath(),
                baseImage, dockerfilePort);
        getLog().info("Generated Docker layers in " + layersDirectory + ": "
                + String.join(", ", layers));
    }

    private List<Dependency> resolveDependencies() {
        List<Dependency> result = new ArrayList<>();
        for (Artifact dependency : project.getArtifacts()) {
            if (dependency.getFile() == null || !dependency.getFile().isFile()) {
                continue;
            }
            if ("test".equals(dependency.getScope()) || "provided".equals(dependency.getScope())) {
                continue;
            }
            result.add(new Dependency(dependency.getGroupId(), dependency.getArtifactId(),
                    dependency.getVersion(), dependency.getFile().toPath()));
        }
        return result;
    }

    private Path resolveLoaderLocation() throws MojoExecutionException {
        if (project.getPluginArtifacts() != null) {
            for (Artifact dependency : project.getPluginArtifacts()) {
                if ("org.tenonframework".equals(dependency.getGroupId())
                        && "tenon-loader".equals(dependency.getArtifactId())
                        && dependency.getFile() != null) {
                    return dependency.getFile().toPath();
                }
            }
        }
        try {
            var location = TenonLauncher.class.getProtectionDomain().getCodeSource().getLocation();
            return Path.of(location.toURI());
        } catch (Exception e) {
            throw new MojoExecutionException("Cannot locate tenon-loader", e);
        }
    }
}
