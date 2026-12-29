package org.tenonframework.doc.swagger;

import com.google.inject.Module;
import org.tenonframework.ioc.bind.TenonModuleProvider;

/**
 * ServiceLoader entry point that activates OpenAPI 3.1 documentation generation when this
 * module is on the classpath.
 *
 * @author Tang
 */
public final class SwaggerModuleProvider implements TenonModuleProvider {

    @Override
    public Module getModule() {
        return new SwaggerModule(new String[0]);
    }

    @Override
    public Module getModule(String[] basePackages) {
        return new SwaggerModule(basePackages);
    }

    @Override
    public int order() {
        return 60;
    }
}
