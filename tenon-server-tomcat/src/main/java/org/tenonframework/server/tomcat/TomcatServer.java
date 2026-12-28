package org.tenonframework.server.tomcat;

import jakarta.servlet.ServletContainerInitializer;
import org.apache.catalina.connector.Connector;
import org.apache.catalina.Context;
import org.apache.catalina.LifecycleException;
import org.apache.catalina.Wrapper;
import org.apache.catalina.startup.Tomcat;
import org.apache.coyote.AbstractProtocol;
import org.apache.coyote.ProtocolHandler;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.server.AbstractServer;
import org.tenonframework.server.ServerExtension;
import org.tenonframework.server.ServerOptions;
import org.tenonframework.server.config.TomcatConfig;

import java.io.IOException;
import java.nio.file.Files;
import java.util.List;

/**
 * Embedded Tomcat 11 provider for the Tenon server SPI.
 *
 * <p>Requests execute directly on Tomcat's servlet worker threads; connection limits, accept
 * backlog and timeouts are managed by the connector. Optional features such as WebSocket
 * are attached through {@link ServerExtension} instances discovered on the classpath.</p>
 *
 * @author Tang
 */
public final class TomcatServer extends AbstractServer {

    private static final Log LOG = LogFactory.getLog(TomcatServer.class);

    private volatile Tomcat tomcat;
    private volatile Connector connector;
    private volatile ExtensionHandle extensionHandle;

    /**
     * Creates a Tomcat server from resolved provider options.
     * @param options the server options
     */
    public TomcatServer(ServerOptions options) {
        super(options);
    }

    @Override
    public String name() {
        return "tomcat";
    }

    @Override
    public int boundPort() {
        Connector current = connector;
        if (current != null && current.getLocalPort() > 0) {
            return current.getLocalPort();
        }
        return options.port();
    }

    @Override
    protected void doStart() {
        String baseDir;
        try {
            baseDir = Files.createTempDirectory("tenon-tomcat-").toAbsolutePath().toString();
        } catch (IOException e) {
            throw new IllegalStateException("Cannot create Tomcat base directory", e);
        }
        Tomcat instance = new Tomcat();
        instance.setBaseDir(baseDir);
        instance.setPort(options.port());
        Connector current = instance.getConnector();
        ProtocolHandler protocolHandler = current.getProtocolHandler();
        if (protocolHandler instanceof AbstractProtocol<?> protocol) {
            TomcatConfig config = serverConfig.getTomcat();
            int maxThreads = config.getMaxThreads() > 0
                    ? config.getMaxThreads() : TomcatConfig.defaultMaxThreads();
            int minSpareThreads = config.getMinSpareThreads() > 0
                    ? config.getMinSpareThreads() : Math.min(4, Math.max(2, maxThreads));
            int connectionTimeout = config.getConnectionTimeout() > 0
                    ? config.getConnectionTimeout() : TomcatConfig.DEFAULT_CONNECTION_TIMEOUT;
            int keepAliveTimeout = config.getKeepAliveTimeout() > 0
                    ? config.getKeepAliveTimeout() : TomcatConfig.DEFAULT_KEEP_ALIVE_TIMEOUT;
            int processorCache = config.getProcessorCache() > 0
                    ? config.getProcessorCache() : TomcatConfig.DEFAULT_PROCESSOR_CACHE;
            protocol.setMaxThreads(maxThreads);
            protocol.setMinSpareThreads(minSpareThreads);
            protocol.setConnectionTimeout(connectionTimeout);
            protocol.setKeepAliveTimeout(keepAliveTimeout);
            protocol.setProcessorCache(processorCache);
            LOG.info("Tomcat settings: maxThreads=" + maxThreads + ", minSpareThreads="
                    + minSpareThreads + ", connectionTimeout=" + connectionTimeout
                    + ", keepAliveTimeout=" + keepAliveTimeout + ", processorCache=" + processorCache);
        }
        Context context = instance.addContext("", baseDir);
        ExtensionHandle handle = new ExtensionHandle(instance, context, options);
        extensionHandle = handle;
        List<ServerExtension<TomcatExtensionHandle>> active = extensions();
        for (ServerExtension<TomcatExtensionHandle> extension : active) {
            extension.beforeStart(handle, options);
        }
        int maxRequestSize = (int) Math.min(multipartConfig.getMaxRequestSize(), Integer.MAX_VALUE);
        Wrapper servlet = Tomcat.addServlet(context, "tenon",
                new TenonServlet(dispatcher, maxRequestSize));
        servlet.setLoadOnStartup(1);
        context.addServletMappingDecoded("/*", "tenon");
        try {
            instance.start();
        } catch (LifecycleException e) {
            throw new IllegalStateException("Failed to start embedded Tomcat", e);
        }
        for (ServerExtension<TomcatExtensionHandle> extension : active) {
            extension.afterStart(handle, options);
        }
        connector = current;
        tomcat = instance;
    }

    @Override
    protected void doStop() {
        ExtensionHandle handle = extensionHandle;
        extensionHandle = null;
        List<ServerExtension<TomcatExtensionHandle>> active = extensions();
        if (handle != null) {
            for (ServerExtension<TomcatExtensionHandle> extension : active) {
                extension.beforeStop(handle, options);
            }
        }
        Tomcat instance = tomcat;
        if (instance != null) {
            tomcat = null;
            connector = null;
            try {
                instance.stop();
                instance.destroy();
            } catch (LifecycleException e) {
                throw new IllegalStateException("Failed to stop embedded Tomcat", e);
            }
        }
        if (handle != null) {
            for (ServerExtension<TomcatExtensionHandle> extension : active) {
                extension.afterStop(handle, options);
            }
        }
    }

    private static final class ExtensionHandle implements TomcatExtensionHandle {

        private final Tomcat tomcat;
        private final Context context;
        private final ServerOptions options;

        private ExtensionHandle(Tomcat tomcat, Context context, ServerOptions options) {
            this.tomcat = tomcat;
            this.context = context;
            this.options = options;
        }

        @Override
        public Tomcat tomcat() {
            return tomcat;
        }

        @Override
        public Context context() {
            return context;
        }

        @Override
        public void addServletContainerInitializer(ServletContainerInitializer initializer) {
            context.addServletContainerInitializer(initializer, null);
        }

        @Override
        public ServerOptions options() {
            return options;
        }
    }
}
