package com.studyhub.view.components;

import com.studyhub.model.EntryKind;
import com.studyhub.model.GradeSummary;
import com.studyhub.model.Priority;
import com.studyhub.util.NumberUtil;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/** Small factory helpers that keep the views consistent and concise. */
public final class Ui {
    private Ui() {}

    public static Label label(String text, String... classes) {
        Label l = new Label(text);
        l.getStyleClass().addAll(classes);
        return l;
    }

    public static Region spacer() {
        Region r = new Region();
        HBox.setHgrow(r, javafx.scene.layout.Priority.ALWAYS);
        VBox.setVgrow(r, javafx.scene.layout.Priority.ALWAYS);
        return r;
    }

    public static HBox hbox(double spacing, Node... children) {
        HBox h = new HBox(spacing, children);
        h.setAlignment(Pos.CENTER_LEFT);
        return h;
    }

    public static VBox vbox(double spacing, Node... children) {
        return new VBox(spacing, children);
    }

    public static <T extends Node> T grow(T node) {
        HBox.setHgrow(node, javafx.scene.layout.Priority.ALWAYS);
        VBox.setVgrow(node, javafx.scene.layout.Priority.ALWAYS);
        if (node instanceof Region r) r.setMaxWidth(Double.MAX_VALUE);
        return node;
    }

    public static VBox card(String title, Node... content) {
        VBox card = new VBox();
        card.getStyleClass().add("card");
        if (title != null) card.getChildren().add(label(title, "card-title"));
        card.getChildren().addAll(content);
        return card;
    }

    /** Card with a title on the left and arbitrary controls on the right of the header. */
    public static VBox panel(String title, Node headerRight, Node... content) {
        VBox card = new VBox();
        card.getStyleClass().add("card");
        HBox header = hbox(8, label(title, "card-title"), spacer());
        if (headerRight != null) header.getChildren().add(headerRight);
        card.getChildren().add(header);
        card.getChildren().addAll(content);
        return card;
    }

    public static Button button(String text, String icon, String... classes) {
        Button b = new Button(text);
        if (icon != null) b.setGraphic(Icons.get(icon, 15));
        b.getStyleClass().addAll(classes);
        return b;
    }

    public static Button primary(String text, String icon, Runnable action) {
        Button b = button(text, icon, "primary");
        b.setOnAction(e -> action.run());
        return b;
    }

    public static Button secondary(String text, String icon, Runnable action) {
        Button b = button(text, icon);
        b.setOnAction(e -> action.run());
        return b;
    }

    public static Button iconButton(String icon, String tooltip, Runnable action) {
        Button b = new Button();
        b.setGraphic(Icons.get(icon, 16));
        b.getStyleClass().add("icon-button");
        if (tooltip != null) b.setTooltip(new Tooltip(tooltip));
        b.setOnAction(e -> {
            e.consume();
            action.run();
        });
        b.setFocusTraversable(false);
        return b;
    }

    public static Button linkButton(String text, Runnable action) {
        Button b = new Button(text);
        b.getStyleClass().add("link-button");
        b.setOnAction(e -> action.run());
        return b;
    }

    public static Label badge(String text, String... classes) {
        Label l = new Label(text);
        l.getStyleClass().add("badge");
        l.getStyleClass().addAll(classes);
        l.setMinWidth(Region.USE_PREF_SIZE);
        return l;
    }

    public static Label kindBadge(EntryKind k) {
        return badge(k.getLabel(), "kind-badge", k.getStyleClass());
    }

    public static Label priorityBadge(Priority p) {
        return badge(p.getLabel(), "priority-" + p.name().toLowerCase());
    }

    public static Region kindDot(EntryKind k) {
        Region r = new Region();
        r.getStyleClass().addAll("kind-dot", k.getStyleClass());
        return r;
    }

    public static Region colorDot(String hex) {
        Region r = new Region();
        r.getStyleClass().add("dot");
        r.setStyle("-fx-background-color: " + (hex == null ? "#9aa1b3" : hex) + ";");
        return r;
    }

    public static Label gradePill(Double percent) {
        Label l = new Label(percent == null ? "No grade" : GradeSummary.letterFor(percent) + " · " + NumberUtil.percent(percent));
        l.getStyleClass().addAll("grade-pill", gradeClass(percent));
        l.setMinWidth(Region.USE_PREF_SIZE);
        return l;
    }

    public static String gradeClass(Double p) {
        if (p == null) return "grade-none";
        if (p >= 90) return "grade-a";
        if (p >= 80) return "grade-b";
        if (p >= 70) return "grade-c";
        return "grade-d";
    }

    public static VBox emptyState(String icon, String title, String text, Node action) {
        StackPane circle = new StackPane(Icons.get(icon, 24, "faint"));
        circle.getStyleClass().add("empty-icon");
        Label t = label(title, "empty-title");
        Label d = label(text, "empty-text");
        d.setWrapText(true);
        d.setMaxWidth(340);
        VBox box = new VBox(circle, t, d);
        box.getStyleClass().add("empty-state");
        if (action != null) {
            VBox.setMargin(action, new javafx.geometry.Insets(6, 0, 0, 0));
            box.getChildren().add(action);
        }
        return box;
    }

    public static ScrollPane scroll(Node content) {
        ScrollPane sp = new ScrollPane(content);
        sp.setFitToWidth(true);
        sp.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        return sp;
    }

    /** Segmented control. Returns the HBox; selection changes call {@code onSelect}. */
    public static <T> HBox segmented(List<T> options, T selected, Function<T, String> labeler, Consumer<T> onSelect) {
        HBox box = new HBox();
        box.getStyleClass().add("segmented");
        ToggleGroup group = new ToggleGroup();
        for (T opt : options) {
            ToggleButton b = new ToggleButton(labeler.apply(opt));
            b.getStyleClass().add("seg-button");
            b.setToggleGroup(group);
            b.setUserData(opt);
            b.setFocusTraversable(false);
            if (opt.equals(selected)) b.setSelected(true);
            box.getChildren().add(b);
        }
        group.selectedToggleProperty().addListener((obs, old, now) -> {
            if (now == null) {
                old.setSelected(true); // keep one option selected
                return;
            }
            @SuppressWarnings("unchecked") T value = (T) now.getUserData();
            onSelect.accept(value);
        });
        return box;
    }

    /** Programmatically select a segment without needing a reference to the buttons. */
    public static void selectSegment(HBox segmented, Object value) {
        for (Node n : segmented.getChildren()) {
            if (n instanceof ToggleButton b && value.equals(b.getUserData())) b.setSelected(true);
        }
    }

    /** True when a mouse event originated on an interactive control (button, checkbox...) inside {@code container}. */
    public static boolean fromControl(javafx.scene.input.MouseEvent e, Node container) {
        Object t = e.getTarget();
        Node n = t instanceof Node node ? node : null;
        while (n != null && n != container) {
            if (n instanceof javafx.scene.control.ButtonBase || n instanceof javafx.scene.control.TextInputControl
                    || n instanceof javafx.scene.control.ComboBoxBase<?>) return true;
            n = n.getParent();
        }
        return false;
    }

    public static Region divider() {
        Region r = new Region();
        r.getStyleClass().add("list-divider");
        return r;
    }

    public static Label groupHeader(String text) {
        return label(text.toUpperCase(), "group-header");
    }
}
