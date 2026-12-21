package org.tenonframework.ioc.bind;

import org.tenonframework.core.tool.AnnotationUtils;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.ioc.mark.Bean;
import org.tenonframework.ioc.mark.Component;

import java.io.File;
import java.io.IOException;
import java.net.JarURLConnection;
import java.net.URL;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/**
 * Classpath scanner that discovers components within configured base packages.
 *
 * @author Tang
 */
public class ClassPathScanner {

    private static final Log LOG = LogFactory.getLog(ClassPathScanner.class);

    /**
     * Scans the given base packages and returns the discovered component definitions.
     * @param basePackages the basePackages
     * @return the result
     */
    public Set<BeanDefinition> scan(String... basePackages) {
        Set<BeanDefinition> definitions = new LinkedHashSet<>();
        for (Class<?> clazz : sortedClasses(basePackages)) {
            Component component = AnnotationUtils.findMergedAnnotation(clazz, Component.class);
            if (component == null) {
                continue;
            }
            String name = component.value().isEmpty()
                    /**
                     * Derives the default bean name from a class name.
                     * @param clazz the clazz
                     * @return the result
                     */
                    ? defaultBeanName(clazz) : component.value();
            List<AnnotatedElement> conditions = new ArrayList<>();
            conditions.add(clazz);
            definitions.add(new BeanDefinition(clazz, name, false, conditions));
        }
        return definitions;
    }

    /**
     * Returns all classes found in the given base packages in a stable order.
     * @param basePackages the basePackages
     * @return the discovered classes
     */
    public List<Class<?>> scanClasses(String... basePackages) {
        return sortedClasses(basePackages);
    }

    /**
     * Scans the given base packages for {@code @Bean} factory methods on Tenon components.
     * @param basePackages the basePackages
     * @return the discovered factory method definitions
     */
    public Set<FactoryMethodDefinition> scanBeanMethods(String... basePackages) {
        Set<FactoryMethodDefinition> definitions = new LinkedHashSet<>();
        for (Class<?> clazz : sortedClasses(basePackages)) {
            Component component = AnnotationUtils.findMergedAnnotation(clazz, Component.class);
            if (component == null) {
                continue;
            }
            for (Method method : declaredMethods(clazz)) {
                Bean bean = AnnotationUtils.findMergedAnnotation(method, Bean.class);
                if (bean == null) {
                    continue;
                }
                List<AnnotatedElement> conditions = new ArrayList<>();
                conditions.add(clazz);
                conditions.add(method);
                String name = bean.value().isEmpty() ? method.getName() : bean.value();
                definitions.add(new FactoryMethodDefinition(
                        clazz, method, name, method.getReturnType(), conditions));
            }
        }
        return definitions;
    }

    /**
     * Returns all declared methods of the class hierarchy, excluding {@code Object}.
     * @param type the type
     * @return the methods
     */
    private List<Method> declaredMethods(Class<?> type) {
        List<Method> methods = new ArrayList<>();
        for (Class<?> current = type;
             current != null && current != Object.class;
             current = current.getSuperclass()) {
            for (Method method : current.getDeclaredMethods()) {
                if (!method.isSynthetic() && !method.isBridge()) {
                    methods.add(method);
                }
            }
        }
        methods.sort(Comparator.comparing(Method::getName)
                .thenComparing(ClassPathScanner::parameterSignature));
        return methods;
    }

    /**
     * Returns a stable signature for a method, used to order factory method registration.
     * @param method the method
     * @return the signature
     */
    private static String parameterSignature(Method method) {
        StringBuilder signature = new StringBuilder();
        for (Class<?> parameter : method.getParameterTypes()) {
            signature.append(parameter.getName()).append(',');
        }
        return signature.toString();
    }

    /**
     * Returns all candidate classes in a stable order so conditional bean registration is
     * deterministic across runs.
     * @param basePackages the basePackages
     * @return the sorted classes
     */
    private List<Class<?>> sortedClasses(String... basePackages) {
        Set<Class<?>> classes = new LinkedHashSet<>();
        for (String basePackage : basePackages) {
            classes.addAll(scanPackage(basePackage));
        }
        List<Class<?>> sorted = new ArrayList<>(classes);
        sorted.sort(Comparator.comparing(Class::getName));
        return sorted;
    }

    /**
     * Scans a single base package for candidate classes.
     * @param basePackage the basePackage
     * @return the result
     */
    private Set<Class<?>> scanPackage(String basePackage) {
        Set<Class<?>> classes = new LinkedHashSet<>();
        String path = basePackage.replace('.', '/');
        ClassLoader cl = Thread.currentThread().getContextClassLoader();
        try {
            Enumeration<URL> urls = cl.getResources(path);
            while (urls.hasMoreElements()) {
                URL url = urls.nextElement();
                if ("file".equals(url.getProtocol())) {
                    File dir = new File(URLDecoder.decode(url.getFile(), StandardCharsets.UTF_8));
                    if (dir.isDirectory()) {
                        collectClasses(dir, basePackage, classes);
                    }
                } else if ("jar".equals(url.getProtocol())) {
                    collectJarClasses(url, path, classes);
                } else {
                    LOG.debug("Skip unsupported resource: " + url);
                }
            }
        } catch (IOException e) {
            LOG.error("Failed to scan package: " + basePackage, e);
        }
        return classes;
    }

    /**
     * Collects classes from a jar resource on the classpath.
     * @param url the jar resource URL
     * @param path the package path inside the jar
     * @param classes the classes
     */
    private void collectJarClasses(URL url, String path, Set<Class<?>> classes) {
        try {
            JarURLConnection connection = (JarURLConnection) url.openConnection();
            connection.setUseCaches(false);
            try (JarFile jar = connection.getJarFile()) {
                String prefix = path.isEmpty() ? "" : path + "/";
                Enumeration<JarEntry> entries = jar.entries();
                while (entries.hasMoreElements()) {
                    JarEntry entry = entries.nextElement();
                    String name = entry.getName();
                    if (entry.isDirectory() || !name.startsWith(prefix)
                            || !name.endsWith(".class")) {
                        continue;
                    }
                    String className = name.substring(0, name.length() - 6).replace('/', '.');
                    loadClass(className, classes);
                }
            }
        } catch (IOException e) {
            LOG.error("Failed to scan jar resource: " + url, e);
        }
    }

    /**
     * Recursively collects classes from a directory.
     * @param dir the dir
     * @param packageName the packageName
     * @param classes the classes
     */
    private void collectClasses(File dir, String packageName, Set<Class<?>> classes) {
        File[] files = dir.listFiles();
        if (files == null) {
            return;
        }
        for (File file : files) {
            if (file.isDirectory()) {
                collectClasses(file, packageName + "." + file.getName(), classes);
            } else if (file.getName().endsWith(".class")) {
                String simple = file.getName().substring(0, file.getName().length() - 6);
                loadClass(packageName + "." + simple, classes);
            }
        }
    }

    /**
     * Loads a class by name and adds it to the result set.
     * @param className the className
     * @param classes the classes
     */
    private void loadClass(String className, Set<Class<?>> classes) {
        try {
            classes.add(Class.forName(className, false,
                    Thread.currentThread().getContextClassLoader()));
        } catch (ClassNotFoundException | LinkageError e) {
            LOG.warn("Cannot load class: " + className, e);
        }
    }

    /**
     * Derives the default bean name from a class name.
     * @param clazz the clazz
     * @return the result
     */
    private String defaultBeanName(Class<?> clazz) {
        String simple = clazz.getSimpleName();
        char[] chars = simple.toCharArray();
        chars[0] = Character.toLowerCase(chars[0]);
        return new String(chars);
    }
}
