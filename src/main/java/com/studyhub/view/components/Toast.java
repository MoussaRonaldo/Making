package com.studyhub.view.components;

import javafx.animation.FadeTransition;
import javafx.animation.PauseTransition;
import javafx.animation.SequentialTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

/** Transient notifications stacked in the bottom-right corner of the window. */
public class Toast {
    private final VBox stack = new VBox(8);

    public Toast(StackPane host) {
        stack.setAlignment(Pos.BOTTOM_RIGHT);
        stack.setPickOnBounds(false);
        stack.setMaxSize(440, javafx.scene.layout.Region.USE_PREF_SIZE);
        StackPane.setAlignment(stack, Pos.BOTTOM_RIGHT);
        StackPane.setMargin(stack, new Insets(0, 24, 24, 0));
        host.getChildren().add(stack);
    }

    public void show(String message) { show(message, null, null, false); }

    public void error(String message) { show(message, null, null, true); }

    public void show(String message, String actionText, Runnable action, boolean error) {
        Label l = new Label(message);
        l.setMaxWidth(320);
        HBox t = new HBox(l);
        t.getStyleClass().add("toast");
        if (error) t.getStyleClass().add("error");
        if (actionText != null && action != null) {
            Button b = new Button(actionText);
            b.setOnAction(e -> {
                action.run();
                stack.getChildren().remove(t);
            });
            t.getChildren().add(b);
        }
        Button close = new Button("✕");
        close.setOnAction(e -> stack.getChildren().remove(t));
        t.getChildren().add(close);
        stack.getChildren().add(t);
        while (stack.getChildren().size() > 4) stack.getChildren().remove(0);

        t.setOpacity(0);
        FadeTransition in = new FadeTransition(Duration.millis(160), t);
        in.setToValue(1);
        PauseTransition wait = new PauseTransition(Duration.seconds(actionText == null ? 3.5 : 7));
        FadeTransition out = new FadeTransition(Duration.millis(300), t);
        out.setToValue(0);
        SequentialTransition seq = new SequentialTransition(in, wait, out);
        seq.setOnFinished(e -> stack.getChildren().remove(t));
        t.setOnMouseEntered(e -> seq.pause());
        t.setOnMouseExited(e -> seq.play());
        seq.play();
    }
}
