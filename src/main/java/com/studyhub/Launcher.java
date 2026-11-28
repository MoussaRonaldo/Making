package com.studyhub;

import javafx.application.Application;

/**
 * Plain main class so the shaded (fat) jar can start JavaFX without module-path configuration.
 */
public final class Launcher {
    private Launcher() {}

    public static void main(String[] args) {
        Application.launch(App.class, args);
    }
}
