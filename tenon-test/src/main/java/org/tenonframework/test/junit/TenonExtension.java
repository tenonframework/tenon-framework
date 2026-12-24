package org.tenonframework.test.junit;

import com.google.inject.Injector;
import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.TestInstancePostProcessor;
import org.tenonframework.context.ConfigurableAppContext;
import org.tenonframework.test.context.TenonTestContext;
import org.tenonframework.test.mark.TenonTest;

import java.lang.reflect.Field;

/**
 * JUnit 5 extension that starts an application context and injects test instances.
 *
 * @author Tang
 */
public final class TenonExtension implements BeforeAllCallback, TestInstancePostProcessor,
        AfterAllCallback {

    private static final ExtensionContext.Namespace NAMESPACE =
            ExtensionContext.Namespace.create(TenonExtension.class);
    private static final String KEY_PROPERTIES_APPLIED = "propertiesApplied";

    /**
     * Creates and caches the application context before all tests in a class.
     * @param context the context
     */
    @Override
    public void beforeAll(ExtensionContext context) {
        Class<?> testClass = context.getRequiredTestClass();
        TenonTest ann = testClass.getAnnotation(TenonTest.class);
        if (ann == null) {
            return;
        }
        boolean applied = TenonTestContext.applyProperties(testClass);
        context.getStore(NAMESPACE).put(KEY_PROPERTIES_APPLIED, applied);
        Injector injector;
        try {
            injector = TenonTestContext.createInjector(testClass, ann.basePackages());
            ConfigurableAppContext appContext = TenonTestContext.createContext(injector);
            context.getStore(NAMESPACE).put(Injector.class, injector);
            context.getStore(NAMESPACE).put(ConfigurableAppContext.class, appContext);
        } catch (RuntimeException e) {
            if (applied) {
                TenonTestContext.clearProperties();
            }
            throw e;
        }
    }

    /**
     * Injects dependencies into a test instance after construction.
     * @param testInstance the testInstance
     * @param context the context
     */
    @Override
    public void postProcessTestInstance(Object testInstance, ExtensionContext context) {
        Injector injector = context.getStore(NAMESPACE).get(Injector.class, Injector.class);
        if (injector == null) {
            return;
        }
        injector.injectMembers(testInstance);
        // Inject a Mockito mock into fields declared with @Stub.
        for (Field field : testInstance.getClass().getDeclaredFields()) {
            if (field.isAnnotationPresent(org.tenonframework.test.mark.Stub.class)) {
                try {
                    field.setAccessible(true);
                    field.set(testInstance, injector.getInstance(field.getType()));
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException("Failed to inject stub field: " + field.getName(), e);
                }
            }
        }
    }

    /**
     * Closes the cached application context after all tests in a class.
     * @param context the context
     */
    @Override
    public void afterAll(ExtensionContext context) {
        Injector injector = context.getStore(NAMESPACE).get(Injector.class, Injector.class);
        if (injector == null) {
            return;
        }
        try {
            ConfigurableAppContext appContext = context.getStore(NAMESPACE)
                    .get(ConfigurableAppContext.class, ConfigurableAppContext.class);
            if (appContext != null) {
                appContext.close();
            }
        } finally {
            Boolean applied = context.getStore(NAMESPACE)
                    .get(KEY_PROPERTIES_APPLIED, Boolean.class);
            if (Boolean.TRUE.equals(applied)) {
                TenonTestContext.clearProperties();
            }
        }
    }
}
