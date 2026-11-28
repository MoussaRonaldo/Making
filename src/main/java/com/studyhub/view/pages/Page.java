package com.studyhub.view.pages;

import com.studyhub.AppContext;
import com.studyhub.view.Actions;
import com.studyhub.view.components.Ui;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/** Base class for sidebar pages: a scrollable column that is rebuilt on {@link #refresh()}. */
public abstract class Page {
    protected final Actions actions;
    protected final AppContext ctx;
    protected final VBox root = new VBox();
    private final ScrollPane scroll;

    protected Page(Actions actions) {
        this.actions = actions;
        this.ctx = actions.ctx();
        root.getStyleClass().add("page");
        scroll = Ui.scroll(root);
    }

    public Node view() { return scroll; }

    /** Re-reads data and rebuilds the page contents. Must be safe to call at any time. */
    public abstract void refresh();

    protected void scrollToTop() { scroll.setVvalue(0); }

    protected HBox header(String title, String subtitle, Node... right) {
        VBox text = new VBox(4, Ui.label(title, "page-title"));
        if (subtitle != null && !subtitle.isBlank()) text.getChildren().add(Ui.label(subtitle, "page-subtitle"));
        HBox h = Ui.hbox(10, text, Ui.spacer());
        h.getChildren().addAll(right);
        return h;
    }

    protected Label backLink(String text, Runnable action) {
        Label l = Ui.label("←  " + text, "back-link");
        l.setOnMouseClicked(e -> action.run());
        return l;
    }
}
