package org.tenonframework.server;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.ServiceLoader;

/**
 * Discovers {@link ServerExtension} instances for a specific provider.
 *
 * @author Tang
 */
public final class ServerExtensions {

    private ServerExtensions() {
    }

    /**
     * Loads all extensions registered for the given provider name.
     * @param providerName the provider name, for example {@code undertow} or {@code tomcat}
     * @return the matching extensions, never {@code null}
     */
    public static List<ServerExtension<?>> load(String providerName) {
        if (providerName == null) {
            return Collections.emptyList();
        }
        List<ServerExtension<?>> result = new ArrayList<>();
        for (ServerExtension<?> extension : ServiceLoader.load(ServerExtension.class)) {
            if (providerName.equals(extension.providerName())) {
                result.add(extension);
            }
        }
        return result;
    }

    /**
     * Reinterprets a previously loaded extension list with the container handle type.
     * @param extensions the loaded extensions
     * @param <T> the container-specific handle type
     * @return the typed view, never {@code null}
     */
    @SuppressWarnings("unchecked")
    public static <T> List<ServerExtension<T>> cast(List<ServerExtension<?>> extensions) {
        if (extensions == null || extensions.isEmpty()) {
            return Collections.emptyList();
        }
        List<ServerExtension<T>> result = new ArrayList<>(extensions.size());
        for (ServerExtension<?> extension : extensions) {
            result.add((ServerExtension<T>) extension);
        }
        return result;
    }
}
