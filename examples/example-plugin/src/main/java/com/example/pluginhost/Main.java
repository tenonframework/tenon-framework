package com.example.pluginhost;

import org.tenonframework.app.App;

/**
 * Application entry point for the runtime plugin example.
 *
 * <p>{@link App} reads the top-level {@code plugin} section of {@code config.yml}, creates the
 * {@code PluginManager} and binds it into Guice, so {@code PluginController} can inject it.</p>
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
