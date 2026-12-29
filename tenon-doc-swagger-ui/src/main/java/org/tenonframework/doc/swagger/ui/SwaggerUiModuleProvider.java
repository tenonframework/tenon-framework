package org.tenonframework.doc.swagger.ui;

import com.google.inject.Module;
import org.tenonframework.ioc.bind.TenonModuleProvider;

/**
 * ServiceLoader entry point that activates the embedded Swagger UI when this module is on the
 * classpath.
 *
 * @author Tang
 */
public final class SwaggerUiModuleProvider implements TenonModuleProvider {

    @Override
    public Module getModule() {
        return new SwaggerUiModule();
    }

    @Override
    public Module getModule(String[] basePackages) {
        return new SwaggerUiModule();
    }

    @Override
    public int order() {
        return 61;
    }
}
