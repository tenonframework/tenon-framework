package org.tenonframework.rpc.client;

import com.google.inject.ProvisionException;
import com.google.inject.Provider;
import com.google.inject.spi.ProvisionListener;
import org.tenonframework.rpc.mark.Remote;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

/**
 * Guice provision listener that injects {@link Remote} interface fields into provisioned beans.
 *
 * @author Tang
 */
public final class RpcRemoteInjector implements ProvisionListener {

    private final Provider<RpcClientRegistry> registryProvider;

    /**
     * Creates a new injector listener.
     * @param registryProvider the lazy client registry provider
     */
    public RpcRemoteInjector(Provider<RpcClientRegistry> registryProvider) {
        this.registryProvider = registryProvider;
    }

    @Override
    public <T> void onProvision(ProvisionListener.ProvisionInvocation<T> provision) {
        T instance = provision.provision();
        if (instance == null) {
            return;
        }
        Class<?> type = instance.getClass();
        while (type != null && type != Object.class) {
            for (Field field : type.getDeclaredFields()) {
                Class<?> fieldType = field.getType();
                if (!fieldType.isInterface() || !fieldType.isAnnotationPresent(Remote.class)) {
                    continue;
                }
                int modifiers = field.getModifiers();
                if (Modifier.isStatic(modifiers) || Modifier.isFinal(modifiers)) {
                    continue;
                }
                try {
                    field.setAccessible(true);
                    if (field.get(instance) == null) {
                        field.set(instance, registryProvider.get().get(fieldType));
                    }
                } catch (IllegalAccessException e) {
                    throw new ProvisionException("Failed to inject RPC client field '"
                            + type.getName() + "." + field.getName() + "'", e);
                }
            }
            type = type.getSuperclass();
        }
    }
}
