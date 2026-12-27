package org.tenonframework.server.tomcat;

import org.apache.catalina.connector.Connector;
import org.apache.catalina.Context;
import org.apache.catalina.LifecycleException;
import org.apache.catalina.Wrapper;
import org.apache.catalina.startup.Tomcat;
import org.apache.coyote.AbstractProtocol;
import org.apache.coyote.ProtocolHandler;
import org.tenonframework.server.AbstractServer;
import org.tenonframework.server.ServerOptions;

import java.io.IOException;
import java.nio.file.Files;

/**
 * Embedded Tomcat 11 provider for the Tenon server SPI.
 *
 * <p>Requests execute directly on Tomcat's servlet worker threads; connection limits, accept
 * backlog and timeouts are managed by the connector.</p>
 *
 * @author Tang
 */
public final class TomcatServer extends AbstractServer {

    private volatile Tomcat tomcat;
    private volatile Connector connector;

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
            protocol.setMaxThreads(Math.max(4, workerThreads));
            protocol.setMinSpareThreads(Math.min(4, Math.max(2, workerThreads)));
            protocol.setConnectionTimeout(20000);
            protocol.setKeepAliveTimeout(30000);
            protocol.setProcessorCache(500);
        }
        Context context = instance.addContext("", baseDir);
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
        connector = current;
        tomcat = instance;
    }

    @Override
    protected void doStop() {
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
    }
}
