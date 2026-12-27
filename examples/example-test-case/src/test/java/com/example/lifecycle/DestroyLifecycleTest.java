package com.example.lifecycle;

import com.google.inject.Guice;
import com.google.inject.Injector;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tenonframework.context.DefaultAppContext;
import org.tenonframework.context.env.StandardEnvironment;
import org.tenonframework.context.event.ApplicationEventMulticaster;
import org.tenonframework.ioc.bind.GuiceBeanFactory;
import org.tenonframework.ioc.bind.TenonModule;
import org.tenonframework.server.Server;
import org.tenonframework.server.ServerFactory;
import org.tenonframework.server.ServerOptions;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Verifies that {@code @PreDestroy} lifecycle callbacks actually fire for both component beans and
 * {@code @Bean} factory-produced objects, that destroy registries are isolated per injector,
 * and that server shutdown closes the container.
 *
 * <p>Run with:</p>
 * <pre>
 * mvn -pl examples/example-test-case -am test -Dtest=DestroyLifecycleTest
 * </pre>
 *
 * @author Tang
 */
class DestroyLifecycleTest {

    @BeforeEach
    void reset() {
        LifecycleProbe.INIT_COUNT.set(0);
        LifecycleProbe.DESTROY_COUNT.set(0);
        LifecycleBeanProbe.INIT_COUNT.set(0);
        LifecycleBeanProbe.DESTROY_COUNT.set(0);
    }

    private GuiceBeanFactory newFactory() {
        Injector injector = Guice.createInjector(new TenonModule("com.example.lifecycle"));
        return new GuiceBeanFactory(injector);
    }

    @Test
    void destroyFiresForComponentBeanOnClose() {
        GuiceBeanFactory factory = newFactory();

        LifecycleProbe probe = factory.getBean(LifecycleProbe.class);
        assertEquals(1, LifecycleProbe.INIT_COUNT.get(), "@PostConstruct should fire on instantiation");
        assertEquals(0, LifecycleProbe.DESTROY_COUNT.get(), "@PreDestroy must not fire before close");

        factory.close();
        assertEquals(1, LifecycleProbe.DESTROY_COUNT.get(),
                "@PreDestroy should fire when beanFactory.close() is called");
    }

    @Test
    void destroyDoesNotFireBeforeClose() {
        GuiceBeanFactory factory = newFactory();
        factory.getBean(LifecycleProbe.class);

        assertEquals(0, LifecycleProbe.DESTROY_COUNT.get(),
                "@PreDestroy must not fire while the container is still running");
    }

    @Test
    void destroyFiresForFactoryBeanOnClose() {
        GuiceBeanFactory factory = newFactory();

        factory.getBean(LifecycleBeanProbe.class);
        assertEquals(1, LifecycleBeanProbe.INIT_COUNT.get(), "@PostConstruct should fire on instantiation");
        assertEquals(0, LifecycleBeanProbe.DESTROY_COUNT.get());

        factory.close();
        assertEquals(1, LifecycleBeanProbe.DESTROY_COUNT.get(),
                "@PreDestroy on a @Bean-produced object should fire on close");
    }

    @Test
    void destroyRegistriesAreIsolatedPerInjector() {
        GuiceBeanFactory first = newFactory();
        GuiceBeanFactory second = newFactory();

        first.getBean(LifecycleProbe.class);
        second.getBean(LifecycleProbe.class);

        first.close();
        assertEquals(1, LifecycleProbe.DESTROY_COUNT.get(),
                "closing one container must not trigger the other container's @PreDestroy");

        second.close();
        assertEquals(2, LifecycleProbe.DESTROY_COUNT.get(),
                "closing the second container triggers its own @PreDestroy");
    }

    @Test
    void closeIsIdempotent() {
        GuiceBeanFactory factory = newFactory();
        factory.getBean(LifecycleProbe.class);

        factory.close();
        factory.close();
        assertEquals(1, LifecycleProbe.DESTROY_COUNT.get(),
                "@PreDestroy must fire only once even when the container is closed twice");
    }

    @Test
    void serverStopClosesApplicationContext() {
        Injector injector = Guice.createInjector(new TenonModule("com.example.lifecycle"));
        DefaultAppContext context = new DefaultAppContext(
                new GuiceBeanFactory(injector), new StandardEnvironment(),
                new ApplicationEventMulticaster(), null);
        // Instantiate the bean so @PreDestroy is registered in this injector's registry.
        injector.getInstance(LifecycleProbe.class);

        Server server = ServerFactory.create(ServerOptions.builder()
                .port(0)
                .appContext(context)
                .serverName("undertow")
                .build());
        server.stop();
        assertEquals(1, LifecycleProbe.DESTROY_COUNT.get(),
                "Server.stop() must close the app context and fire @PreDestroy");

        server.stop();
        assertEquals(1, LifecycleProbe.DESTROY_COUNT.get(),
                "repeated stop() must not fire @PreDestroy twice");
    }
}
