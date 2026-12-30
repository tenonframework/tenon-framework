package org.tenonframework.doc.swagger.ui;

/**
 * Configuration for the embedded Swagger UI, loaded from {@code doc.swagger-ui.*} in
 * {@code config.yml}. An instance can also be declared as a {@code @Bean} to override
 * configuration file settings.
 *
 * <p>The UI is disabled by default; applications must opt in with
 * {@code doc.swagger-ui.enabled: true}. When enabled it is served at {@code /swagger-ui}
 * and points at {@code doc.swagger.path} (falling back to {@code /v3/api-docs}).</p>
 *
 * @author Tang
 */
public final class SwaggerUiConfiguration {

    /** Default UI path prefix. */
    public static final String DEFAULT_PATH = "/swagger-ui";
    /** Fallback OpenAPI document path when {@code doc.swagger.path} is not set. */
    public static final String DEFAULT_DOC_PATH = "/v3/api-docs";
    /** Default browser cache duration for bundled static assets, in seconds. */
    public static final long DEFAULT_CACHE_SECONDS = 3600L;

    private boolean enabled = false;
    private String path = DEFAULT_PATH;
    private String docPath;
    private String defaultDocPath;
    private String title = "Swagger UI";
    private long cacheSeconds = DEFAULT_CACHE_SECONDS;
    private boolean deepLinking = true;
    private boolean tryItOutEnabled = true;
    private boolean persistAuthorization = false;
    private String docExpansion = "list";

    /**
     * Returns whether the embedded UI is enabled.
     * @return the enabled flag
     */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * Sets whether the embedded UI is enabled.
     * @param enabled the enabled flag
     * @return this configuration
     */
    public SwaggerUiConfiguration setEnabled(boolean enabled) {
        this.enabled = enabled;
        return this;
    }

    /**
     * Returns the path prefix under which Swagger UI is served.
     * @return the path prefix
     */
    public String getPath() {
        return path;
    }

    /**
     * Sets the path prefix under which Swagger UI is served.
     * @param path the path prefix, for example {@code /swagger-ui}
     * @return this configuration
     */
    public SwaggerUiConfiguration setPath(String path) {
        if (path != null && !path.trim().isEmpty()) {
            String normalized = path.trim();
            if (!normalized.startsWith("/")) {
                normalized = "/" + normalized;
            }
            while (normalized.length() > 1 && normalized.endsWith("/")) {
                normalized = normalized.substring(0, normalized.length() - 1);
            }
            this.path = normalized;
        }
        return this;
    }

    /**
     * Returns whether {@code doc-path} was explicitly configured.
     * @return {@code true} when explicitly configured
     */
    public boolean isDocPathConfigured() {
        return docPath != null && !docPath.isEmpty();
    }

    /**
     * Returns the OpenAPI document URL to load in the UI. An explicit {@code doc-path} takes
     * precedence over the inherited {@code doc.swagger.path}, which in turn falls back to
     * {@link #DEFAULT_DOC_PATH}.
     * @return the document path
     */
    public String getDocPath() {
        if (isDocPathConfigured()) {
            return docPath;
        }
        return defaultDocPath != null && !defaultDocPath.isEmpty() ? defaultDocPath : DEFAULT_DOC_PATH;
    }

    /**
     * Sets the fallback document path inherited from {@code doc.swagger.path}.
     * @param defaultDocPath the inherited document path
     * @return this configuration
     */
    public SwaggerUiConfiguration setDefaultDocPath(String defaultDocPath) {
        this.defaultDocPath = defaultDocPath == null || defaultDocPath.trim().isEmpty()
                ? null : defaultDocPath.trim();
        return this;
    }

    /**
     * Sets the OpenAPI document URL to load in the UI.
     * @param docPath the document path
     * @return this configuration
     */
    public SwaggerUiConfiguration setDocPath(String docPath) {
        this.docPath = docPath == null || docPath.trim().isEmpty() ? null : docPath.trim();
        return this;
    }

    /**
     * Returns the browser page title.
     * @return the title
     */
    public String getTitle() {
        return title;
    }

    /**
     * Sets the browser page title.
     * @param title the title
     * @return this configuration
     */
    public SwaggerUiConfiguration setTitle(String title) {
        if (title != null && !title.trim().isEmpty()) {
            this.title = title.trim();
        }
        return this;
    }

    /**
     * Returns the cache duration for bundled static assets in seconds.
     * @return the cache duration
     */
    public long getCacheSeconds() {
        return cacheSeconds;
    }

    /**
     * Sets the cache duration for bundled static assets in seconds; zero disables caching.
     * @param cacheSeconds the cache duration
     * @return this configuration
     */
    public SwaggerUiConfiguration setCacheSeconds(long cacheSeconds) {
        this.cacheSeconds = Math.max(0L, cacheSeconds);
        return this;
    }

    /**
     * Returns whether deep linking is enabled.
     * @return the deep linking flag
     */
    public boolean isDeepLinking() {
        return deepLinking;
    }

    /**
     * Enables or disables deep linking.
     * @param deepLinking the deep linking flag
     * @return this configuration
     */
    public SwaggerUiConfiguration setDeepLinking(boolean deepLinking) {
        this.deepLinking = deepLinking;
        return this;
    }

    /**
     * Returns whether "Try it out" is enabled by default.
     * @return the try-it-out flag
     */
    public boolean isTryItOutEnabled() {
        return tryItOutEnabled;
    }

    /**
     * Enables or disables "Try it out" by default.
     * @param tryItOutEnabled the try-it-out flag
     * @return this configuration
     */
    public SwaggerUiConfiguration setTryItOutEnabled(boolean tryItOutEnabled) {
        this.tryItOutEnabled = tryItOutEnabled;
        return this;
    }

    /**
     * Returns whether authorization data is persisted in browser storage.
     * @return the persist-authorization flag
     */
    public boolean isPersistAuthorization() {
        return persistAuthorization;
    }

    /**
     * Enables or disables persisting authorization data in browser storage.
     * @param persistAuthorization the persist-authorization flag
     * @return this configuration
     */
    public SwaggerUiConfiguration setPersistAuthorization(boolean persistAuthorization) {
        this.persistAuthorization = persistAuthorization;
        return this;
    }

    /**
     * Returns the initial tag/operation expansion mode ({@code none}, {@code list} or {@code full}).
     * @return the expansion mode
     */
    public String getDocExpansion() {
        return docExpansion;
    }

    /**
     * Sets the initial tag/operation expansion mode.
     * @param docExpansion the expansion mode
     * @return this configuration
     */
    public SwaggerUiConfiguration setDocExpansion(String docExpansion) {
        if (docExpansion != null && !docExpansion.trim().isEmpty()) {
            this.docExpansion = docExpansion.trim();
        }
        return this;
    }

    /**
     * Returns a readable representation of this configuration.
     * @return the string representation
     */
    @Override
    public String toString() {
        return "SwaggerUiConfiguration{enabled=" + enabled + ", path=" + path
                + ", docPath=" + getDocPath() + ", cacheSeconds=" + cacheSeconds + "}";
    }
}
