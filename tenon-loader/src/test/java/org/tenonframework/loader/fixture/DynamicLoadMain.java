package org.tenonframework.loader.fixture;

import org.tenonframework.loader.TenonLauncher;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Application entry point used to verify runtime library loading through {@link TenonLauncher}.
 */
public final class DynamicLoadMain {

    private DynamicLoadMain() {
    }

    /**
     * Adds the jar passed as the second argument to the context class loader and writes the
     * observed results to the file named by the first argument.
     * @param args {@code [outputFile, libraryJar]}
     * @throws Exception if the library cannot be loaded or the output cannot be written
     */
    public static void main(String[] args) throws Exception {
        ClassLoader context = Thread.currentThread().getContextClassLoader();
        boolean loaded = TenonLauncher.loadLibrary(Path.of(args[1]));
        boolean duplicate = TenonLauncher.loadLibrary(Path.of(args[1]));
        boolean resource = context.getResource("late.txt") != null;
        String body = "loaded=" + loaded
                + "\nduplicate=" + duplicate
                + "\nresource=" + resource;
        Files.writeString(Path.of(args[0]), body, StandardCharsets.UTF_8);
    }
}
