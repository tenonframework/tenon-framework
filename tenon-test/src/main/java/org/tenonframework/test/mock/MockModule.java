package org.tenonframework.test.mock;

import com.google.inject.AbstractModule;
import com.google.inject.Module;
import com.google.inject.util.Modules;
import org.mockito.Mockito;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Utility for overriding real Guice bindings with Mockito mocks declared by {@code @Stub}.
 *
 * @author Tang
 */
public final class MockModule {

    /**
     * Creates a new MockModule.
     */
    private MockModule() {
    }

    /**
     * Returns a module that overrides real bindings with Mockito mocks.
     * @param realModule the realModule
     * @param mockTypes the mockTypes
     * @return the result
     */
    public static Module overrideWith(Module realModule, Set<Class<?>> mockTypes) {
        Module mocks = new AbstractModule() {
            /**
             * Configures Guice bindings for the test module.
             */
            @Override
            protected void configure() {
                for (Class<?> type : mockTypes) {
                    bindMock(type);
                }
            }

            /**
             * Binds a single mock with a captured generic type.
             * @param type the type
             * @param <T> the captured type
             */
            private <T> void bindMock(Class<T> type) {
                bind(type).toInstance(Mockito.mock(type));
            }
        };
        return com.google.inject.util.Modules.override(realModule).with(mocks);
    }

    /**
     * Collects types declared by {@code @Stub} on a test class.
     * @param testClass the testClass
     * @return the result
     */
    public static Set<Class<?>> collectStubTypes(Class<?> testClass) {
        Set<Class<?>> types = new LinkedHashSet<>();
        for (java.lang.reflect.Field field : testClass.getDeclaredFields()) {
            if (field.isAnnotationPresent(org.tenonframework.test.mark.Stub.class)) {
                types.add(field.getType());
            }
        }
        return types;
    }
}
