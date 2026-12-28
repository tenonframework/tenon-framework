package org.tenonframework.test.http;

import org.tenonframework.app.AppConfig;
import org.tenonframework.app.ConfigLoader;
import org.tenonframework.context.AppContext;
import org.tenonframework.context.ConfigurableAppContext;
import org.tenonframework.ioc.bind.ClassPathScanner;
import org.tenonframework.test.context.TenonTestContext;
import org.tenonframework.server.Server;
import org.tenonframework.server.ServerFactory;
import org.tenonframework.server.ServerOptions;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.lang.annotation.Annotation;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Starts a real Tenon HTTP server on a random port for controller tests.
 *
 * @author Tang
 */
public final class TenonHttpServer implements AutoCloseable {

    private final ConfigurableAppContext appContext;
    private final Server server;
    private final HttpClient client;
    private final boolean propertiesApplied;

    private TenonHttpServer(ConfigurableAppContext appContext, Server server,
                            boolean propertiesApplied) {
        this.appContext = appContext;
        this.server = server;
        this.propertiesApplied = propertiesApplied;
        this.client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    /**
     * Starts a server for the given test class. {@code @Stub} fields are applied to the context.
     * @param testClass the test class
     * @param packages optional component scan packages
     * @return the running test server
     */
    public static TenonHttpServer start(Class<?> testClass, String... packages) {
        return startInternal(testClass, null, packages);
    }

    /**
     * Starts a server using a programmatically selected provider, overriding the default
     * provider selection without changing configuration files.
     * @param testClass the test class
     * @param provider the provider name, for example {@code undertow} or {@code tomcat}
     * @param packages optional component scan packages
     * @return the running test server
     */
    public static TenonHttpServer startWithProvider(Class<?> testClass, String provider,
                                                    String... packages) {
        return startInternal(testClass, provider, packages);
    }

    private static TenonHttpServer startInternal(Class<?> testClass, String provider,
                                                 String... packages) {
        boolean applied = TenonTestContext.applyProperties(testClass);
        try {
            ConfigurableAppContext context = TenonTestContext.create(testClass, packages);
            AppConfig config = ConfigLoader.load();
            ServerOptions.Builder options = ServerOptions.builder()
                    .port(0)
                    .appContext(context)
                    .webConfig(config.getWeb())
                    .serverConfig(config.getServerConfig())
                    .websocketEndpoints(scanWebSocketEndpoints(packages));
            if (provider != null) {
                options.serverName(provider);
            }
            Server server = ServerFactory.create(options.build());
            server.startAsync();
            return new TenonHttpServer(context, server, applied);
        } catch (RuntimeException e) {
            if (applied) {
                TenonTestContext.clearProperties();
            }
            throw e;
        }
    }

    private static List<Class<?>> scanWebSocketEndpoints(String... packages) {
        List<Class<?>> endpoints = new ArrayList<>();
        for (Class<?> clazz : new ClassPathScanner().scanClasses(packages)) {
            for (Annotation annotation : clazz.getAnnotations()) {
                if ("jakarta.websocket.server.ServerEndpoint".equals(
                        annotation.annotationType().getName())) {
                    endpoints.add(clazz);
                    break;
                }
            }
        }
        return endpoints;
    }

    /**
     * Returns the base URI of the running server.
     * @return the base URI
     */
    public String baseUri() {
        return "http://127.0.0.1:" + server.boundPort();
    }

    /**
     * Returns the full URL for the given path.
     * @param path the path, with or without a leading slash
     * @return the full URL
     */
    public String url(String path) {
        String normalized = path.startsWith("/") ? path : "/" + path;
        return baseUri() + normalized;
    }

    /**
     * Sends a GET request.
     * @param path the path
     * @return the response
     * @throws Exception when the request fails
     */
    public HttpResponse<String> get(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url(path)))
                .timeout(Duration.ofSeconds(10))
                .GET()
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    /**
     * Sends a GET request with custom headers.
     * @param path the path
     * @param headers the headers
     * @return the response
     * @throws Exception when the request fails
     */
    public HttpResponse<String> get(String path, Map<String, String> headers) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(url(path)))
                .timeout(Duration.ofSeconds(10));
        if (headers != null) {
            headers.forEach(builder::header);
        }
        return client.send(builder.GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    /**
     * Sends a JSON POST request.
     * @param path the path
     * @param json the JSON body
     * @return the response
     * @throws Exception when the request fails
     */
    public HttpResponse<String> postJson(String path, String json) throws Exception {
        return post(path, json, "application/json");
    }

    /**
     * Sends a POST request with the given body and content type.
     * @param path the path
     * @param body the request body
     * @param contentType the content type
     * @return the response
     * @throws Exception when the request fails
     */
    public HttpResponse<String> post(String path, String body, String contentType) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url(path)))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", contentType)
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    /**
     * Sends a POST request with an empty body.
     * @param path the path
     * @return the response
     * @throws Exception when the request fails
     */
    public HttpResponse<String> post(String path) throws Exception {
        return post(path, "", "text/plain");
    }

    /**
     * Returns the read-only application context used by the test server.
     * @return the context
     */
    public AppContext appContext() {
        return appContext;
    }

    /**
     * Returns the underlying server. Useful for tests that need to trigger a graceful shutdown
     * directly and observe in-flight request draining.
     * @return the server
     */
    public Server server() {
        return server;
    }

    /**
     * Stops the HTTP server and closes the application context.
     */
    @Override
    public void close() {
        try {
            server.stop();
            appContext.close();
        } finally {
            if (propertiesApplied) {
                TenonTestContext.clearProperties();
            }
        }
    }
}
