package com.example.bean;

import com.google.inject.ConfigurationException;
import com.google.inject.Inject;
import com.google.inject.Injector;
import com.google.inject.Key;
import com.google.inject.name.Names;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.tenonframework.app.AppConfig;
import org.tenonframework.ioc.bind.GuiceBeanFactory;
import org.tenonframework.test.junit.TenonExtension;
import org.tenonframework.test.mark.TenonTest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies {@code @Bean} factory methods and the four conditional annotations.
 *
 * @author Tang
 */
@TenonTest(basePackages = "com.example.bean", properties = "app.env=test")
@ExtendWith(TenonExtension.class)
class BeanFactoryTest {

    @Inject
    private Injector injector;

    @Inject
    private AppConfig config;

    @Inject
    private BeanConfig.MessageService messageService;

    @Inject
    private BeanConfig.ValueService valueService;

    @Inject
    private BeanConfig.ClockBean clockBean;

    @Inject
    private BeanConfig.EnabledService enabledService;

    @Inject
    private BeanConfig.PlaceholderService placeholderService;

    @Inject
    private BeanConfig.CompositeService compositeService;

    @Inject
    private BeanConfig.PropertyService propertyService;

    @Inject
    private BeanConfig.MissingPropertyService missingPropertyService;

    @Inject
    private BeanConfig.AbsentBeanDependentService absentBeanDependentService;

    @Inject
    private BeanConfig.NamedClockDependentService namedClockDependentService;

    @Inject
    private BeanConfig.ClockDependentService clockDependentService;

    @Inject
    private BeanConfig.NoClockService noClockService;

    @Inject
    private BeanConfig.ClassConditionalConfig.ClassConditionalBean classConditionalBean;

    @Test
    void beanMethodArgumentsAreInjected() {
        assertEquals("example-mvc", config.getName());
        assertEquals("example-mvc", messageService.name());
    }

    @Test
    void beanMethodValueParametersAreResolved() {
        assertEquals("example-mvc", valueService.name());
    }

    @Test
    void namedBeanSharesTheTypeBinding() {
        assertEquals("named", clockBean.id());
        Key<BeanConfig.ClockBean> key =
                Key.get(BeanConfig.ClockBean.class, Names.named("namedClock"));
        assertSame(clockBean, injector.getInstance(key));
    }

    @Test
    void beanFactoryIndexesBeanNames() {
        GuiceBeanFactory factory = new GuiceBeanFactory(injector);
        assertSame(clockBean, factory.getBean("namedClock"));
        assertTrue(factory.containsBean("namedClock"));
    }

    @Test
    void expressionUsesNestedConfigurationValue() {
        assertNotNull(enabledService);
    }

    @Test
    void expressionSkipsBeanWhenNotMatched() {
        assertBeanAbsent(BeanConfig.DisabledService.class, "disabledService");
    }

    @Test
    void expressionResolvesPlaceholders() {
        assertNotNull(placeholderService);
    }

    @Test
    void expressionSupportsNormalizedKeyAlias() {
        assertNotNull(compositeService);
    }

    @Test
    void conditionalOnPropertyMatchesHavingValue() {
        assertNotNull(propertyService);
    }

    @Test
    void conditionalOnPropertySkipsMismatch() {
        assertBeanAbsent(BeanConfig.ProdPropertyService.class, "prodPropertyService");
    }

    @Test
    void conditionalOnPropertySupportsMatchIfMissing() {
        assertNotNull(missingPropertyService);
    }

    @Test
    void conditionalOnPropertySkipsMissingProperty() {
        assertBeanAbsent(BeanConfig.StrictMissingPropertyService.class,
                "strictMissingPropertyService");
    }

    @Test
    void conditionalOnBeanMatchesBeanName() {
        assertNotNull(namedClockDependentService);
    }

    @Test
    void conditionalOnBeanMatchesBeanType() {
        assertNotNull(clockDependentService);
    }

    @Test
    void conditionalOnMissingBeanMatchesBeforeRegistration() {
        assertNotNull(noClockService);
    }

    @Test
    void conditionalOnMissingBeanSkipsAfterRegistration() {
        assertBeanAbsent(BeanConfig.ZzNoClockService.class, "zzNoClockService");
    }

    @Test
    void conditionalOnMissingBeanMatchesByName() {
        assertNotNull(absentBeanDependentService);
    }

    @Test
    void classLevelConditionMatches() {
        assertNotNull(classConditionalBean);
    }

    @Test
    void classLevelConditionSkips() {
        assertBeanAbsent(BeanConfig.SkippedClassConfig.SkippedClassBean.class, "skippedClassBean");
    }

    /**
     * Asserts that no named binding exists for the given bean.
     * @param type the bean type
     * @param name the bean name
     * @param <T> the bean type
     */
    private <T> void assertBeanAbsent(Class<T> type, String name) {
        assertThrows(ConfigurationException.class,
                () -> injector.getInstance(Key.get(type, Names.named(name))));
    }
}
