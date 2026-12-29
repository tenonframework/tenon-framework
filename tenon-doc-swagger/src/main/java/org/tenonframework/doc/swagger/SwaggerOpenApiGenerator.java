package org.tenonframework.doc.swagger;

import io.swagger.v3.core.util.Json31;
import io.swagger.v3.core.util.Yaml31;
import io.swagger.v3.oas.annotations.ExternalDocumentation;
import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.Paths;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.responses.ApiResponses;
import jakarta.ws.rs.CookieParam;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.QueryParam;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.ioc.bind.ClassPathScanner;
import org.tenonframework.web.mark.UploadFile;
import org.tenonframework.web.route.PathMatcher;
import org.tenonframework.web.route.Route;

import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Generates an OpenAPI 3.1 document from Tenon's registered {@link Route}s and Swagger
 * annotations ({@code @OpenAPIDefinition}, {@code @Tag}, {@code @Operation},
 * {@code @Parameter}, {@code @RequestBody}, {@code @ApiResponse}, {@code @Schema}).
 *
 * <p>JAX-RS annotations ({@code @Path}, {@code @PathParam}, {@code @QueryParam},
 * {@code @HeaderParam}, {@code @CookieParam}) determine paths and parameter locations.
 * Unannotated non-framework parameters are treated as a JSON request body. The generated
 * schema follows OpenAPI 3.1 / JSON Schema 2020-12 and is serialized with
 * {@link Json31} or {@link Yaml31}.</p>
 *
 * @author Tang
 */
public final class SwaggerOpenApiGenerator {

    private static final Log LOG = LogFactory.getLog(SwaggerOpenApiGenerator.class);
    private static final String APPLICATION_JSON = "application/json";
    private static final String MULTIPART_FORM_DATA = "multipart/form-data";
    private static final String OCTET_STREAM = "application/octet-stream";

    private final SwaggerConfiguration config;
    private final String[] basePackages;
    private final Set<String> usedOperationIds = new HashSet<>();
    private final Map<String, String> tagDescriptions = new LinkedHashMap<>();
    private final Set<String> declaredTags = new LinkedHashSet<>();
    private OpenApiSchemaBuilder schemaBuilder;

    /**
     * Creates a generator using the supplied configuration and scan packages.
     * @param config the Swagger configuration
     * @param basePackages the application component scan packages
     */
    public SwaggerOpenApiGenerator(SwaggerConfiguration config, String[] basePackages) {
        this.config = config == null ? new SwaggerConfiguration() : config;
        this.basePackages = basePackages == null ? new String[0] : basePackages.clone();
    }

    /**
     * Generates the OpenAPI 3.1 model for the given routes.
     * @param routes the registered routes
     * @return the generated OpenAPI document
     */
    public OpenAPI generate(List<Route> routes) {
        OpenAPI openAPI = new OpenAPI();
        openAPI.setOpenapi(SwaggerConfiguration.OPENAPI_VERSION);
        openAPI.setJsonSchemaDialect(SwaggerConfiguration.JSON_SCHEMA_DIALECT);
        openAPI.setPaths(new Paths());
        openAPI.setComponents(new Components());
        this.schemaBuilder = new OpenApiSchemaBuilder(openAPI.getComponents());
        this.usedOperationIds.clear();
        this.tagDescriptions.clear();
        this.declaredTags.clear();
        this.tagDescriptions.putAll(config.getTags());

        Info info = new Info();
        applyDefinition(openAPI, info);
        applyConfiguration(openAPI, info);
        openAPI.setInfo(info);

        PathMatcher matcher = PathMatcher.build()
                .include(config.getIncludePaths().toArray(new String[0]))
                .exclude(config.getExcludePaths().toArray(new String[0]));

        for (Route route : routes == null ? Collections.<Route>emptyList() : routes) {
            String path = normalizePath(route.getPath());
            if (!matcher.match(path)) {
                continue;
            }
            Class<?> resourceClass = resolveResourceClass(route.getController().getClass());
            if (resourceClass == null) {
                continue;
            }
            io.swagger.v3.oas.models.Operation operation = buildOperation(
                    route, resourceClass, openAPI.getComponents());
            if (operation == null) {
                continue;
            }
            PathItem item = openAPI.getPaths().computeIfAbsent(path, ignored -> new PathItem());
            setOperation(item, route.getHttpMethod(), operation);
        }
        openAPI.getPaths().values().removeIf(item -> item.readOperations().isEmpty());

        for (Map.Entry<String, String> entry : tagDescriptions.entrySet()) {
            openAPI.addTagsItem(new io.swagger.v3.oas.models.tags.Tag()
                    .name(entry.getKey()).description(entry.getValue()));
        }
        for (String tag : declaredTags) {
            if (!tagDescriptions.containsKey(tag)) {
                openAPI.addTagsItem(new io.swagger.v3.oas.models.tags.Tag().name(tag));
            }
        }
        LOG.debug("Generated OpenAPI " + openAPI.getOpenapi() + " document with "
                + openAPI.getPaths().size() + " path(s)");
        return openAPI;
    }

    /**
     * Generates and serializes the OpenAPI document according to {@code doc.swagger.format}.
     * @param routes the registered routes
     * @return the serialized document
     */
    public String generateDocument(List<Route> routes) {
        OpenAPI openAPI = generate(routes);
        boolean yaml = "yaml".equalsIgnoreCase(config.getFormat());
        if (yaml) {
            return config.isPretty() ? Yaml31.pretty(openAPI) : serializeYaml(openAPI);
        }
        return config.isPretty() ? Json31.pretty(openAPI) : serializeJson(openAPI);
    }

    /**
     * Serializes an OpenAPI model as compact JSON (OpenAPI 3.1 rules).
     * @param openAPI the document
     * @return the JSON text
     */
    public static String serializeJson(OpenAPI openAPI) {
        try {
            return Json31.mapper().writeValueAsString(openAPI);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to serialize OpenAPI JSON", e);
        }
    }

    /**
     * Serializes an OpenAPI model as YAML (OpenAPI 3.1 rules).
     * @param openAPI the document
     * @return the YAML text
     */
    public static String serializeYaml(OpenAPI openAPI) {
        try {
            return Yaml31.mapper().writeValueAsString(openAPI);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to serialize OpenAPI YAML", e);
        }
    }

    private void applyDefinition(OpenAPI openAPI, Info info) {
        if (basePackages.length == 0) {
            return;
        }
        List<Class<?>> classes;
        try {
            classes = new ClassPathScanner().scanClasses(basePackages);
        } catch (RuntimeException e) {
            LOG.debug("Could not scan base packages for @OpenAPIDefinition: " + e.getMessage());
            return;
        }
        for (Class<?> clazz : classes) {
            OpenAPIDefinition definition = clazz.getAnnotation(OpenAPIDefinition.class);
            if (definition == null) {
                continue;
            }
            io.swagger.v3.oas.annotations.info.Info declared = definition.info();
            if (!declared.title().isEmpty()) {
                info.setTitle(declared.title());
            }
            if (!declared.summary().isEmpty()) {
                info.setSummary(declared.summary());
            }
            if (!declared.description().isEmpty()) {
                info.setDescription(declared.description());
            }
            if (!declared.termsOfService().isEmpty()) {
                info.setTermsOfService(declared.termsOfService());
            }
            if (!declared.version().isEmpty()) {
                info.setVersion(declared.version());
            }
            if (!declared.contact().name().isEmpty() || !declared.contact().url().isEmpty()
                    || !declared.contact().email().isEmpty()) {
                info.setContact(new Contact().name(emptyToNull(declared.contact().name()))
                        .url(emptyToNull(declared.contact().url()))
                        .email(emptyToNull(declared.contact().email())));
            }
            if (!declared.license().name().isEmpty() || !declared.license().identifier().isEmpty()
                    || !declared.license().url().isEmpty()) {
                info.setLicense(new License().name(emptyToNull(declared.license().name()))
                        .url(emptyToNull(declared.license().url()))
                        .identifier(emptyToNull(declared.license().identifier())));
            }
            for (io.swagger.v3.oas.annotations.servers.Server server : definition.servers()) {
                if (!server.url().isEmpty()) {
                    openAPI.addServersItem(new io.swagger.v3.oas.models.servers.Server()
                            .url(server.url()).description(emptyToNull(server.description())));
                }
            }
            for (Tag tag : definition.tags()) {
                if (!tag.name().isEmpty()) {
                    tagDescriptions.putIfAbsent(tag.name(), emptyToNull(tag.description()));
                }
            }
            for (SecurityRequirement requirement : definition.security()) {
                if (!requirement.name().isEmpty()) {
                    openAPI.addSecurityItem(new io.swagger.v3.oas.models.security
                            .SecurityRequirement().addList(requirement.name(),
                            List.of(requirement.scopes())));
                }
            }
            ExternalDocumentation external = definition.externalDocs();
            if (!external.url().isEmpty()) {
                openAPI.setExternalDocs(new io.swagger.v3.oas.models.ExternalDocumentation()
                        .url(external.url()).description(emptyToNull(external.description())));
            }
        }
    }

    private void applyConfiguration(OpenAPI openAPI, Info info) {
        if (config.isTitleConfigured() || info.getTitle() == null) {
            info.setTitle(config.getTitle());
        }
        if (config.isVersionConfigured() || info.getVersion() == null) {
            info.setVersion(config.getVersion());
        }
        setIfPresent(config.getSummary(), info::setSummary);
        setIfPresent(config.getDescription(), info::setDescription);
        setIfPresent(config.getTermsOfService(), info::setTermsOfService);
        if (config.getContactName() != null || config.getContactUrl() != null
                || config.getContactEmail() != null) {
            info.setContact(new Contact().name(config.getContactName())
                    .url(config.getContactUrl()).email(config.getContactEmail()));
        }
        if (config.getLicenseName() != null || config.getLicenseUrl() != null
                || config.getLicenseIdentifier() != null) {
            info.setLicense(new License().name(config.getLicenseName())
                    .url(config.getLicenseUrl()).identifier(config.getLicenseIdentifier()));
        }
        for (String server : config.getServers()) {
            openAPI.addServersItem(new io.swagger.v3.oas.models.servers.Server().url(server));
        }
        for (Map.Entry<String, SwaggerConfiguration.SecuritySchemeConfig> entry :
                config.getSecuritySchemes().entrySet()) {
            openAPI.getComponents().addSecuritySchemes(entry.getKey(),
                    toSecurityScheme(entry.getValue()));
        }
        if (!config.getSecurity().isEmpty()) {
            openAPI.setSecurity(new ArrayList<>());
            for (String name : config.getSecurity()) {
                openAPI.addSecurityItem(new io.swagger.v3.oas.models.security
                        .SecurityRequirement().addList(name));
            }
        }
    }

    private io.swagger.v3.oas.models.security.SecurityScheme toSecurityScheme(
            SwaggerConfiguration.SecuritySchemeConfig source) {
        io.swagger.v3.oas.models.security.SecurityScheme scheme =
                new io.swagger.v3.oas.models.security.SecurityScheme();
        scheme.setType(securityType(source.getType()));
        scheme.setDescription(source.getDescription());
        scheme.setName(source.getName());
        if (source.getIn() != null && !source.getIn().isEmpty()) {
            scheme.setIn(securityIn(source.getIn()));
        }
        scheme.setScheme(source.getScheme());
        scheme.setBearerFormat(source.getBearerFormat());
        scheme.setOpenIdConnectUrl(source.getOpenIdConnectUrl());
        return scheme;
    }

    private io.swagger.v3.oas.models.Operation buildOperation(Route route, Class<?> resourceClass,
                                                              Components components) {
        Method method = route.getMethod();
        Operation declared = method.getAnnotation(Operation.class);
        if (declared != null && declared.hidden()) {
            return null;
        }
        io.swagger.v3.oas.models.Operation operation =
                new io.swagger.v3.oas.models.Operation();

        String operationId = declared != null && !declared.operationId().isEmpty()
                ? declared.operationId()
                : uniqueOperationId(resourceClass.getSimpleName() + "_" + method.getName());
        operation.setOperationId(operationId);

        List<String> tags = operationTags(resourceClass, declared);
        if (!tags.isEmpty()) {
            operation.setTags(tags);
            declaredTags.addAll(tags);
        }
        if (declared != null) {
            setIfPresent(emptyToNull(declared.summary()), operation::setSummary);
            setIfPresent(emptyToNull(declared.description()), operation::setDescription);
            if (declared.deprecated()) {
                operation.setDeprecated(true);
            }
            if (!declared.externalDocs().url().isEmpty()) {
                operation.setExternalDocs(new io.swagger.v3.oas.models.ExternalDocumentation()
                        .url(declared.externalDocs().url())
                        .description(emptyToNull(declared.externalDocs().description())));
            }
            List<io.swagger.v3.oas.models.security.SecurityRequirement> security =
                    securityRequirements(declared.security());
            if (!security.isEmpty()) {
                operation.setSecurity(security);
            }
            List<io.swagger.v3.oas.models.servers.Server> servers =
                    servers(declared.servers());
            if (!servers.isEmpty()) {
                operation.setServers(servers);
            }
        }

        List<Parameter> parameters = new ArrayList<>();
        List<java.lang.reflect.Parameter> bodyParameters = new ArrayList<>();
        for (java.lang.reflect.Parameter parameter : method.getParameters()) {
            String in = parameterLocation(parameter);
            if (in == null) {
                if (parameter.isAnnotationPresent(io.swagger.v3.oas.annotations.Parameter.class)
                        && !parameter.getAnnotation(io.swagger.v3.oas.annotations.Parameter.class)
                        .hidden()) {
                    bodyParameters.add(parameter);
                } else if (!isFrameworkParameter(parameter)) {
                    bodyParameters.add(parameter);
                }
                continue;
            }
            Parameter item = buildParameter(parameter, in);
            if (item != null) {
                parameters.add(item);
            }
        }
        if (!parameters.isEmpty()) {
            operation.setParameters(parameters);
        }
        if (declared != null) {
            applyDeclaredParameters(operation, declared.parameters());
        }

        io.swagger.v3.oas.models.parameters.RequestBody requestBody = buildRequestBody(
                bodyParameters, method, declared);
        if (requestBody != null) {
            operation.setRequestBody(requestBody);
        }

        operation.setResponses(buildResponses(method, declared, components));
        return operation;
    }

    private List<String> operationTags(Class<?> resourceClass, Operation declared) {
        if (declared != null && declared.tags().length > 0) {
            return List.of(declared.tags());
        }
        io.swagger.v3.oas.annotations.tags.Tag classTag =
                resourceClass.getAnnotation(io.swagger.v3.oas.annotations.tags.Tag.class);
        if (classTag != null && !classTag.name().isEmpty()) {
            tagDescriptions.putIfAbsent(classTag.name(), emptyToNull(classTag.description()));
            return List.of(classTag.name());
        }
        String name = resourceClass.getSimpleName();
        if (name.endsWith("Controller")) {
            name = name.substring(0, name.length() - "Controller".length());
        }
        return name.isEmpty() ? Collections.emptyList() : List.of(name);
    }

    private Parameter buildParameter(java.lang.reflect.Parameter parameter, String in) {
        io.swagger.v3.oas.annotations.Parameter declared =
                parameter.getAnnotation(io.swagger.v3.oas.annotations.Parameter.class);
        if (declared != null && declared.hidden()) {
            return null;
        }
        String name = declared != null && !declared.name().isEmpty() ? declared.name()
                : declaredName(parameter);
        if (name == null || name.isEmpty()) {
            name = parameter.getName();
        }
        Schema schemaAnnotation = declared != null ? declared.schema() : null;
        io.swagger.v3.oas.models.media.Schema<?> schema =
                schemaBuilder.schemaFor(parameter.getParameterizedType(),
                        schemaAnnotation != null && !isDefaultSchema(schemaAnnotation)
                                ? schemaAnnotation : null);
        if (schema == null) {
            schema = new io.swagger.v3.oas.models.media.Schema<>();
            schema.setTypes(Collections.singleton("string"));
        }
        Parameter item = new Parameter().name(name).in(in).schema(schema);
        if ("path".equals(in)) {
            item.setRequired(true);
        }
        if (declared != null) {
            if (declared.required() || "path".equals(in)) {
                item.setRequired(true);
            }
            setIfPresent(emptyToNull(declared.description()), item::setDescription);
            if (declared.deprecated()) {
                item.setDeprecated(true);
            }
            setIfPresent(emptyToNull(declared.example()), item::setExample);
        }
        return item;
    }

    private void applyDeclaredParameters(io.swagger.v3.oas.models.Operation operation,
                                         io.swagger.v3.oas.annotations.Parameter[] declared) {
        for (io.swagger.v3.oas.annotations.Parameter annotation : declared) {
            if (annotation.hidden() || annotation.name().isEmpty()) {
                continue;
            }
            io.swagger.v3.oas.models.media.Schema<?> schema =
                    isDefaultSchema(annotation.schema())
                            ? null : schemaBuilder.schemaFor(String.class, annotation.schema());
            Parameter item = new Parameter().name(annotation.name()).schema(schema);
            if (annotation.in() != io.swagger.v3.oas.annotations.enums.ParameterIn.DEFAULT) {
                item.setIn(annotation.in().name().toLowerCase());
            } else {
                item.setIn("query");
            }
            if (annotation.required()) {
                item.setRequired(true);
            }
            setIfPresent(emptyToNull(annotation.description()), item::setDescription);
            setIfPresent(emptyToNull(annotation.example()), item::setExample);
            if (annotation.deprecated()) {
                item.setDeprecated(true);
            }
            operation.addParametersItem(item);
        }
    }

    private io.swagger.v3.oas.models.parameters.RequestBody buildRequestBody(
            List<java.lang.reflect.Parameter> bodyParameters, Method method, Operation declared) {
        if (declared != null && hasDeclaredRequestBody(declared.requestBody())) {
            return toRequestBody(declared.requestBody());
        }
        for (java.lang.reflect.Parameter parameter : bodyParameters) {
            RequestBody annotation = parameter.getAnnotation(RequestBody.class);
            if (annotation != null) {
                return toRequestBody(annotation);
            }
        }
        if (bodyParameters.isEmpty()) {
            return null;
        }
        io.swagger.v3.oas.models.media.Content content =
                new io.swagger.v3.oas.models.media.Content();
        boolean multipart = false;
        io.swagger.v3.oas.models.media.Schema<?> multipartSchema =
                new io.swagger.v3.oas.models.media.Schema<>();
        multipartSchema.setTypes(Collections.singleton("object"));
        Map<String, io.swagger.v3.oas.models.media.Schema> properties = new LinkedHashMap<>();

        for (java.lang.reflect.Parameter parameter : bodyParameters) {
            if (parameter.isAnnotationPresent(UploadFile.class)) {
                multipart = true;
                UploadFile upload = parameter.getAnnotation(UploadFile.class);
                String name = !upload.value().isEmpty() ? upload.value() : parameter.getName();
                io.swagger.v3.oas.models.media.Schema<?> binary =
                        new io.swagger.v3.oas.models.media.Schema<>();
                binary.setTypes(Collections.singleton("string"));
                binary.setFormat("binary");
                properties.put(name, binary);
                continue;
            }
            Schema schemaAnnotation = parameter.getAnnotation(Schema.class);
            io.swagger.v3.oas.models.media.Schema<?> schema = schemaBuilder.schemaFor(
                    parameter.getParameterizedType(),
                    schemaAnnotation != null && !isDefaultSchema(schemaAnnotation)
                            ? schemaAnnotation : null);
            if (schema == null) {
                schema = new io.swagger.v3.oas.models.media.Schema<>();
                schema.setTypes(Collections.singleton("string"));
            }
            if (multipart) {
                properties.put(parameter.getName(), schema);
            } else {
                content.addMediaType(APPLICATION_JSON,
                        new MediaType().schema(schema));
                return new io.swagger.v3.oas.models.parameters.RequestBody().content(content);
            }
        }
        if (multipart) {
            multipartSchema.setProperties(properties);
            content.addMediaType(MULTIPART_FORM_DATA, new MediaType().schema(multipartSchema));
            return new io.swagger.v3.oas.models.parameters.RequestBody().content(content);
        }
        return null;
    }

    private ApiResponses buildResponses(Method method, Operation declared, Components components) {
        ApiResponses responses = new ApiResponses();
        io.swagger.v3.oas.models.media.Schema<?> returnSchema = returnSchema(method);
        responses.addApiResponse("200", new io.swagger.v3.oas.models.responses.ApiResponse()
                .description("OK")
                .content(returnContent(method, returnSchema)));

        List<ApiResponse> declaredResponses = new ArrayList<>();
        if (declared != null) {
            declaredResponses.addAll(List.of(declared.responses()));
        }
        io.swagger.v3.oas.annotations.responses.ApiResponses methodResponses =
                method.getAnnotation(io.swagger.v3.oas.annotations.responses.ApiResponses.class);
        if (methodResponses != null) {
            declaredResponses.addAll(List.of(methodResponses.value()));
        }
        ApiResponse single = method.getAnnotation(ApiResponse.class);
        if (single != null) {
            declaredResponses.add(single);
        }
        for (ApiResponse annotation : declaredResponses) {
            String code = annotation.responseCode().isEmpty()
                    ? ApiResponses.DEFAULT : annotation.responseCode();
            io.swagger.v3.oas.models.responses.ApiResponse response =
                    new io.swagger.v3.oas.models.responses.ApiResponse();
            if (!annotation.ref().isEmpty()) {
                response.set$ref(annotation.ref());
                responses.addApiResponse(code, response);
                continue;
            }
            response.setDescription(annotation.description().isEmpty()
                    ? "OK" : annotation.description());
            io.swagger.v3.oas.models.media.Content content =
                    annotationContent(annotation, method, returnSchema);
            if (content != null) {
                response.setContent(content);
            }
            responses.addApiResponse(code, response);
        }
        return responses;
    }

    private io.swagger.v3.oas.models.media.Content returnContent(
            Method method, io.swagger.v3.oas.models.media.Schema<?> schema) {
        if (schema == null) {
            return null;
        }
        String mediaType = binaryReturn(method) ? OCTET_STREAM : APPLICATION_JSON;
        return new io.swagger.v3.oas.models.media.Content()
                .addMediaType(mediaType, new MediaType().schema(schema));
    }

    private io.swagger.v3.oas.models.media.Schema<?> returnSchema(Method method) {
        Class<?> returnType = method.getReturnType();
        if (returnType == void.class || returnType == Void.class) {
            return null;
        }
        Schema annotation = method.getAnnotation(Schema.class);
        if (annotation != null && !isDefaultSchema(annotation)) {
            if (annotation.implementation() != Void.class) {
                return schemaBuilder.schemaFor(annotation.implementation(), annotation);
            }
        }
        if (binaryReturn(method)) {
            io.swagger.v3.oas.models.media.Schema<?> binary =
                    new io.swagger.v3.oas.models.media.Schema<>();
            binary.setTypes(Collections.singleton("string"));
            binary.setFormat("binary");
            return binary;
        }
        return schemaBuilder.schemaFor(method.getGenericReturnType(),
                annotation != null && !isDefaultSchema(annotation) ? annotation : null);
    }

    private static boolean binaryReturn(Method method) {
        Class<?> type = method.getReturnType();
        return type == byte[].class || type.getName().endsWith(".RawBody")
                || type.getName().endsWith(".StreamBody")
                || java.io.InputStream.class.isAssignableFrom(type);
    }

    private io.swagger.v3.oas.models.media.Content annotationContent(
            ApiResponse annotation, Method method,
            io.swagger.v3.oas.models.media.Schema<?> returnSchema) {
        if (annotation.content().length > 0) {
            io.swagger.v3.oas.models.media.Content content =
                    new io.swagger.v3.oas.models.media.Content();
            for (Content item : annotation.content()) {
                String mediaType = item.mediaType().isEmpty() ? APPLICATION_JSON : item.mediaType();
                io.swagger.v3.oas.models.media.Schema<?> schema =
                        isDefaultSchema(item.schema())
                                ? null : schemaBuilder.schemaFor(String.class, item.schema());
                if (schema == null) {
                    schema = returnSchema;
                }
                content.addMediaType(mediaType, new MediaType().schema(schema));
            }
            return content;
        }
        if (annotation.useReturnTypeSchema()) {
            return returnContent(method, returnSchema);
        }
        return null;
    }

    private io.swagger.v3.oas.models.parameters.RequestBody toRequestBody(RequestBody declared) {
        io.swagger.v3.oas.models.parameters.RequestBody body =
                new io.swagger.v3.oas.models.parameters.RequestBody();
        if (!declared.ref().isEmpty()) {
            body.set$ref(declared.ref());
            return body;
        }
        if (!declared.description().isEmpty()) {
            body.setDescription(declared.description());
        }
        if (declared.required()) {
            body.setRequired(true);
        }
        io.swagger.v3.oas.models.media.Content content =
                new io.swagger.v3.oas.models.media.Content();
        for (Content item : declared.content()) {
            String mediaType = item.mediaType().isEmpty() ? APPLICATION_JSON : item.mediaType();
            io.swagger.v3.oas.models.media.Schema<?> schema =
                    isDefaultSchema(item.schema())
                            ? null : schemaBuilder.schemaFor(String.class, item.schema());
            content.addMediaType(mediaType, new MediaType().schema(schema));
        }
        if (!content.isEmpty()) {
            body.setContent(content);
        }
        return body;
    }

    private static boolean hasDeclaredRequestBody(RequestBody declared) {
        return declared != null && (!declared.description().isEmpty() || declared.required()
                || declared.content().length > 0 || !declared.ref().isEmpty());
    }

    private static List<io.swagger.v3.oas.models.security.SecurityRequirement>
            securityRequirements(SecurityRequirement[] declared) {
        List<io.swagger.v3.oas.models.security.SecurityRequirement> result = new ArrayList<>();
        for (SecurityRequirement item : declared) {
            if (!item.name().isEmpty()) {
                result.add(new io.swagger.v3.oas.models.security.SecurityRequirement()
                        .addList(item.name(), List.of(item.scopes())));
            }
        }
        return result;
    }

    private static List<io.swagger.v3.oas.models.servers.Server> servers(
            io.swagger.v3.oas.annotations.servers.Server[] declared) {
        List<io.swagger.v3.oas.models.servers.Server> result = new ArrayList<>();
        for (io.swagger.v3.oas.annotations.servers.Server item : declared) {
            if (!item.url().isEmpty()) {
                result.add(new io.swagger.v3.oas.models.servers.Server()
                        .url(item.url()).description(emptyToNull(item.description())));
            }
        }
        return result;
    }

    private static void setOperation(PathItem item, String verb,
                                     io.swagger.v3.oas.models.Operation operation) {
        switch (verb) {
            case "GET" -> item.setGet(operation);
            case "POST" -> item.setPost(operation);
            case "PUT" -> item.setPut(operation);
            case "DELETE" -> item.setDelete(operation);
            case "PATCH" -> item.setPatch(operation);
            case "OPTIONS" -> item.setOptions(operation);
            case "HEAD" -> item.setHead(operation);
            default -> LOG.debug("Unsupported HTTP method for OpenAPI: " + verb);
        }
    }

    private String uniqueOperationId(String base) {
        String id = base;
        int index = 2;
        while (usedOperationIds.contains(id)) {
            id = base + "_" + index++;
        }
        usedOperationIds.add(id);
        return id;
    }

    private static String parameterLocation(java.lang.reflect.Parameter parameter) {
        PathParam path = parameter.getAnnotation(PathParam.class);
        if (path != null) {
            return "path";
        }
        QueryParam query = parameter.getAnnotation(QueryParam.class);
        if (query != null) {
            return "query";
        }
        HeaderParam header = parameter.getAnnotation(HeaderParam.class);
        if (header != null) {
            return "header";
        }
        CookieParam cookie = parameter.getAnnotation(CookieParam.class);
        if (cookie != null) {
            return "cookie";
        }
        io.swagger.v3.oas.annotations.Parameter declared =
                parameter.getAnnotation(io.swagger.v3.oas.annotations.Parameter.class);
        if (declared != null
                && declared.in() != io.swagger.v3.oas.annotations.enums.ParameterIn.DEFAULT) {
            return declared.in().name().toLowerCase();
        }
        return null;
    }

    private static String declaredName(java.lang.reflect.Parameter parameter) {
        for (Annotation annotation : parameter.getAnnotations()) {
            String name = annotation.annotationType().getName();
            if (name.equals(PathParam.class.getName()) || name.equals(QueryParam.class.getName())
                    || name.equals(HeaderParam.class.getName())
                    || name.equals(CookieParam.class.getName())) {
                try {
                    Object value = annotation.annotationType().getMethod("value").invoke(annotation);
                    if (value instanceof String text && !text.isEmpty()) {
                        return text;
                    }
                } catch (ReflectiveOperationException ignored) {
                    return null;
                }
            }
        }
        return null;
    }

    private static boolean isFrameworkParameter(java.lang.reflect.Parameter parameter) {
        String name = parameter.getType().getName();
        return name.startsWith("org.tenonframework.web.Context")
                || name.startsWith("org.tenonframework.web.Request")
                || name.startsWith("org.tenonframework.web.Response");
    }

    private static boolean isDefaultSchema(Schema schema) {
        if (schema == null) {
            return true;
        }
        return schema.name().isEmpty() && schema.title().isEmpty()
                && schema.description().isEmpty() && schema.format().isEmpty()
                && schema.type().isEmpty() && schema.types().length == 0
                && schema.implementation() == Void.class && schema.ref().isEmpty()
                && schema.example().isEmpty() && schema.defaultValue().isEmpty()
                && schema.allowableValues().length == 0 && !schema.required()
                && !schema.hidden() && !schema.nullable() && !schema.deprecated()
                && schema.minimum().isEmpty() && schema.maximum().isEmpty()
                && schema.minLength() <= 0 && schema.maxLength() <= 0
                && schema.pattern().isEmpty() && schema.accessMode()
                == Schema.AccessMode.AUTO && schema.requiredMode()
                == Schema.RequiredMode.AUTO && !schema.readOnly() && !schema.writeOnly()
                && !schema.enumAsRef() && schema.exclusiveMinimumValue() == 0
                && schema.exclusiveMaximumValue() == 0 && !schema.exclusiveMinimum()
                && !schema.exclusiveMaximum();
    }

    private static Class<?> resolveResourceClass(Class<?> type) {
        for (Class<?> current = type;
             current != null && current != Object.class;
             current = current.getSuperclass()) {
            if (current.isAnnotationPresent(jakarta.ws.rs.Path.class)) {
                return current;
            }
        }
        return null;
    }

    private static String normalizePath(String path) {
        String normalized = path == null ? "/" : path.trim();
        if (!normalized.startsWith("/")) {
            normalized = "/" + normalized;
        }
        return normalized;
    }

    private static io.swagger.v3.oas.models.security.SecurityScheme.Type securityType(String type) {
        String normalized = type == null ? "http" : type.toUpperCase().replace("-", "");
        return switch (normalized) {
            case "APIKEY" -> io.swagger.v3.oas.models.security.SecurityScheme.Type.APIKEY;
            case "OAUTH2" -> io.swagger.v3.oas.models.security.SecurityScheme.Type.OAUTH2;
            case "OPENIDCONNECT" ->
                    io.swagger.v3.oas.models.security.SecurityScheme.Type.OPENIDCONNECT;
            case "MUTUALTLS" -> io.swagger.v3.oas.models.security.SecurityScheme.Type.MUTUALTLS;
            default -> io.swagger.v3.oas.models.security.SecurityScheme.Type.HTTP;
        };
    }

    private static io.swagger.v3.oas.models.security.SecurityScheme.In securityIn(String in) {
        return switch (in.toUpperCase()) {
            case "QUERY" -> io.swagger.v3.oas.models.security.SecurityScheme.In.QUERY;
            case "COOKIE" -> io.swagger.v3.oas.models.security.SecurityScheme.In.COOKIE;
            default -> io.swagger.v3.oas.models.security.SecurityScheme.In.HEADER;
        };
    }

    private static String emptyToNull(String value) {
        return value == null || value.isEmpty() ? null : value;
    }

    private static void setIfPresent(String value, java.util.function.Consumer<String> setter) {
        if (value != null && !value.isEmpty()) {
            setter.accept(value);
        }
    }
}
