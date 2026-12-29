package com.example.mavenplugin;

import org.tenonframework.app.App;

/**
 * Application entry point used to demonstrate {@code tenon-maven-plugin} packaging.
 *
 * <p>Running this class from an IDE starts the HTTP server on the port configured in
 * {@code config.yml}; running the packaged executable jar starts the same application through
 * {@code tenon-loader}. Use {@code GET /api/build-info} to inspect which layout is active.</p>
 *
 * @author Tang
 */
public class Main {

    /**
     * Boots the application, using this class's package as the component scan root.
     * @param args the command-line arguments
     */
    public static void main(String[] args) {
        App.start(Main.class, args);
    }
}
