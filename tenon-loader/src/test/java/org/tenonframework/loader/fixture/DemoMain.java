package org.tenonframework.loader.fixture;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;

/**
 * Application entry point used by launcher tests to verify argument forwarding,
 * context class loader setup and nested jar resource visibility.
 */
public final class DemoMain {

    private DemoMain() {
    }

    /**
     * Writes the observed startup state to the file named by the first argument.
     * @param args {@code [outputFile, ...extraArgs]}
     * @throws IOException if the output file cannot be written
     */
    public static void main(String[] args) throws IOException {
        ClassLoader context = Thread.currentThread().getContextClassLoader();
        List<String> services = new ArrayList<>();
        Enumeration<java.net.URL> urls = context.getResources("META-INF/services/com.example.DemoSpi");
        while (urls.hasMoreElements()) {
            services.add(urls.nextElement().toString());
        }
        String body = "args=" + String.join(",", args)
                + "\nresource=" + (context.getResource("demo.txt") != null)
                + "\nextra=" + (context.getResource("extra.txt") != null)
                + "\nservices=" + services.size()
                + "\nloader=" + context.getClass().getName();
        Files.writeString(Path.of(args[0]), body, StandardCharsets.UTF_8);
    }
}
