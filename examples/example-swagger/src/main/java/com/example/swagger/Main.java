package com.example.swagger;

import org.tenonframework.app.App;

/**
 * Application entry point. Running this class starts the Tenon HTTP server on the port
 * configured in {@code config.yml} and exposes an OpenAPI 3.1 document at {@code /v3/api-docs}.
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
