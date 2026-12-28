package org.tenonframework.server.tomcat;

import jakarta.servlet.ServletContainerInitializer;
import org.apache.catalina.Context;
import org.apache.catalina.startup.Tomcat;
import org.tenonframework.server.ServerOptions;

/**
 * Lifecycle handle passed to optional {@code tomcat} {@link org.tenonframework.server.ServerExtension}s.
 *
 * <p>Extensions can register servlet container initializers before the embedded Tomcat starts
 * (for example {@code WsSci} for JSR-356) and configure the container after startup.</p>
 *
 * @author Tang
 */
public interface TomcatExtensionHandle {

    /** @return the embedded Tomcat instance */
    Tomcat tomcat();

    /** @return the root servlet context */
    Context context();

    /**
     * Registers a servlet container initializer on the root context.
     * @param initializer the initializer to add
     */
    void addServletContainerInitializer(ServletContainerInitializer initializer);

    /** @return the resolved server options */
    ServerOptions options();
}
