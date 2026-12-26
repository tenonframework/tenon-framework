package org.tenonframework.web.adapt;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.tenonframework.core.convert.ConversionService;
import org.tenonframework.web.codec.JacksonObjectMapperFactory;
import org.tenonframework.web.config.SerializationConfig;
import org.tenonframework.core.convert.DefaultConversionService;
import org.tenonframework.web.Context;
import org.tenonframework.web.Request;
import org.tenonframework.web.Response;
import org.tenonframework.web.UploadedFile;
import org.tenonframework.web.mark.UploadFile;
import org.tenonframework.web.validation.ArgumentValidator;

import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.QueryParam;
import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.List;
import java.util.Map;

/**
 * Binds context objects, path parameters, query parameters, uploaded files, and JSON body to
 * controller arguments.
 *
 * @author Tang
 */
public final class ArgumentResolver {

    private final ConversionService conversionService = new DefaultConversionService();
    private final ObjectMapper objectMapper;
    private final ArgumentValidator argumentValidator;

    /**
     * Creates a resolver with default serialization settings.
     */
    public ArgumentResolver() {
        this(JacksonObjectMapperFactory.create(new SerializationConfig()), null);
    }

    /**
     * Creates a resolver with a configured object mapper.
     * @param objectMapper the object mapper used for JSON request bodies
     */
    public ArgumentResolver(ObjectMapper objectMapper) {
        this(objectMapper, null);
    }

    /**
     * Creates a resolver with a configured object mapper and an optional argument validator.
     * @param objectMapper the object mapper used for JSON request bodies
     * @param argumentValidator the validator invoked after resolution, may be {@code null}
     */
    public ArgumentResolver(ObjectMapper objectMapper, ArgumentValidator argumentValidator) {
        this.objectMapper = objectMapper == null
                ? JacksonObjectMapperFactory.create(new SerializationConfig()) : objectMapper;
        this.argumentValidator = argumentValidator;
    }

    /**
     * Precompiles the parameter binding rules of a controller method so that request
     * dispatch does not inspect annotations or parameter metadata again.
     * @param method the controller method
     * @return the compiled binders, one per parameter
     */
    public ArgumentBinder[] compile(Method method) {
        Parameter[] parameters = method.getParameters();
        ArgumentBinder[] binders = new ArgumentBinder[parameters.length];
        for (int i = 0; i < parameters.length; i++) {
            binders[i] = compileOne(parameters[i]);
        }
        return binders;
    }

    private ArgumentBinder compileOne(Parameter parameter) {
        Class<?> type = parameter.getType();
        if (Context.class.isAssignableFrom(type)) {
            return new ArgumentBinder(ArgumentBinder.Kind.CONTEXT, null, type, null, null);
        }
        if (Request.class.isAssignableFrom(type)) {
            return new ArgumentBinder(ArgumentBinder.Kind.REQUEST, null, type, null, null);
        }
        if (Response.class.isAssignableFrom(type)) {
            return new ArgumentBinder(ArgumentBinder.Kind.RESPONSE, null, type, null, null);
        }
        UploadFile uploadFile = parameter.getAnnotation(UploadFile.class);
        if (uploadFile != null) {
            String field = uploadFile.value().isEmpty() ? parameter.getName() : uploadFile.value();
            if (UploadedFile.class.isAssignableFrom(type)) {
                return new ArgumentBinder(ArgumentBinder.Kind.UPLOAD_FILE, field, type, null, null);
            }
            if (List.class.isAssignableFrom(type)) {
                return new ArgumentBinder(ArgumentBinder.Kind.UPLOAD_FILES, field, type, null, null);
            }
        }
        for (Annotation annotation : parameter.getAnnotations()) {
            if (annotation instanceof PathParam) {
                return new ArgumentBinder(ArgumentBinder.Kind.PATH_PARAM, ((PathParam) annotation).value(),
                        type, conversionService, null);
            }
            if (annotation instanceof QueryParam) {
                return new ArgumentBinder(ArgumentBinder.Kind.QUERY_PARAM, ((QueryParam) annotation).value(),
                        type, conversionService, null);
            }
        }
        return new ArgumentBinder(ArgumentBinder.Kind.BODY, null, type, null, objectMapper);
    }

    /**
     * Resolves all arguments for a controller method invocation.
     * @param method the method
     * @param request the request
     * @param pathParams the pathParams
     * @return the result
     */
    public Object[] resolve(Method method, RequestContext request, Map<String, String> pathParams) {
        Parameter[] parameters = method.getParameters();
        Object[] args = new Object[parameters.length];
        for (int i = 0; i < parameters.length; i++) {
            Parameter parameter = parameters[i];
            args[i] = resolveOne(parameter, request, pathParams);
        }
        return args;
    }

    /**
     * Resolves all arguments and then validates them, when an argument validator is configured.
     * @param method the method
     * @param request the request
     * @param pathParams the path parameters
     * @param context the current web context, supplied to the validator
     * @param controller the controller instance, supplied to the validator
     * @return the resolved arguments
     */
    public Object[] resolve(Method method, RequestContext request, Map<String, String> pathParams,
                            org.tenonframework.web.Context context, Object controller) {
        Object[] args = resolve(method, request, pathParams);
        if (argumentValidator != null && argumentValidator.supports(controller, method)) {
            argumentValidator.validate(context, controller, method, args);
        }
        return args;
    }

    /**
     * Resolves a single controller method argument.
     * @param parameter the parameter
     * @param request the request
     * @param pathParams the pathParams
     * @return the result
     */
    private Object resolveOne(Parameter parameter, RequestContext request,
                              Map<String, String> pathParams) {
        Class<?> type = parameter.getType();
        Context context = Context.current();
        if (Context.class.isAssignableFrom(type)) {
            return context;
        }
        if (Request.class.isAssignableFrom(type)) {
            return context.request();
        }
        if (Response.class.isAssignableFrom(type)) {
            return context.response();
        }
        UploadFile uploadFile = parameter.getAnnotation(UploadFile.class);
        if (uploadFile != null) {
            String field = uploadFile.value().isEmpty() ? parameter.getName() : uploadFile.value();
            if (UploadedFile.class.isAssignableFrom(type)) {
                return request.getFile(field);
            }
            if (java.util.List.class.isAssignableFrom(type)) {
                return request.getFiles(field);
            }
        }
        for (Annotation annotation : parameter.getAnnotations()) {
            if (annotation instanceof PathParam) {
                String raw = pathParams.get(((PathParam) annotation).value());
                return conversionService.convert(raw, parameter.getType());
            }
            if (annotation instanceof QueryParam) {
                String raw = request.query(((QueryParam) annotation).value());
                return conversionService.convert(raw, parameter.getType());
            }
        }
        // Without annotations, treat the argument as the JSON request body.
        String body = request.getBody();
        if (body == null || body.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.readValue(body, parameter.getType());
        } catch (Exception e) {
            throw new IllegalArgumentException("Cannot bind request body to "
                    + parameter.getType().getName(), e);
        }
    }

    /**
     * Precompiled binding rule for a single controller parameter.
     */
    public static final class ArgumentBinder {

        private enum Kind {
            CONTEXT, REQUEST, RESPONSE, UPLOAD_FILE, UPLOAD_FILES, PATH_PARAM, QUERY_PARAM, BODY
        }

        private final Kind kind;
        private final String name;
        private final Class<?> type;
        private final ConversionService conversionService;
        private final ObjectMapper objectMapper;

        private ArgumentBinder(Kind kind, String name, Class<?> type,
                               ConversionService conversionService, ObjectMapper objectMapper) {
            this.kind = kind;
            this.name = name;
            this.type = type;
            this.conversionService = conversionService;
            this.objectMapper = objectMapper;
        }

        /**
         * Resolves one argument from the current request.
         * @param request the request snapshot
         * @param pathParams the extracted path parameters
         * @param context the current web context
         * @return the bound argument value
         */
        public Object resolve(RequestContext request, Map<String, String> pathParams,
                              Context context) {
            switch (kind) {
                case CONTEXT:
                    return context;
                case REQUEST:
                    return context.request();
                case RESPONSE:
                    return context.response();
                case UPLOAD_FILE:
                    return request.getFile(name);
                case UPLOAD_FILES:
                    return request.getFiles(name);
                case PATH_PARAM:
                    return conversionService.convert(pathParams.get(name), type);
                case QUERY_PARAM:
                    return conversionService.convert(request.query(name), type);
                case BODY:
                default:
                    if (request.isMultipart()) {
                        return null;
                    }
                    byte[] bodyBytes = request.getBodyBytes();
                    if (bodyBytes == null || bodyBytes.length == 0) {
                        return null;
                    }
                    try {
                        return objectMapper.readValue(bodyBytes, type);
                    } catch (Exception e) {
                        throw new IllegalArgumentException("Cannot bind request body to "
                                + type.getName(), e);
                    }
            }
        }
    }
}
