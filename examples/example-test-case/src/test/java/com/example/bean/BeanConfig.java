package com.example.bean;

import org.tenonframework.app.AppConfig;
import org.tenonframework.ioc.mark.Bean;
import org.tenonframework.ioc.mark.ConditionalOnBean;
import org.tenonframework.ioc.mark.ConditionalOnExpression;
import org.tenonframework.ioc.mark.ConditionalOnMissingBean;
import org.tenonframework.ioc.mark.ConditionalOnProperty;
import org.tenonframework.ioc.mark.Config;
import org.tenonframework.ioc.mark.Value;

/**
 * Test configuration that exercises {@code @Bean} factory methods and all condition annotations.
 *
 * @author Tang
 */
@Config
public class BeanConfig {

    /**
     * Creates a bean whose method argument is injected from Guice.
     * @param config the application configuration
     * @return the bean
     */
    @Bean
    public MessageService messageService(AppConfig config) {
        return new MessageService(config.getName());
    }

    /**
     * Creates a bean whose argument is resolved from a {@code @Value} placeholder.
     * @param name the configured name
     * @return the bean
     */
    @Bean
    public ValueService valueService(@Value("${app.name}") String name) {
        return new ValueService(name);
    }

    /**
     * Creates a named bean.
     * @return the bean
     */
    @Bean("namedClock")
    public ClockBean namedClock() {
        return new ClockBean("named");
    }

    /**
     * Creates a bean when the ClockBean has not been registered yet.
     * Factory methods are registered in a stable alphabetical order, so this method runs first.
     * @return the bean
     */
    @Bean
    @ConditionalOnMissingBean(ClockBean.class)
    public NoClockService aaNoClockService() {
        return new NoClockService();
    }

    /**
     * Creates a bean when a missing bean name is absent.
     * @return the bean
     */
    @Bean
    @ConditionalOnMissingBean(name = "absentBean")
    public AbsentBeanDependentService absentBeanDependentService() {
        return new AbsentBeanDependentService();
    }

    /**
     * Creates a bean only when the nested configuration value matches.
     * @return the bean
     */
    @Bean
    @ConditionalOnExpression("app.env == 'test'")
    public EnabledService enabledService() {
        return new EnabledService();
    }

    /**
     * This bean is skipped in this test because the environment is not production.
     * @return the bean
     */
    @Bean
    @ConditionalOnExpression("app.env == 'prod'")
    public DisabledService disabledService() {
        return new DisabledService();
    }

    /**
     * Creates a bean whose condition contains a resolved placeholder.
     * @return the bean
     */
    @Bean
    @ConditionalOnExpression("'${app.env}' == 'test'")
    public PlaceholderService placeholderService() {
        return new PlaceholderService();
    }

    /**
     * Creates a bean whose condition uses a normalized key alias.
     * @return the bean
     */
    @Bean
    @ConditionalOnExpression("app_port == 8080")
    public CompositeService compositeService() {
        return new CompositeService();
    }

    /**
     * Creates a bean when the configured environment has the expected value.
     * @return the bean
     */
    @Bean
    @ConditionalOnProperty(name = "app.env", havingValue = "test")
    public PropertyService propertyService() {
        return new PropertyService();
    }

    /**
     * Skipped because the configured environment is not production.
     * @return the bean
     */
    @Bean
    @ConditionalOnProperty(name = "app.env", havingValue = "prod")
    public ProdPropertyService prodPropertyService() {
        return new ProdPropertyService();
    }

    /**
     * Creates a bean when an optional property is absent.
     * @return the bean
     */
    @Bean
    @ConditionalOnProperty(name = "app.optional", matchIfMissing = true)
    public MissingPropertyService missingPropertyService() {
        return new MissingPropertyService();
    }

    /**
     * Skipped because the property is absent and matchIfMissing is false.
     * @return the bean
     */
    @Bean
    @ConditionalOnProperty("app.optional")
    public StrictMissingPropertyService strictMissingPropertyService() {
        return new StrictMissingPropertyService();
    }

    /**
     * Creates a bean when the named ClockBean has been registered.
     * @return the bean
     */
    @Bean
    @ConditionalOnBean(name = "namedClock")
    public NamedClockDependentService namedClockDependentService() {
        return new NamedClockDependentService();
    }

    /**
     * Creates a bean when a ClockBean type has been registered.
     * @return the bean
     */
    @Bean
    @ConditionalOnBean(ClockBean.class)
    public ClockDependentService zzClockDependentService() {
        return new ClockDependentService();
    }

    /**
     * Skipped because a ClockBean type has already been registered.
     * @return the bean
     */
    @Bean
    @ConditionalOnMissingBean(ClockBean.class)
    public ZzNoClockService zzNoClockService() {
        return new ZzNoClockService();
    }

    /**
     * Simple bean carrying the application name.
     */
    public static final class MessageService {
        private final String name;

        /**
         * Creates a new MessageService.
         * @param name the name
         */
        public MessageService(String name) {
            this.name = name;
        }

        /**
         * Returns the name.
         * @return the result
         */
        public String name() {
            return name;
        }
    }

    /**
     * Simple bean created from a {@code @Value} parameter.
     */
    public static final class ValueService {
        private final String name;

        /**
         * Creates a new ValueService.
         * @param name the name
         */
        public ValueService(String name) {
            this.name = name;
        }

        /**
         * Returns the name.
         * @return the result
         */
        public String name() {
            return name;
        }
    }

    /**
     * Simple named bean.
     */
    public static final class ClockBean {
        private final String id;

        /**
         * Creates a new ClockBean.
         * @param id the id
         */
        public ClockBean(String id) {
            this.id = id;
        }

        /**
         * Returns the id.
         * @return the result
         */
        public String id() {
            return id;
        }
    }

    /** Bean created when the expression condition matches. */
    public static final class EnabledService {
    }

    /** Bean skipped when the expression condition does not match. */
    public static final class DisabledService {
    }

    /** Bean created through a placeholder expression. */
    public static final class PlaceholderService {
    }

    /** Bean created through a normalized alias expression. */
    public static final class CompositeService {
    }

    /** Bean created through a property condition. */
    public static final class PropertyService {
    }

    /** Bean skipped because the property value differs. */
    public static final class ProdPropertyService {
    }

    /** Bean created because the property is missing and matchIfMissing is true. */
    public static final class MissingPropertyService {
    }

    /** Bean skipped because the property is missing. */
    public static final class StrictMissingPropertyService {
    }

    /** Bean created when a ClockBean name is already registered. */
    public static final class NamedClockDependentService {
    }

    /** Bean created when a ClockBean type is already registered. */
    public static final class ClockDependentService {
    }

    /** Bean created before the ClockBean is registered. */
    public static final class NoClockService {
    }

    /** Bean skipped because a ClockBean type is already registered. */
    public static final class ZzNoClockService {
    }

    /** Bean created because the requested bean name is absent. */
    public static final class AbsentBeanDependentService {
    }

    /**
     * Configuration guarded by a class-level property condition.
     */
    @Config
    @ConditionalOnProperty(name = "app.env", havingValue = "test")
    public static final class ClassConditionalConfig {

        /**
         * Creates a bean only when the class-level condition matches.
         * @return the bean
         */
        @Bean
        public ClassConditionalBean classConditionalBean() {
            return new ClassConditionalBean();
        }

        /** Bean created from a conditionally enabled configuration class. */
        public static final class ClassConditionalBean {
        }
    }

    /**
     * Configuration skipped by a class-level expression condition.
     */
    @Config
    @ConditionalOnExpression("app.env == 'prod'")
    public static final class SkippedClassConfig {

        /**
         * Creates a bean only when the class-level condition matches.
         * @return the bean
         */
        @Bean
        public SkippedClassBean skippedClassBean() {
            return new SkippedClassBean();
        }

        /** Bean skipped because its configuration class condition does not match. */
        public static final class SkippedClassBean {
        }
    }
}
