package com.example.context;

import com.google.inject.Guice;
import com.google.inject.Injector;
import org.junit.jupiter.api.Test;
import org.tenonframework.context.AppContext;
import org.tenonframework.context.AppContextHolder;
import org.tenonframework.context.ConfigurableAppContext;
import org.tenonframework.context.DefaultAppContext;
import org.tenonframework.context.event.ApplicationEvent;
import org.tenonframework.ioc.bind.BeanFactory;
import org.tenonframework.ioc.bind.GuiceBeanFactory;
import org.tenonframework.ioc.bind.TenonModule;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Guards the read-only / configurable split of the application context contract and the
 * lifecycle guarantees of the default implementation.
 *
 * @author Tang
 */
class AppContextContractTest {

    @Test
    void appContextIsReadOnly() {
        assertThrows(NoSuchMethodException.class, () -> AppContext.class.getMethod("refresh"));
        assertThrows(NoSuchMethodException.class, () -> AppContext.class.getMethod("close"));
        assertThrows(NoSuchMethodException.class, () -> BeanFactory.class.getMethod("close"));
        assertFalse(AutoCloseable.class.isAssignableFrom(AppContext.class));
        assertFalse(ConfigurableAppContext.class.isAssignableFrom(AppContext.class));
    }

    @Test
    void configurableContextOwnsLifecycle() throws Exception {
        assertTrue(AppContext.class.isAssignableFrom(ConfigurableAppContext.class));
        assertTrue(AutoCloseable.class.isAssignableFrom(ConfigurableAppContext.class));
        assertEquals(void.class, ConfigurableAppContext.class.getMethod("refresh").getReturnType());
        assertEquals(void.class, ConfigurableAppContext.class.getMethod("close").getReturnType());
        assertTrue(ConfigurableAppContext.class.isAssignableFrom(DefaultAppContext.class));
    }

    @Test
    void readOnlyServicesRemainExposed() throws Exception {
        assertNotNull(AppContext.class.getMethod("getBean", Class.class));
        assertNotNull(AppContext.class.getMethod("getBeansOfType", Class.class));
        assertNotNull(AppContext.class.getMethod("getEnvironment"));
        assertNotNull(AppContext.class.getMethod("publishEvent", ApplicationEvent.class));
        assertNotNull(AppContext.class.getMethod("injectMembers", Object.class));
    }

    @Test
    void refreshIsIdempotentAndRejectedAfterClose() {
        Injector injector = Guice.createInjector(new TenonModule("com.example.context"));
        DefaultAppContext context = new DefaultAppContext(new GuiceBeanFactory(injector));

        assertDoesNotThrow(context::refresh);
        assertDoesNotThrow(context::refresh);
        assertTrue(AppContextHolder.isPresent());

        context.close();
        assertFalse(AppContextHolder.isPresent());
        assertThrows(IllegalStateException.class, context::refresh);
    }
}
