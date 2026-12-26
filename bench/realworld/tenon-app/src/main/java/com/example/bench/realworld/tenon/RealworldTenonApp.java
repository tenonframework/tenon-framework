package com.example.bench.realworld.tenon;

import org.tenonframework.app.App;

/**
 * Entry point for the Tenon real-world benchmark application.
 *
 * @author Tang
 */
public final class RealworldTenonApp {

    private RealworldTenonApp() {
    }

    /**
     * Boots Tenon from {@code config.yml}.
     * @param args command-line arguments
     */
    public static void main(String[] args) {
        try {
            DbSeed.init();
        } catch (Exception e) {
            throw new IllegalStateException("Cannot initialize benchmark database", e);
        }
        App.start(RealworldTenonApp.class, args);
    }
}
