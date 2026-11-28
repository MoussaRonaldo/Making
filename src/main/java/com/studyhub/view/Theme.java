package com.studyhub.view;

import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Window;

import java.util.Objects;

/** Global light/dark theme state. Every scene and dialog gets the same stylesheet + "dark" class. */
public final class Theme {
    private Theme() {}

    public static final String STYLESHEET = Objects.requireNonNull(
            Theme.class.getResource("/com/studyhub/css/app.css"), "app.css missing").toExternalForm();

    private static boolean dark;

    public static boolean isDark() { return dark; }

    public static void setDark(boolean value) {
        dark = value;
        for (Window w : Window.getWindows()) {
            Scene s = w.getScene();
            if (s != null && s.getRoot() != null) apply(s.getRoot());
        }
    }

    public static void apply(Parent root) {
        if (!root.getStylesheets().contains(STYLESHEET)) root.getStylesheets().add(STYLESHEET);
        root.getStyleClass().remove("dark");
        if (dark) root.getStyleClass().add("dark");
    }
}
