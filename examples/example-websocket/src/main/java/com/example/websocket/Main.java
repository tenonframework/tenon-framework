package com.example.websocket;

import org.tenonframework.app.App;

/**
 * Application entry point. Running this class starts the Tenon web server on the port
 * configured in {@code config.yml}; WebSocket endpoints and MVC routes share that port.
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
