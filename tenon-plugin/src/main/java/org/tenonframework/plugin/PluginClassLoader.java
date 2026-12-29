package org.tenonframework.plugin;

import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * Class loader dedicated to a single plugin.
 *
 * <p>Delegation is parent-first by default, so host and framework APIs shared through the
 * parent loader ({@code org.tenonframework.*}, Jakarta APIs, the host application's SPI
 * interfaces) resolve to the exact same {@link Class} objects in the host and in the plugin.
 * A configurable set of package prefixes can opt into child-first loading for plugin-private
 * libraries that must not resolve against a copy on the host class path.</p>
 *
 * <p>The plugin's own classes are never added to the host class path: unloading closes this
 * loader and drops the last reference to it, allowing the garbage collector to reclaim the
 * class loader and all plugin classes.</p>
 *
 * @author Tang
 */
public final class PluginClassLoader extends URLClassLoader {

    private final String pluginId;
    private final List<String> childFirstPackages;

    /**
     * Creates a class loader for one plugin.
     * @param pluginId the plugin id, used for diagnostics
     * @param urls the plugin jar URLs
     * @param parent the host class loader used for parent-first delegation
     * @param childFirstPackages package prefixes that must be loaded child-first
     */
    public PluginClassLoader(String pluginId, URL[] urls, ClassLoader parent,
                             Collection<String> childFirstPackages) {
        super(urls == null ? new URL[0] : urls.clone(), parent);
        this.pluginId = pluginId == null ? "" : pluginId;
        this.childFirstPackages = childFirstPackages == null
                ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(childFirstPackages));
    }

    /**
     * Returns the plugin id this loader belongs to.
     * @return the plugin id
     */
    public String getPluginId() {
        return pluginId;
    }

    /**
     * Returns the configured child-first package prefixes.
     * @return the package prefixes, never {@code null}
     */
    public List<String> getChildFirstPackages() {
        return childFirstPackages;
    }

    @Override
    protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
        if (!isChildFirst(name)) {
            return super.loadClass(name, resolve);
        }
        synchronized (getClassLoadingLock(name)) {
            Class<?> loaded = findLoadedClass(name);
            if (loaded == null) {
                try {
                    loaded = findClass(name);
                } catch (ClassNotFoundException ignored) {
                    // Fall back to the parent when the plugin does not bundle the class.
                }
            }
            if (loaded == null) {
                return super.loadClass(name, resolve);
            }
            if (resolve) {
                resolveClass(loaded);
            }
            return loaded;
        }
    }

    private boolean isChildFirst(String className) {
        for (String prefix : childFirstPackages) {
            if (className.equals(prefix) || className.startsWith(prefix + ".")) {
                return true;
            }
        }
        return false;
    }
}
