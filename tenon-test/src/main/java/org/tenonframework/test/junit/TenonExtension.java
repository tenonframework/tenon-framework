package org.tenonframework.test.junit;

import com.google.inject.Guice;
import com.google.inject.Injector;
import com.google.inject.Module;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.TestInstancePostProcessor;
import org.tenonframework.ioc.bind.TenonModule;
import org.tenonframework.test.mark.TenonTest;
import org.tenonframework.test.mock.MockModule;

import java.lang.reflect.Field;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * JUnit 5 extension that starts an application context and injects test instances.
 *
 * @author Tang
 */
public final class TenonExtension implements BeforeAllCallback, TestInstancePostProcessor {

    private static final ExtensionContext.Namespace NAMESPACE =
            ExtensionContext.Namespace.create(TenonExtension.class);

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
        String[] packages = ann.basePackages();
        if (packages.length == 0) {
            packages = new String[]{testClass.getPackageName()};
        }
        Module real = new TenonModule(packages);
        Set<Class<?>> stubs = MockModule.collectStubTypes(testClass);
        Module effective = stubs.isEmpty() ? real : MockModule.overrideWith(real, stubs);
        Injector injector = Guice.createInjector(effective);
        context.getStore(NAMESPACE).put(Injector.class, injector);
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
}
