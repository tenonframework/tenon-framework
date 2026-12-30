package org.tenonframework.doc.swagger;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Configuration for OpenAPI 3.1 document generation, loaded from the {@code doc.swagger}
 * section of {@code config.yml}. The document endpoint is disabled by default; applications
 * must opt in with {@code doc.swagger.enabled: true}.
 *
 * @author Tang
 */
public final class SwaggerConfiguration {

    /** OpenAPI specification version produced by this module. */
    public static final String OPENAPI_VERSION = "3.1.0";

    /** Default JSON Schema dialect of OpenAPI 3.1 (includes the JSON Schema 2020-12 vocabulary). */
    public static final String JSON_SCHEMA_DIALECT = "https://spec.openapis.org/oas/3.1/dialect/base";

    /** Default endpoint path serving the generated document. */
    public static final String DEFAULT_PATH = "/v3/api-docs";

    private boolean enabled = false;
    private String path = DEFAULT_PATH;
    private String format = "json";
    private boolean pretty = true;
    private String title;
    private String defaultTitle;
    private String summary;
    private String version;
    private String description;
    private String termsOfService;
    private String contactName;
    private String contactUrl;
    private String contactEmail;
    private String licenseName;
    private String licenseUrl;
    private String licenseIdentifier;
    private final List<String> servers = new ArrayList<>();
    private final List<String> includePaths = new ArrayList<>();
    private final List<String> excludePaths = new ArrayList<>();
    private final Map<String, String> tags = new LinkedHashMap<>();
    private final Map<String, SecuritySchemeConfig> securitySchemes = new LinkedHashMap<>();
    private final List<String> security = new ArrayList<>();

    /**
     * Returns whether OpenAPI generation is enabled.
     * @return {@code true} when enabled
     */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * Sets whether OpenAPI generation is enabled.
     * @param enabled the enabled flag
     */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    /**
     * Returns the document endpoint path.
     * @return the path
     */
    public String getPath() {
        return path;
    }

    /**
     * Sets the document endpoint path.
     * @param path the path
     */
    public void setPath(String path) {
        this.path = path;
    }

    /**
     * Returns the output format ({@code json} or {@code yaml}).
     * @return the format
     */
    public String getFormat() {
        return format;
    }

    /**
     * Sets the output format ({@code json} or {@code yaml}).
     * @param format the format
     */
    public void setFormat(String format) {
        this.format = format;
    }

    /**
     * Returns whether the document is pretty-printed.
     * @return {@code true} for pretty printing
     */
    public boolean isPretty() {
        return pretty;
    }

    /**
     * Sets whether the document is pretty-printed.
     * @param pretty the pretty flag
     */
    public void setPretty(boolean pretty) {
        this.pretty = pretty;
    }

    /**
     * Returns the API title.
     * @return the title
     */
    public String getTitle() {
        if (title != null && !title.isEmpty()) {
            return title;
        }
        return defaultTitle == null || defaultTitle.isEmpty() ? "API" : defaultTitle + " API";
    }

    /**
     * Sets a fallback title derived from {@code app.name}. Unlike {@link #setTitle(String)}, this
     * does not count as an explicit configuration, so {@code @OpenAPIDefinition} can still supply
     * the title.
     * @param defaultTitle the fallback application name
     */
    public void setDefaultTitle(String defaultTitle) {
        this.defaultTitle = defaultTitle;
    }

    /**
     * Returns whether the title was explicitly configured.
     * @return {@code true} when explicitly configured
     */
    public boolean isTitleConfigured() {
        return title != null && !title.isEmpty();
    }

    /**
     * Sets the API title.
     * @param title the title
     */
    public void setTitle(String title) {
        this.title = title;
    }

    /**
     * Returns the OpenAPI 3.1 info summary.
     * @return the summary
     */
    public String getSummary() {
        return summary;
    }

    /**
     * Sets the OpenAPI 3.1 info summary.
     * @param summary the summary
     */
    public void setSummary(String summary) {
        this.summary = summary;
    }

    /**
     * Returns the API version.
     * @return the version
     */
    public String getVersion() {
        return version == null || version.isEmpty() ? "1.0.0" : version;
    }

    /**
     * Returns whether the version was explicitly configured.
     * @return {@code true} when explicitly configured
     */
    public boolean isVersionConfigured() {
        return version != null && !version.isEmpty();
    }

    /**
     * Sets the API version.
     * @param version the version
     */
    public void setVersion(String version) {
        this.version = version;
    }

    /**
     * Returns the API description.
     * @return the description
     */
    public String getDescription() {
        return description;
    }

    /**
     * Sets the API description.
     * @param description the description
     */
    public void setDescription(String description) {
        this.description = description;
    }

    /**
     * Returns the terms of service URL.
     * @return the URL
     */
    public String getTermsOfService() {
        return termsOfService;
    }

    /**
     * Sets the terms of service URL.
     * @param termsOfService the URL
     */
    public void setTermsOfService(String termsOfService) {
        this.termsOfService = termsOfService;
    }

    /**
     * Returns the contact name.
     * @return the contact name
     */
    public String getContactName() {
        return contactName;
    }

    /**
     * Sets the contact name.
     * @param contactName the contact name
     */
    public void setContactName(String contactName) {
        this.contactName = contactName;
    }

    /**
     * Returns the contact URL.
     * @return the contact URL
     */
    public String getContactUrl() {
        return contactUrl;
    }

    /**
     * Sets the contact URL.
     * @param contactUrl the contact URL
     */
    public void setContactUrl(String contactUrl) {
        this.contactUrl = contactUrl;
    }

    /**
     * Returns the contact email.
     * @return the contact email
     */
    public String getContactEmail() {
        return contactEmail;
    }

    /**
     * Sets the contact email.
     * @param contactEmail the contact email
     */
    public void setContactEmail(String contactEmail) {
        this.contactEmail = contactEmail;
    }

    /**
     * Returns the license name.
     * @return the license name
     */
    public String getLicenseName() {
        return licenseName;
    }

    /**
     * Sets the license name.
     * @param licenseName the license name
     */
    public void setLicenseName(String licenseName) {
        this.licenseName = licenseName;
    }

    /**
     * Returns the license URL.
     * @return the license URL
     */
    public String getLicenseUrl() {
        return licenseUrl;
    }

    /**
     * Sets the license URL.
     * @param licenseUrl the license URL
     */
    public void setLicenseUrl(String licenseUrl) {
        this.licenseUrl = licenseUrl;
    }

    /**
     * Returns the SPDX license identifier (OpenAPI 3.1).
     * @return the identifier
     */
    public String getLicenseIdentifier() {
        return licenseIdentifier;
    }

    /**
     * Sets the SPDX license identifier (OpenAPI 3.1).
     * @param licenseIdentifier the identifier
     */
    public void setLicenseIdentifier(String licenseIdentifier) {
        this.licenseIdentifier = licenseIdentifier;
    }

    /**
     * Returns the configured server URLs.
     * @return the server URLs
     */
    public List<String> getServers() {
        return servers;
    }

    /**
     * Returns the Ant-style path patterns included in the generated document.
     * @return the include patterns
     */
    public List<String> getIncludePaths() {
        return includePaths;
    }

    /**
     * Returns the Ant-style path patterns excluded from the generated document.
     * @return the exclude patterns
     */
    public List<String> getExcludePaths() {
        return excludePaths;
    }

    /**
     * Returns tag descriptions keyed by tag name.
     * @return the tag descriptions
     */
    public Map<String, String> getTags() {
        return tags;
    }

    /**
     * Returns reusable security schemes keyed by scheme name.
     * @return the security schemes
     */
    public Map<String, SecuritySchemeConfig> getSecuritySchemes() {
        return securitySchemes;
    }

    /**
     * Returns global security requirement names.
     * @return the security scheme names
     */
    public List<String> getSecurity() {
        return security;
    }

    /**
     * Configuration of a single OpenAPI security scheme.
     *
     * @author Tang
     */
    public static final class SecuritySchemeConfig {

        private String type = "http";
        private String description;
        private String name;
        private String in;
        private String scheme;
        private String bearerFormat;
        private String openIdConnectUrl;

        /**
         * Returns the scheme type (apiKey, http, oauth2, openIdConnect, mutualTLS).
         * @return the type
         */
        public String getType() {
            return type;
        }

        /**
         * Sets the scheme type.
         * @param type the type
         */
        public void setType(String type) {
            this.type = type;
        }

        /**
         * Returns the description.
         * @return the description
         */
        public String getDescription() {
            return description;
        }

        /**
         * Sets the description.
         * @param description the description
         */
        public void setDescription(String description) {
            this.description = description;
        }

        /**
         * Returns the API key parameter name.
         * @return the name
         */
        public String getName() {
            return name;
        }

        /**
         * Sets the API key parameter name.
         * @param name the name
         */
        public void setName(String name) {
            this.name = name;
        }

        /**
         * Returns the API key location (header, query or cookie).
         * @return the location
         */
        public String getIn() {
            return in;
        }

        /**
         * Sets the API key location.
         * @param in the location
         */
        public void setIn(String in) {
            this.in = in;
        }

        /**
         * Returns the HTTP authorization scheme.
         * @return the scheme
         */
        public String getScheme() {
            return scheme;
        }

        /**
         * Sets the HTTP authorization scheme.
         * @param scheme the scheme
         */
        public void setScheme(String scheme) {
            this.scheme = scheme;
        }

        /**
         * Returns the bearer format hint.
         * @return the bearer format
         */
        public String getBearerFormat() {
            return bearerFormat;
        }

        /**
         * Sets the bearer format hint.
         * @param bearerFormat the bearer format
         */
        public void setBearerFormat(String bearerFormat) {
            this.bearerFormat = bearerFormat;
        }

        /**
         * Returns the OpenID Connect URL.
         * @return the URL
         */
        public String getOpenIdConnectUrl() {
            return openIdConnectUrl;
        }

        /**
         * Sets the OpenID Connect URL.
         * @param openIdConnectUrl the URL
         */
        public void setOpenIdConnectUrl(String openIdConnectUrl) {
            this.openIdConnectUrl = openIdConnectUrl;
        }
    }
}
