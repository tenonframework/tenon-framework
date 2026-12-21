package org.tenonframework.aop;

import com.google.inject.Module;
import org.tenonframework.ioc.bind.TenonModuleProvider;

/**
 * ServiceLoader entry point that installs Guice-based AOP for Tenon applications.
 *
 * @author Tang
 */
public final class AopModuleProvider implements TenonModuleProvider {

    @Override
    public Module getModule() {
        return new AopModule(new String[0]);
    }

    @Override
    public Module getModule(String[] basePackages) {
        return new AopModule(basePackages);
    }

    @Override
    public int order() {
        return 50;
    }
}
