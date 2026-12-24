package org.tenonframework.rpc.message;

import org.tenonframework.rpc.mark.Remote;
import org.tenonframework.rpc.mark.RemoteMethod;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Immutable description of a single remote method invocation.
 *
 * <p>Transports receive the resolved service/method names, arguments and propagated metadata,
 * and are responsible for honoring {@link #timeoutMillis()} when
 * {@link org.tenonframework.rpc.transport.RpcTransport#supportsTimeout()} is {@code true}.</p>
 *
 * @author Tang
 */
public final class RpcRequest {

    private final String service;
    private final String method;
    private final String group;
    private final String version;
    private final Object[] arguments;
    private final Class<?>[] parameterTypes;
    private final Class<?> returnType;
    private final Map<String, String> headers;
    private final long timeoutMillis;
    private final int retries;

    private RpcRequest(Builder builder) {
        this.service = builder.service;
        this.method = builder.method;
        this.group = builder.group;
        this.version = builder.version;
        this.arguments = builder.arguments == null ? new Object[0] : builder.arguments.clone();
        this.parameterTypes = builder.parameterTypes == null
                ? new Class<?>[0] : builder.parameterTypes.clone();
        this.returnType = builder.returnType == null ? void.class : builder.returnType;
        this.headers = Collections.unmodifiableMap(new LinkedHashMap<>(builder.headers));
        this.timeoutMillis = builder.timeoutMillis;
        this.retries = builder.retries;
    }

    /**
     * Creates a new fluent builder.
     * @return the builder
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Returns the remote service name.
     * @return the service name
     */
    public String service() {
        return service;
    }

    /**
     * Returns the remote method name.
     * @return the method name
     */
    public String method() {
        return method;
    }

    /**
     * Returns the optional service group.
     * @return the group
     */
    public String group() {
        return group;
    }

    /**
     * Returns the optional service version.
     * @return the version
     */
    public String version() {
        return version;
    }

    /**
     * Returns a defensive copy of the call arguments.
     * @return the arguments
     */
    public Object[] arguments() {
        return arguments.clone();
    }

    /**
     * Returns a defensive copy of the declared parameter types.
     * @return the parameter types
     */
    public Class<?>[] parameterTypes() {
        return parameterTypes.clone();
    }

    /**
     * Returns the declared return type.
     * @return the return type
     */
    public Class<?> returnType() {
        return returnType;
    }

    /**
     * Returns the propagated request metadata.
     * @return an unmodifiable header map
     */
    public Map<String, String> headers() {
        return headers;
    }

    /**
     * Returns the effective deadline in milliseconds, or {@code -1} when unset.
     * @return the timeout in milliseconds
     */
    public long timeoutMillis() {
        return timeoutMillis;
    }

    /**
     * Returns the retry count, or {@code -1} when using the global setting.
     * @return the retry count
     */
    public int retries() {
        return retries;
    }

    /**
     * Returns a copy of this request with replaced headers.
     * @param headers the headers
     * @return a new request
     */
    public RpcRequest withHeaders(Map<String, String> headers) {
        Builder copy = toBuilder();
        copy.headers.clear();
        if (headers != null) {
            copy.headers.putAll(headers);
        }
        return copy.build();
    }

    /**
     * Returns a copy of this request with a new timeout.
     * @param timeoutMillis the timeout in milliseconds
     * @return a new request
     */
    public RpcRequest withTimeoutMillis(long timeoutMillis) {
        return toBuilder().timeoutMillis(timeoutMillis).build();
    }

    /**
     * Returns a copy of this request with a new retry count.
     * @param retries the retry count
     * @return a new request
     */
    public RpcRequest withRetries(int retries) {
        return toBuilder().retries(retries).build();
    }

    private Builder toBuilder() {
        return builder()
                .service(service)
                .method(method)
                .group(group)
                .version(version)
                .arguments(arguments)
                .parameterTypes(parameterTypes)
                .returnType(returnType)
                .headers(headers)
                .timeoutMillis(timeoutMillis)
                .retries(retries);
    }

    /**
     * Fluent builder for {@link RpcRequest}.
     *
     * @author Tang
     */
    public static final class Builder {

        private String service;
        private String method;
        private String group;
        private String version;
        private Object[] arguments;
        private Class<?>[] parameterTypes;
        private Class<?> returnType;
        private final Map<String, String> headers = new LinkedHashMap<>();
        private long timeoutMillis = -1;
        private int retries = -1;

        private Builder() {
        }

        /**
         * Sets the service name.
         * @param service the service name
         * @return this builder
         */
        public Builder service(String service) {
            this.service = service;
            return this;
        }

        /**
         * Sets the method name.
         * @param method the method name
         * @return this builder
         */
        public Builder method(String method) {
            this.method = method;
            return this;
        }

        /**
         * Sets the service group.
         * @param group the group
         * @return this builder
         */
        public Builder group(String group) {
            this.group = group;
            return this;
        }

        /**
         * Sets the service version.
         * @param version the version
         * @return this builder
         */
        public Builder version(String version) {
            this.version = version;
            return this;
        }

        /**
         * Sets the call arguments.
         * @param arguments the arguments
         * @return this builder
         */
        public Builder arguments(Object[] arguments) {
            this.arguments = arguments;
            return this;
        }

        /**
         * Sets the declared parameter types.
         * @param parameterTypes the parameter types
         * @return this builder
         */
        public Builder parameterTypes(Class<?>[] parameterTypes) {
            this.parameterTypes = parameterTypes;
            return this;
        }

        /**
         * Sets the declared return type.
         * @param returnType the return type
         * @return this builder
         */
        public Builder returnType(Class<?> returnType) {
            this.returnType = returnType;
            return this;
        }

        /**
         * Adds all entries to the metadata map.
         * @param headers the headers
         * @return this builder
         */
        public Builder headers(Map<String, String> headers) {
            if (headers != null) {
                this.headers.putAll(headers);
            }
            return this;
        }

        /**
         * Adds one metadata entry.
         * @param key the key
         * @param value the value
         * @return this builder
         */
        public Builder header(String key, String value) {
            if (key != null && value != null) {
                this.headers.put(key, value);
            }
            return this;
        }

        /**
         * Sets the timeout in milliseconds.
         * @param timeoutMillis the timeout
         * @return this builder
         */
        public Builder timeoutMillis(long timeoutMillis) {
            this.timeoutMillis = timeoutMillis;
            return this;
        }

        /**
         * Sets the retry count.
         * @param retries the retry count
         * @return this builder
         */
        public Builder retries(int retries) {
            this.retries = retries;
            return this;
        }

        /**
         * Builds the request.
         * @return the immutable request
         */
        public RpcRequest build() {
            if (service == null || service.trim().isEmpty()) {
                throw new IllegalArgumentException("RPC service name must not be empty");
            }
            if (method == null || method.trim().isEmpty()) {
                throw new IllegalArgumentException("RPC method name must not be empty");
            }
            return new RpcRequest(this);
        }
    }

    /**
     * Resolves the service name declared by {@link Remote} or falls back to the interface name.
     * @param type the remote interface
     * @return the service name
     */
    public static String resolveServiceName(Class<?> type) {
        Remote annotation = type.getAnnotation(Remote.class);
        if (annotation != null && !annotation.value().trim().isEmpty()) {
            return annotation.value().trim();
        }
        return type.getCanonicalName() == null ? type.getName() : type.getCanonicalName();
    }

    /**
     * Resolves the remote method name declared by {@link RemoteMethod} or falls back to the Java name.
     * @param method the Java method
     * @return the remote method name
     */
    public static String resolveMethodName(java.lang.reflect.Method method) {
        RemoteMethod annotation = method.getAnnotation(RemoteMethod.class);
        if (annotation != null && !annotation.name().trim().isEmpty()) {
            return annotation.name().trim();
        }
        return method.getName();
    }
}
