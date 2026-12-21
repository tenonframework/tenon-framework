package org.tenonframework.data.mybatis.mapper;

import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.ioc.bind.ClassPathScanner;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Scans configured packages for mapper interfaces.
 *
 * <p>Classpath traversal is delegated to {@link ClassPathScanner}, which handles both
 * exploded directories ({@code file:}) and classes inside jars ({@code jar:}), including
 * shaded fat jars. Without jar support the mapper interfaces are invisible at runtime and
 * Guice reports a missing implementation for every mapper injected into a service.</p>
 *
 * @author Tang
 */
public final class MapperScanner {

    private static final Log LOG = LogFactory.getLog(MapperScanner.class);

    /**
     * Scans the given packages and returns all discovered interfaces.
     * @param packages the packages to scan
     * @return the mapper interfaces
     */
    public Set<Class<?>> scan(String... packages) {
        Set<Class<?>> result = new LinkedHashSet<>();
        Set<String> valid = new LinkedHashSet<>();
        for (String basePackage : packages) {
            if (basePackage != null && !basePackage.trim().isEmpty()) {
                valid.add(basePackage.trim());
            }
        }
        if (valid.isEmpty()) {
            return result;
        }
        for (Class<?> type : new ClassPathScanner().scanClasses(valid.toArray(new String[0]))) {
            if (type.isInterface() && !type.getName().contains("$")) {
                result.add(type);
            }
        }
        LOG.debug("Discovered " + result.size() + " mapper interface(s)");
        return result;
    }
}
