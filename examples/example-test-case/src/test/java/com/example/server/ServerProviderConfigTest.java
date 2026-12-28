package com.example.server;

import io.undertow.Undertow;
import org.apache.catalina.connector.Connector;
import org.apache.coyote.AbstractProtocol;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tenonframework.app.AppConfig;
import org.tenonframework.app.ConfigLoader;
import org.tenonframework.server.Server;
import org.tenonframework.server.ServerFactory;
import org.tenonframework.server.ServerOptions;
import org.tenonframework.server.config.TomcatConfig;
import org.tenonframework.server.config.UndertowConfig;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Verifies that {@code server.undertow} and {@code server.tomcat} settings reach the native
 * containers, and that multiple providers default to Undertow.
 *
 * @author Tang
 */
class ServerProviderConfigTest {

    @TempDir
    Path tempDir;

    @Test
    void undertowSettingsAreApplied() throws Exception {
        AppConfig config = loadConfig("""
                app:
                  name: undertow-config-test
                server:
                  undertow:
                    ioThreads: 3
                    worker-threads: 9
                    bufferSize: 32KB
                """);
        UndertowConfig undertowConfig = config.getServerConfig().getUndertow();
        assertEquals(3, undertowConfig.getIoThreads());
        assertEquals(9, undertowConfig.getWorkerThreads());
        assertEquals(32 * 1024, undertowConfig.getBufferSize());

        Server server = ServerFactory.create(ServerOptions.builder()
                .port(0).serverName("undertow").serverConfig(config.getServerConfig()).build());
        try {
            server.startAsync();
            Undertow undertow = (Undertow) field(server, "undertow");
            assertEquals(3, (int) field(undertow, "ioThreads"));
            assertEquals(9, (int) field(undertow, "workerThreads"));
            assertEquals(32 * 1024, (int) field(undertow, "bufferSize"));
        } finally {
            server.stop();
        }
    }

    @Test
    void tomcatSettingsAreApplied() throws Exception {
        AppConfig config = loadConfig("""
                app:
                  name: tomcat-config-test
                server:
                  tomcat:
                    max-threads: 37
                    minSpareThreads: 6
                    connectionTimeout: 15000
                    keep-alive-timeout: 25000
                    processorCache: 120
                """);
        TomcatConfig tomcatConfig = config.getServerConfig().getTomcat();
        assertEquals(37, tomcatConfig.getMaxThreads());
        assertEquals(6, tomcatConfig.getMinSpareThreads());
        assertEquals(15000, tomcatConfig.getConnectionTimeout());
        assertEquals(25000, tomcatConfig.getKeepAliveTimeout());
        assertEquals(120, tomcatConfig.getProcessorCache());

        Server server = ServerFactory.create(ServerOptions.builder()
                .port(0).serverName("tomcat").serverConfig(config.getServerConfig()).build());
        try {
            server.startAsync();
            Connector connector = (Connector) field(server, "connector");
            AbstractProtocol<?> protocol = (AbstractProtocol<?>) connector.getProtocolHandler();
            assertEquals(37, protocol.getMaxThreads());
            assertEquals(6, protocol.getMinSpareThreads());
            assertEquals(15000, protocol.getConnectionTimeout());
            assertEquals(25000, protocol.getKeepAliveTimeout());
            assertEquals(120, protocol.getProcessorCache());
        } finally {
            server.stop();
        }
    }

    @Test
    void unsetProviderSettingsFallBackToContainerDefaults() throws Exception {
        AppConfig config = loadConfig("""
                app:
                  name: fallback-test
                """);
        assertEquals(0, config.getServerConfig().getUndertow().getWorkerThreads());
        assertEquals(0, config.getServerConfig().getTomcat().getMaxThreads());

        Server undertow = ServerFactory.create(ServerOptions.builder()
                .port(0).serverName("undertow").serverConfig(config.getServerConfig()).build());
        try {
            undertow.startAsync();
            Undertow nativeServer = (Undertow) field(undertow, "undertow");
            assertEquals(UndertowConfig.defaultWorkerThreads(),
                    (int) field(nativeServer, "workerThreads"));
            assertEquals(UndertowConfig.DEFAULT_BUFFER_SIZE, (int) field(nativeServer, "bufferSize"));
        } finally {
            undertow.stop();
        }

        Server tomcat = ServerFactory.create(ServerOptions.builder()
                .port(0).serverName("tomcat").serverConfig(config.getServerConfig()).build());
        try {
            tomcat.startAsync();
            Connector connector = (Connector) field(tomcat, "connector");
            AbstractProtocol<?> protocol = (AbstractProtocol<?>) connector.getProtocolHandler();
            assertEquals(TomcatConfig.defaultMaxThreads(), protocol.getMaxThreads());
            assertEquals(4, protocol.getMinSpareThreads());
            assertEquals(TomcatConfig.DEFAULT_CONNECTION_TIMEOUT, protocol.getConnectionTimeout());
            assertEquals(TomcatConfig.DEFAULT_KEEP_ALIVE_TIMEOUT, protocol.getKeepAliveTimeout());
            assertEquals(TomcatConfig.DEFAULT_PROCESSOR_CACHE, protocol.getProcessorCache());
        } finally {
            tomcat.stop();
        }
    }

    @Test
    void multipleProvidersDefaultToUndertow() {
        assertEquals(2, ServerFactory.discover().size(),
                "both provider jars should be on the test classpath");
        Server server = ServerFactory.create(ServerOptions.builder().port(0).build());
        try {
            assertEquals("undertow", server.name());
            server.startAsync();
            assertEquals("undertow", server.name());
        } finally {
            server.stop();
        }
    }

    private AppConfig loadConfig(String yaml) throws Exception {
        Path file = tempDir.resolve("config.yml");
        Files.writeString(file, yaml);
        String previous = System.getProperty("config.path");
        System.setProperty("config.path", file.toString());
        try {
            return ConfigLoader.load();
        } finally {
            if (previous == null) {
                System.clearProperty("config.path");
            } else {
                System.setProperty("config.path", previous);
            }
        }
    }

    private static Object field(Object target, String name) throws Exception {
        Class<?> type = target.getClass();
        while (type != null) {
            try {
                Field declared = type.getDeclaredField(name);
                declared.setAccessible(true);
                return declared.get(target);
            } catch (NoSuchFieldException ignored) {
                type = type.getSuperclass();
            }
        }
        throw new NoSuchFieldException(name);
    }
}
