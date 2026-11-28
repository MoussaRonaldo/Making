package com.studyhub.view.dialogs;

import com.studyhub.view.Theme;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.util.Optional;

/** Themed standard dialogs. */
public final class Dialogs {
    private Dialogs() {}

    public static void style(Dialog<?> d, Window owner) {
        if (owner != null && d.getOwner() == null) d.initOwner(owner);
        Theme.apply(d.getDialogPane());
        d.setResizable(true);
    }

    /** Asks for confirmation. Returns true only when the user explicitly confirms. */
    public static boolean confirm(Window owner, String title, String message, String okText, boolean danger) {
        Alert a = new Alert(Alert.AlertType.NONE);
        a.setTitle(title);
        a.setHeaderText(title);
        Label body = new Label(message);
        body.setWrapText(true);
        body.setMaxWidth(420);
        body.getStyleClass().add("text-muted");
        a.getDialogPane().setContent(body);
        ButtonType ok = new ButtonType(okText, ButtonBar.ButtonData.OK_DONE);
        ButtonType cancel = new ButtonType("Cancel", ButtonBar.ButtonData.CANCEL_CLOSE);
        a.getButtonTypes().setAll(cancel, ok);
        style(a, owner);
        Button okButton = (Button) a.getDialogPane().lookupButton(ok);
        okButton.getStyleClass().add(danger ? "danger-solid" : "primary");
        okButton.setDefaultButton(false);
        ((Button) a.getDialogPane().lookupButton(cancel)).setDefaultButton(true);
        return a.showAndWait().filter(b -> b == ok).isPresent();
    }

    public static void error(Window owner, String title, String message) {
        Alert a = new Alert(Alert.AlertType.NONE);
        a.setTitle(title);
        a.setHeaderText(title);
        Label body = new Label(message == null ? "An unexpected error occurred." : message);
        body.setWrapText(true);
        body.setMaxWidth(440);
        a.getDialogPane().setContent(body);
        a.getButtonTypes().setAll(ButtonType.OK);
        style(a, owner);
        ((Button) a.getDialogPane().lookupButton(ButtonType.OK)).getStyleClass().add("primary");
        a.showAndWait();
    }

    public static void info(Window owner, String title, String message) {
        error(owner, title, message);
    }

    /** Single-line text prompt. Returns empty when cancelled or blank. */
    public static Optional<String> prompt(Window owner, String title, String label, String initial) {
        Dialog<String> d = new Dialog<>();
        d.setTitle(title);
        d.setHeaderText(title);
        TextField field = new TextField(initial == null ? "" : initial);
        field.setPrefWidth(380);
        Label l = new Label(label);
        l.getStyleClass().add("field-label");
        d.getDialogPane().setContent(new VBox(6, l, field));
        ButtonType ok = new ButtonType("Add", ButtonBar.ButtonData.OK_DONE);
        d.getDialogPane().getButtonTypes().setAll(ButtonType.CANCEL, ok);
        style(d, owner);
        ((Button) d.getDialogPane().lookupButton(ok)).getStyleClass().add("primary");
        d.setResultConverter(b -> b == ok ? field.getText() : null);
        d.setOnShown(e -> field.requestFocus());
        return d.showAndWait().map(String::trim).filter(s -> !s.isEmpty());
    }
}
