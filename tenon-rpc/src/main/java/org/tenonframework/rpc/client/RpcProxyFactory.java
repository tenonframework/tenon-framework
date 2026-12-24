package org.tenonframework.rpc.client;

import org.tenonframework.rpc.exception.RpcException;
import org.tenonframework.rpc.mark.Remote;
import org.tenonframework.rpc.mark.RemoteMethod;
import org.tenonframework.rpc.message.RpcRequest;
import org.tenonframework.rpc.message.RpcResponse;
import org.tenonframework.rpc.retry.RpcInvoker;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

/**
 * Creates JDK dynamic proxies for {@link Remote} interfaces.
 *
 * @author Tang
 */
public final class RpcProxyFactory {

    private RpcProxyFactory() {
    }

    /**
     * Creates a proxy that dispatches interface methods through the given invoker.
     * @param type the remote interface
     * @param invoker the invoker
     * @param <T> the interface type
     * @return the proxy instance
     */
    public static <T> T create(Class<T> type, RpcInvoker invoker) {
        if (type == null || !type.isInterface()) {
            throw new IllegalArgumentException("RPC proxy target must be an interface");
        }
        if (!type.isAnnotationPresent(Remote.class)) {
            throw new IllegalArgumentException("RPC interface must be annotated with @Remote: "
                    + type.getName());
        }
        if (invoker == null) {
            throw new IllegalArgumentException("invoker must not be null");
        }
        Remote remote = type.getAnnotation(Remote.class);
        ClassLoader loader = type.getClassLoader() == null
                ? RpcProxyFactory.class.getClassLoader() : type.getClassLoader();
        InvocationHandler handler = new RemoteInvocationHandler(type, remote, invoker);
        return type.cast(Proxy.newProxyInstance(loader, new Class<?>[]{type}, handler));
    }

    /**
     * Invocation handler translating Java method calls into {@link RpcRequest} instances.
     *
     * @author Tang
     */
    private static final class RemoteInvocationHandler implements InvocationHandler {

        private final Class<?> type;
        private final Remote remote;
        private final RpcInvoker invoker;
        private final String service;

        private RemoteInvocationHandler(Class<?> type, Remote remote, RpcInvoker invoker) {
            this.type = type;
            this.remote = remote;
            this.invoker = invoker;
            this.service = RpcRequest.resolveServiceName(type);
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            if (method.getDeclaringClass() == Object.class) {
                return handleObjectMethod(proxy, method, args);
            }
            if (method.isDefault()) {
                try {
                    return InvocationHandler.invokeDefault(proxy, method, args);
                } catch (InvocationTargetException e) {
                    throw e.getCause();
                }
            }
            RemoteMethod annotation = method.getAnnotation(RemoteMethod.class);
            RpcRequest.Builder builder = RpcRequest.builder()
                    .service(service)
                    .method(RpcRequest.resolveMethodName(method))
                    .group(remote.group())
                    .version(remote.version())
                    .arguments(args)
                    .parameterTypes(method.getParameterTypes())
                    .returnType(method.getReturnType());
            if (annotation != null) {
                if (annotation.timeoutMillis() > 0) {
                    builder.timeoutMillis(annotation.timeoutMillis());
                }
                if (annotation.retries() >= 0) {
                    builder.retries(annotation.retries());
                }
            }
            RpcResponse response = invoker.invoke(builder.build());
            if (!response.isSuccess()) {
                Throwable error = response.error();
                if (error instanceof RuntimeException || error instanceof Error) {
                    throw error;
                }
                if (error instanceof Exception) {
                    for (Class<?> declared : method.getExceptionTypes()) {
                        if (declared.isInstance(error)) {
                            throw error;
                        }
                    }
                }
                throw new RpcException("RPC_FAILED", "Remote call failed: "
                        + service + "#" + method.getName(), error);
            }
            return response.result();
        }

        private Object handleObjectMethod(Object proxy, Method method, Object[] args) {
            switch (method.getName()) {
                case "toString":
                    return "RemoteProxy[" + service + " -> " + type.getName() + "]";
                case "hashCode":
                    return System.identityHashCode(proxy);
                case "equals":
                    return proxy == (args == null ? null : args[0]);
                default:
                    throw new UnsupportedOperationException(method.getName());
            }
        }
    }
}
