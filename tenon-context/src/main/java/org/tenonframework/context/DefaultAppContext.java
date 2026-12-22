package org.tenonframework.context;

import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.ioc.bind.BeanFactory;
import org.tenonframework.ioc.bind.GuiceBeanFactory;
import org.tenonframework.context.env.Environment;
import org.tenonframework.context.env.StandardEnvironment;
import org.tenonframework.context.event.ApplicationEvent;
import org.tenonframework.context.event.ApplicationEventMulticaster;
import org.tenonframework.context.event.ApplicationListener;
import org.tenonframework.context.event.ContextRefreshedEvent;
import org.tenonframework.context.message.MessageSource;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Default AppContext implementation backed by a Guice BeanFactory.
 *
 * @author Tang
 */
public class DefaultAppContext implements ConfigurableAppContext {

    private static final Log LOG = LogFactory.getLog(DefaultAppContext.class);

    private final GuiceBeanFactory beanFactory;
    private final ApplicationEventMulticaster multicaster;
    private final StandardEnvironment environment;
    private final MessageSource messageSource;
    private final AtomicBoolean refreshed = new AtomicBoolean();
    private final AtomicBoolean closed = new AtomicBoolean();

    /**
     * Creates a new DefaultAppContext.
     * @param beanFactory the beanFactory
     */
    public DefaultAppContext(GuiceBeanFactory beanFactory) {
        this(beanFactory, new StandardEnvironment(), new ApplicationEventMulticaster(), null);
    }

    /**
     * Creates a new DefaultAppContext.
     * @param beanFactory the beanFactory
     * @param environment the environment
     * @param multicaster the multicaster
     * @param messageSource the messageSource
     */
    public DefaultAppContext(GuiceBeanFactory beanFactory,
                             StandardEnvironment environment,
                             ApplicationEventMulticaster multicaster,
                             MessageSource messageSource) {
        this.beanFactory = beanFactory;
        this.environment = environment;
        this.multicaster = multicaster;
        this.messageSource = messageSource;
    }

    /**
     * Completes initialization and publishes a refreshed event. Called once by the bootstrap
     * layer; repeated calls are ignored and refreshing a closed context is rejected.
     */
    @Override
    public void refresh() {
        if (closed.get()) {
            throw new IllegalStateException("AppContext has been closed");
        }
        if (!refreshed.compareAndSet(false, true)) {
            return;
        }
        // Register all event listeners from the container with the multicaster.
        List<ApplicationListener> listeners = beanFactory.getBeansOfType(ApplicationListener.class);
        for (ApplicationListener listener : listeners) {
            multicaster.addListener(listener);
        }
        AppContextHolder.set(this);
        publishEvent(new ContextRefreshedEvent(this));
        LOG.info("Tenon AppContext refreshed with " + listeners.size() + " listeners");
    }

    /**
     * Returns the current environment.
     * @return the result
     */
    @Override
    public Environment getEnvironment() {
        return environment;
    }

    /**
     * Publishes an application event to all registered listeners.
     * @param event the event
     */
    @Override
    public void publishEvent(ApplicationEvent event) {
        multicaster.multicastEvent(event);
    }

    /**
     * Injects dependencies into an existing object instance.
     * @param instance the instance
     */
    @Override
    public void injectMembers(Object instance) {
        beanFactory.getInjector().injectMembers(instance);
    }

    /**
     * Returns a bean from the container.
     * @param type the type
     * @return the result
     */
    @Override
    public <T> T getBean(Class<T> type) {
        return beanFactory.getBean(type);
    }

    /**
     * Returns a bean from the container.
     * @param name the name
     * @return the result
     */
    @Override
    public Object getBean(String name) {
        return beanFactory.getBean(name);
    }

    /**
     * Returns all beans assignable to the given type.
     * @param type the type
     * @return the result
     */
    @Override
    public <T> List<T> getBeansOfType(Class<T> type) {
        return beanFactory.getBeansOfType(type);
    }

    /**
     * Checks whether a bean with the given name is registered.
     * @param name the name
     * @return the result
     */
    @Override
    public boolean containsBean(String name) {
        return beanFactory.containsBean(name);
    }

    /**
     * Resolves a localized message for the given code and arguments.
     * @param code the code
     * @param args the args
     * @param locale the locale
     * @return the result
     */
    @Override
    public String getMessage(String code, Object[] args, Locale locale) {
        if (messageSource == null) {
            return code;
        }
        return messageSource.getMessage(code, args, locale);
    }

    /**
     * Resolves a localized message for the given code and arguments.
     * @param code the code
     * @param args the args
     * @param defaultMessage the defaultMessage
     * @param locale the locale
     * @return the result
     */
    @Override
    public String getMessage(String code, Object[] args, String defaultMessage, Locale locale) {
        if (messageSource == null) {
            return defaultMessage;
        }
        return messageSource.getMessage(code, args, defaultMessage, locale);
    }

    /**
     * Releases resources held by this instance as the final step of graceful shutdown.
     */
    @Override
    public void close() {
        if (!closed.compareAndSet(false, true)) {
            return;
        }
        beanFactory.close();
        AppContextHolder.clear();
        LOG.info("Tenon AppContext closed");
    }
}
