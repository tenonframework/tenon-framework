package org.tenonframework.data.mybatis.mapper;

import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;

import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Enumeration;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Scans configured packages for mapper interfaces.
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
        for (String basePackage : packages) {
            if (basePackage == null || basePackage.trim().isEmpty()) {
                continue;
            }
            collectClasses(basePackage.trim(), result);
        }
        return result;
    }

    /**
     * Collects interface classes from a single package.
     */
    private void collectClasses(String basePackage, Set<Class<?>> result) {
        String path = basePackage.replace('.', '/');
        ClassLoader cl = Thread.currentThread().getContextClassLoader();
        try {
            Enumeration<URL> urls = cl.getResources(path);
            while (urls.hasMoreElements()) {
                URL url = urls.nextElement();
                if (!"file".equals(url.getProtocol())) {
                    LOG.debug("Skip non-file mapper resource: " + url);
                    continue;
                }
                File dir = new File(URLDecoder.decode(url.getFile(), StandardCharsets.UTF_8));
                if (dir.isDirectory()) {
                    walk(dir, basePackage, result);
                }
            }
        } catch (IOException e) {
            LOG.error("Failed to scan mapper package: " + basePackage, e);
        }
    }

    /**
     * Recursively walks a directory for class files.
     */
    private void walk(File dir, String packageName, Set<Class<?>> result) {
        File[] files = dir.listFiles();
        if (files == null) {
            return;
        }
        for (File file : files) {
            if (file.isDirectory()) {
                walk(file, packageName + "." + file.getName(), result);
            } else if (file.getName().endsWith(".class")
                    && !file.getName().contains("$")) {
                String simple = file.getName().substring(0, file.getName().length() - 6);
                load(packageName + "." + simple, result);
            }
        }
    }

    /**
     * Loads a class and keeps it when it is an interface.
     */
    private void load(String className, Set<Class<?>> result) {
        try {
            Class<?> type = Class.forName(className, false,
                    Thread.currentThread().getContextClassLoader());
            if (type.isInterface()) {
                result.add(type);
            }
        } catch (ClassNotFoundException | LinkageError e) {
            LOG.warn("Cannot load mapper interface: " + className, e);
        }
    }
}
