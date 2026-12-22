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

import javax.ws.rs.PathParam;
import javax.ws.rs.QueryParam;
import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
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

    /**
     * Creates a resolver with default serialization settings.
     */
    public ArgumentResolver() {
        this(JacksonObjectMapperFactory.create(new SerializationConfig()));
    }

    /**
     * Creates a resolver with a configured object mapper.
     * @param objectMapper the object mapper used for JSON request bodies
     */
    public ArgumentResolver(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper == null
                ? JacksonObjectMapperFactory.create(new SerializationConfig()) : objectMapper;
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
}
