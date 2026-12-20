package org.tenonframework.aop.aspect;

import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.tenonframework.context.AppContextHolder;
import org.tenonframework.aop.mark.Wirable;

/**
 * Bridge aspect that injects dependencies into {@code @Wirable} objects created by AspectJ.
 *
 * @author Tang
 */
@Aspect
public class TenonBeanConfigurerAspect {

    /**
     * Pointcut matching construction of {@code @Wirable} objects.
     */
    @Pointcut("initialization(org.tenonframework.aop.mark.Wirable+.new(..))")
    public void wirableConstruction() {
    }

    /**
     * Injects dependencies into a {@code @Wirable} bean after construction.
     * @param bean the bean
     */
    public void configureBean(Object bean) {
        if (bean.getClass().isAnnotationPresent(Wirable.class)) {
            AppContextHolder.get().injectMembers(bean);
        }
    }
}
