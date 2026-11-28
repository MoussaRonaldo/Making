package com.studyhub.view.dialogs;

import javafx.scene.control.Tooltip;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Region;

import java.util.List;

/** Row of round colour swatches; one is always selected. */
class ColorSwatches extends FlowPane {
    private String selected;

    ColorSwatches(List<String> palette, String initial) {
        super(8, 8);
        selected = initial != null ? initial : palette.get(0);
        for (String hex : palette) {
            Region r = new Region();
            r.getStyleClass().add("swatch");
            r.setStyle("-fx-background-color: " + hex + ";");
            Tooltip.install(r, new Tooltip(hex));
            r.setOnMouseClicked(e -> {
                selected = hex;
                refresh();
            });
            r.setUserData(hex);
            getChildren().add(r);
        }
        if (!palette.contains(selected)) selected = palette.get(0);
        refresh();
    }

    private void refresh() {
        getChildren().forEach(n -> {
            n.getStyleClass().remove("selected");
            if (selected.equals(n.getUserData())) n.getStyleClass().add("selected");
        });
    }

    String getSelected() { return selected; }
}
