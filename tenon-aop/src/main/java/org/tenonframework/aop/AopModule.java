package org.tenonframework.aop;

import com.google.inject.AbstractModule;
import com.google.inject.matcher.AbstractMatcher;
import org.tenonframework.aop.advice.AnnotationAdviceInterceptor;
import org.tenonframework.aop.advice.AnnotationAdviceRegistry;
import org.tenonframework.aop.aspect.LoggingAdvice;
import org.tenonframework.aop.aspect.SecurityAdvice;
import org.tenonframework.aop.aspect.TransactionAdvice;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

/**
 * Guice module that installs annotation-driven method interception.
 *
 * <p>Interception is scoped to classes and methods carrying an annotation with a registered
 * advice, so ordinary component methods are not proxied.</p>
 *
 * @author Tang
 */
public final class AopModule extends AbstractModule {

    private final String[] basePackages;

    /**
     * Creates a new AopModule.
     * @param basePackages the component scan packages used to discover advice implementations
     */
    public AopModule(String[] basePackages) {
        this.basePackages = basePackages == null ? new String[0] : basePackages;
    }

    @Override
    protected void configure() {
        AnnotationAdviceRegistry.register(SecurityAdvice.INSTANCE);
        AnnotationAdviceRegistry.register(TransactionAdvice.INSTANCE);
        AnnotationAdviceRegistry.register(LoggingAdvice.INSTANCE);
        AnnotationAdviceRegistry.discoverFromPackages(basePackages);
        bindInterceptor(new AdvisedClassMatcher(), new AdvisedMethodMatcher(),
                new AnnotationAdviceInterceptor());
    }

    /**
     * Matches classes carrying an annotation with a registered advice.
     */
    private static final class AdvisedClassMatcher extends AbstractMatcher<Class<?>> {

        @Override
        public boolean matches(Class<?> type) {
            if (type == null || type.isInterface() || type.isEnum()
                    || Modifier.isAbstract(type.getModifiers())
                    || Modifier.isFinal(type.getModifiers())) {
                return false;
            }
            if (AnnotationAdviceRegistry.hasAdvice(type)) {
                return true;
            }
            for (Method method : type.getDeclaredMethods()) {
                if (AnnotationAdviceRegistry.hasAdvice(method, type)) {
                    return true;
                }
            }
            for (Method method : type.getMethods()) {
                if (AnnotationAdviceRegistry.hasAdvice(method, type)) {
                    return true;
                }
            }
            return false;
        }
    }

    /**
     * Matches methods carrying an annotation with a registered advice, or declared on an
     * advised class. Final, static and private methods are skipped because Guice cannot proxy them.
     */
    private static final class AdvisedMethodMatcher extends AbstractMatcher<Method> {

        @Override
        public boolean matches(Method method) {
            if (method == null) {
                return false;
            }
            int modifiers = method.getModifiers();
            if (Modifier.isStatic(modifiers) || Modifier.isFinal(modifiers)
                    || Modifier.isPrivate(modifiers)) {
                return false;
            }
            return AnnotationAdviceRegistry.hasAdvice(method, method.getDeclaringClass());
        }
    }
}
