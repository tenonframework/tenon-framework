package org.tenonframework.core.config;

import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.core.tool.PlaceholderResolver;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Resolves and merges the YAML configuration sources of a Tenon application.
 *
 * <p>By default {@code config.yml} is read from the classpath. An external file can be chosen
 * with {@code -Dconfig.path=/path/to/config.yml}, {@code --config.path=/path/to/config.yml}, the
 * {@code CONFIG_PATH} environment variable or the {@code classpath:} prefix. In every case the
 * effective {@code app.env} (from the base file or an external override) selects a companion
 * profile file named {@code config-<env>.yml} next to the base file:</p>
 * <pre>
 * config.yml + config-dev.yml            (app.env = dev, classpath)
 * /opt/app/config.yml + /opt/app/config-prod.yml   (-Dconfig.path=/opt/app/config.yml, app.env = prod)
 * </pre>
 *
 * <p>The profile map is deep-merged over the base map: nested maps are merged recursively,
 * while scalars and lists from the profile replace the base values. A declared profile file
 * that cannot be found fails startup with an {@link IllegalStateException}. A missing base
 * {@code config.yml} on the classpath keeps the historical behavior of using defaults; an
 * explicitly specified external {@code config.path} that is missing always fails.</p>
 *
 * <p>The returned map is the raw merged source; callers such as
 * {@link org.tenonframework.core.tool.PlaceholderResolver#resolveConfig(Map)} apply placeholders
 * and implicit external overrides afterwards.</p>
 *
 * @author Tang
 */
public final class ConfigResources {

    /** External configuration file key accepted from CLI, JVM properties and the environment. */
    public static final String CONFIG_PATH_KEY = "config.path";

    /** Default classpath resource name. */
    public static final String DEFAULT_RESOURCE = "config.yml";

    private static final String CLASSPATH_PREFIX = "classpath:";
    private static final String KEY_APP = "app";
    private static final String KEY_ENV = "env";
    private static final String KEY_APP_ENV = "app.env";

    private static final Log LOG = LogFactory.getLog(ConfigResources.class);

    /**
     * The configuration root resolved once by the running application. Unlike a cache, this is an
     * explicit application-scoped installation: {@link #load()} always re-reads the sources, so
     * external overrides and tests that change {@code config.path} remain effective.
     */
    private static volatile Map<String, Object> activeRoot;

    /**
     * Prevents instantiation of this utility class.
     */
    private ConfigResources() {
    }

    /**
     * Loads and merges the active configuration sources.
     * @return the raw merged root map, never {@code null}
     * @throws IllegalStateException when an external config file or a declared profile file is
     *                               missing, or when a source cannot be parsed
     */
    public static Map<String, Object> load() {
        String external = externalConfigFile();
        Source base = external == null
                ? classpathSource(DEFAULT_RESOURCE, false)
                : resolveExternal(external);
        if (base == null) {
            LOG.warn("config.yml not found on classpath; using defaults");
            return Collections.emptyMap();
        }
        Map<?, ?> baseMap = parse(base);
        Map<String, Object> merged = copyMap(baseMap);
        String env = resolveEnv(baseMap);
        if (env == null || env.isEmpty()) {
            LOG.debug("Loaded configuration source: " + base.description);
            return merged;
        }
        String profileName = profileResourceName(base.name, env);
        if (profileName == null) {
            LOG.debug("Base configuration '" + base.description
                    + "' already matches app.env='" + env + "'");
            return merged;
        }
        Source profile = base.file != null
                ? fileSource(base.file.resolveSibling(profileName), env, base.description)
                : classpathSource(profileName, true, env, base.description);
        Map<?, ?> profileMap = parse(profile);
        merged = merge(merged, profileMap);
        LOG.info("Loaded configuration sources: " + base.description + ", " + profile.description);
        return merged;
    }

    /**
     * Returns the application's shared configuration root, loading from the active sources only
     * when no root has been installed by {@link #install(Map)}. This lets optional modules and
     * lazily created components reuse the single root parsed at startup instead of re-reading and
     * re-parsing the YAML files on every lookup.
     * @return the shared root map, never {@code null}
     */
    public static Map<String, Object> activeRoot() {
        Map<String, Object> root = activeRoot;
        return root != null ? root : load();
    }

    /**
     * Installs an immutable snapshot of the resolved root as the application's shared
     * configuration root and returns the previous value for later {@link #restore(Map)}.
     * @param root the resolved root map, may be {@code null} to install an empty map
     * @return the previously installed root, or {@code null} when none was installed
     */
    public static Map<String, Object> install(Map<String, Object> root) {
        Map<String, Object> previous = activeRoot;
        activeRoot = root == null ? Collections.emptyMap()
                : Collections.unmodifiableMap(new LinkedHashMap<>(root));
        return previous;
    }

    /**
     * Restores a previously installed root returned by {@link #install(Map)}. Passing
     * {@code null} clears the shared root.
     * @param previous the root to restore
     */
    public static void restore(Map<String, Object> previous) {
        activeRoot = previous;
    }

    /**
     * Clears the application's shared configuration root.
     */
    public static void clear() {
        activeRoot = null;
    }

    /**
     * Runs an action with a temporary shared configuration root, restoring the previous root
     * afterwards. Useful for tests and isolated configuration contexts.
     * @param root the root map to use within the action
     * @param action the action to run
     * @param <T> the result type
     * @return the action result
     */
    public static <T> T withRoot(Map<String, Object> root, Supplier<T> action) {
        Map<String, Object> previous = install(root);
        try {
            return action.get();
        } finally {
            restore(previous);
        }
    }

    /**
     * Returns the externally specified configuration file path, or {@code null} when absent.
     * The value is looked up using the standard override precedence: explicit test/CLI
     * properties, JVM system properties and then the {@code CONFIG_PATH} environment variable.
     * @return the configured path, or {@code null}
     */
    public static String externalConfigFile() {
        String value = PlaceholderResolver.externalValue(CONFIG_PATH_KEY);
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    /**
     * Resolves the effective {@code app.env} from external overrides and the base config map.
     * External overrides take precedence over the file value; the flat form ({@code env: dev}
     * at the root) is accepted as well as the nested {@code app.env} form.
     * @param base the parsed base configuration map
     * @return the trimmed environment name, or {@code null} when not declared
     */
    public static String resolveEnv(Map<?, ?> base) {
        String external = PlaceholderResolver.externalValue(KEY_APP_ENV);
        if (external != null && !external.trim().isEmpty()) {
            return external.trim();
        }
        if (base == null) {
            return null;
        }
        Map<?, ?> app = sectionOf(base, KEY_APP);
        if (app.isEmpty()) {
            app = base;
        }
        Object env = app.get(KEY_ENV);
        if (env == null) {
            return null;
        }
        String text = String.valueOf(env).trim();
        return text.isEmpty() ? null : text;
    }

    /**
     * Deep-merges the override map onto the base map without mutating either input.
     * Nested maps are merged recursively; all other values (including lists) are replaced.
     * @param base the base map
     * @param override the override map
     * @return a new merged map
     */
    public static Map<String, Object> merge(Map<?, ?> base, Map<?, ?> override) {
        Map<String, Object> result = copyMap(base);
        if (override == null) {
            return result;
        }
        for (Map.Entry<?, ?> entry : override.entrySet()) {
            if (entry.getKey() == null) {
                continue;
            }
            String key = String.valueOf(entry.getKey());
            Object value = entry.getValue();
            Object existing = result.get(key);
            if (existing instanceof Map && value instanceof Map) {
                result.put(key, merge((Map<?, ?>) existing, (Map<?, ?>) value));
            } else {
                result.put(key, value);
            }
        }
        return result;
    }

    /**
     * Derives the profile file name from a base file name and an environment name.
     * Returns {@code null} when the base name already refers to that profile, to avoid loading
     * {@code config-dev-dev.yml} when {@code -Dconfig.path=config-dev.yml} is used directly.
     * @param baseName the base file name
     * @param env the environment name
     * @return the profile file name, or {@code null} when already profile-specific
     */
    public static String profileResourceName(String baseName, String env) {
        if (baseName == null || env == null || env.trim().isEmpty()) {
            return null;
        }
        int dot = baseName.lastIndexOf('.');
        String stem = dot < 0 ? baseName : baseName.substring(0, dot);
        String extension = dot < 0 ? "" : baseName.substring(dot);
        String suffix = "-" + env.trim();
        if (stem.endsWith(suffix)) {
            return null;
        }
        return stem + suffix + extension;
    }

    private static Source resolveExternal(String path) {
        if (path.startsWith(CLASSPATH_PREFIX)) {
            String resource = path.substring(CLASSPATH_PREFIX.length());
            while (resource.startsWith("/")) {
                resource = resource.substring(1);
            }
            return classpathSource(resource, true, null, null);
        }
        Path file = Paths.get(path);
        if (Files.isRegularFile(file)) {
            return new Source(file.getFileName().toString(), file);
        }
        // A relative name without a directory can also refer to a classpath resource.
        if (!file.isAbsolute() && path.indexOf('/') < 0 && path.indexOf('\\') < 0) {
            Source classpath = classpathSource(path, false);
            if (classpath != null) {
                return classpath;
            }
        }
        return fileSource(file, null, null);
    }

    private static Source fileSource(Path file, String env, String baseDescription) {
        if (!Files.isRegularFile(file)) {
            String message = env == null
                    ? "Configuration file specified by " + CONFIG_PATH_KEY + " not found: " + file
                    : "Configuration profile file '" + file.getFileName()
                    + "' for app.env='" + env + "' not found: " + file
                    + (baseDescription == null ? "" : " (referenced by " + baseDescription + ")");
            throw new IllegalStateException(message);
        }
        return new Source(file.getFileName().toString(), file);
    }

    private static Source classpathSource(String name, boolean required) {
        return classpathSource(name, required, null, null);
    }

    private static Source classpathSource(String name, boolean required,
                                          String env, String baseDescription) {
        ClassLoader context = Thread.currentThread().getContextClassLoader();
        if (context != null && context.getResource(name) != null) {
            return new Source(name, null, context);
        }
        ClassLoader own = ConfigResources.class.getClassLoader();
        if (own != null && own.getResource(name) != null) {
            return new Source(name, null, own);
        }
        if (required) {
            String message = env == null
                    ? "Configuration classpath resource not found: " + name
                    : "Configuration profile resource '" + name + "' for app.env='" + env
                    + "' not found on classpath"
                    + (baseDescription == null ? "" : " (referenced by " + baseDescription + ")");
            throw new IllegalStateException(message);
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private static Map<?, ?> parse(Source source) {
        try (InputStream in = open(source)) {
            Object loaded = new Yaml(new SafeConstructor(new LoaderOptions())).load(in);
            if (loaded == null) {
                return Collections.emptyMap();
            }
            if (!(loaded instanceof Map)) {
                throw new IllegalStateException(
                        "Configuration root must be a YAML map in " + source.description);
            }
            return (Map<?, ?>) loaded;
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read configuration " + source.description, e);
        } catch (RuntimeException e) {
            if (e instanceof IllegalStateException) {
                throw e;
            }
            throw new IllegalStateException("Failed to parse configuration " + source.description, e);
        }
    }

    private static InputStream open(Source source) throws IOException {
        if (source.file != null) {
            return Files.newInputStream(source.file);
        }
        InputStream in = source.loader.getResourceAsStream(source.name);
        if (in == null) {
            throw new IOException("Resource disappeared: " + source.name);
        }
        return in;
    }

    private static Map<String, Object> copyMap(Map<?, ?> source) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (source != null) {
            for (Map.Entry<?, ?> entry : source.entrySet()) {
                if (entry.getKey() != null) {
                    result.put(String.valueOf(entry.getKey()), entry.getValue());
                }
            }
        }
        return result;
    }

    private static Map<?, ?> sectionOf(Map<?, ?> parent, String key) {
        Object value = parent.get(key);
        return value instanceof Map ? (Map<?, ?>) value : Collections.emptyMap();
    }

    private static final class Source {
        private final String name;
        private final Path file;
        private final ClassLoader loader;
        private final String description;

        private Source(String name, Path file) {
            this(name, file, null);
        }

        private Source(String name, Path file, ClassLoader loader) {
            this.name = name;
            this.file = file;
            this.loader = loader;
            this.description = file != null ? file.toString() : "classpath:" + name;
        }
    }
}
