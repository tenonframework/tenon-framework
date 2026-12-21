package com.example.mvc;

import org.tenonframework.app.App;

/**
 * Application entry point. Running this class starts the Tenon web server with
 * the settings from {@code config.yml}.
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
