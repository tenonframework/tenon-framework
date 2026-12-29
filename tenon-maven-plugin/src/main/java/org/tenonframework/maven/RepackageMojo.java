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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Repackages the project's thin jar into a Tenon executable archive.
 *
 * <p>Two layouts are supported: {@code layered} (default) embeds dependencies under
 * {@code BOOT-INF/lib} and generates Docker layer directories; {@code external} writes an
 * executable jar with all dependencies in a sibling {@code lib} directory so they can be
 * replaced without rebuilding the jar.</p>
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

    /** Packaging layout: {@code layered} (default) or {@code external}. */
    @Parameter(property = "tenon.layout", defaultValue = "layered")
    private String layout;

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

    /** Generate Docker layer directories and a Dockerfile for the layered layout. */
    @Parameter(property = "tenon.generateLayers", defaultValue = "true")
    private boolean generateLayers;

    /** Output directory for Docker layer directories and Dockerfile. */
    @Parameter(defaultValue = "${project.build.directory}/tenon-layers")
    private File layersDirectory;

    /** Output directory for the external layout executable jar and library directory. */
    @Parameter(property = "tenon.outputDirectory",
            defaultValue = "${project.build.directory}/tenon-external")
    private File outputDirectory;

    /** External library directory name relative to the executable jar in the external layout. */
    @Parameter(property = "tenon.libDirectory", defaultValue = "lib")
    private String libDirectory;

    /** Generate a Dockerfile in the external output directory. */
    @Parameter(property = "tenon.generateDockerfile", defaultValue = "false")
    private boolean generateDockerfile;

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
        String normalizedLayout = layout == null || layout.isBlank()
                ? "layered"
                : layout.trim().toLowerCase(Locale.ROOT);
        boolean external;
        if ("layered".equals(normalizedLayout)) {
            external = false;
        } else if ("external".equals(normalizedLayout)) {
            external = true;
        } else {
            throw new MojoExecutionException("Unsupported Tenon layout '" + layout
                    + "'; expected layered or external");
        }
        Artifact artifact = project.getArtifact();
        if (artifact.getFile() == null || !artifact.getFile().isFile()) {
            throw new MojoExecutionException("No primary jar found; bind repackage after maven-jar-plugin");
        }
        try {
            Path source = artifact.getFile().toPath();
            Path buildDir = Path.of(project.getBuild().getDirectory());
            String finalName = project.getBuild().getFinalName();
            boolean replacePrimary = classifier == null || classifier.isBlank();
            if (replacePrimary && TenonArchive.isExecutable(source)) {
                boolean sourceExternal = ExternalArchive.isExternal(source);
                if (sourceExternal != external) {
                    throw new MojoExecutionException("Existing " + source.getFileName()
                            + " uses " + (sourceExternal ? "external" : "layered")
                            + " layout but the requested layout is " + normalizedLayout
                            + "; run a clean build to switch layouts");
                }
                getLog().warn("Skipping repackage: " + source.getFileName()
                        + " is already a Tenon executable jar; run a clean build to repackage");
                attachOriginalArtifact(buildDir.resolve(finalName + ".jar.original"));
                if (external) {
                    if (generateDockerfile) {
                        generateExternalDockerfile(source, ExternalArchive.normalizeLibDirectory(libDirectory));
                    }
                } else if (generateLayers) {
                    generateLayers(source);
                }
                return;
            }
            List<Dependency> dependencies = resolveDependencies();
            String entryClass = TenonArchive.resolveMainClass(mainClass, source, dependencies);
            Path loader = resolveLoaderLocation();
            if (external) {
                repackageExternal(source, artifact, buildDir, finalName, loader, dependencies,
                        entryClass, replacePrimary);
            } else {
                repackageLayered(source, artifact, buildDir, finalName, loader, dependencies,
                        entryClass, replacePrimary);
            }
        } catch (IOException | RuntimeException e) {
            throw new MojoExecutionException("Failed to repackage Tenon application", e);
        }
    }

    private void repackageLayered(Path source, Artifact artifact, Path buildDir, String finalName,
                                  Path loader, List<Dependency> dependencies, String entryClass,
                                  boolean replacePrimary) throws IOException {
        Path output = replacePrimary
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
    }

    private void repackageExternal(Path source, Artifact artifact, Path buildDir, String finalName,
                                   Path loader, List<Dependency> dependencies, String entryClass,
                                   boolean replacePrimary) throws IOException {
        String libName = ExternalArchive.normalizeLibDirectory(libDirectory);
        Path outputRoot = outputDirectory.toPath().toAbsolutePath().normalize();
        Path backup = buildDir.resolve(finalName + ".jar.original");
        Path sourceForJar = source;
        String baseName = replacePrimary ? finalName : finalName + "-" + classifier;
        if (replacePrimary) {
            Files.move(source, backup, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            sourceForJar = backup;
        }
        List<String> libraries = ExternalArchive.repackage(sourceForJar, outputRoot, baseName,
                loader, dependencies, entryClass, libName);
        Path output = outputRoot.resolve(baseName + ".jar");
        if (replacePrimary) {
            artifact.setFile(output.toFile());
            attachOriginalArtifact(backup);
        } else {
            projectHelper.attachArtifact(project, "jar", classifier, output.toFile());
        }
        getLog().info("Repackaged external " + output.getFileName() + " (Start-Class: " + entryClass
                + ", " + libraries.size() + " libraries in " + libName + "/)");
        if (generateLayers) {
            getLog().info("generateLayers is ignored for external layout; use generateDockerfile");
        }
        if (generateDockerfile) {
            generateExternalDockerfile(output, libName);
        }
    }

    private void generateExternalDockerfile(Path jar, String libName) throws IOException {
        int port = dockerfilePort > 0 ? dockerfilePort : LayerLayout.detectPort(jar);
        String content = ExternalArchive.renderDockerfile(baseImage,
                jar.getFileName().toString(), libName, port);
        Path file = jar.toAbsolutePath().getParent().resolve(ExternalArchive.DOCKERFILE);
        Files.writeString(file, content, StandardCharsets.UTF_8);
        getLog().info("Generated " + file);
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
