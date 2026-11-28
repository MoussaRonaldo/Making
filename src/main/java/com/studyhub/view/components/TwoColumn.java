package com.studyhub.view.components;

import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.layout.Pane;

/**
 * Responsive layout: a flexible main column plus a side column side-by-side on wide windows,
 * stacked vertically below the breakpoint. {@code side <= 1} is a fraction of the width.
 */
public class TwoColumn extends Pane {
    private final Node main;
    private final Node side;
    private final double sideSize;
    private final double breakpoint;
    private final double gap = 18;

    public TwoColumn(Node main, Node side, double sideSize, double breakpoint) {
        this.main = main;
        this.side = side;
        this.sideSize = sideSize;
        this.breakpoint = breakpoint;
        getChildren().addAll(main, side);
    }

    private boolean wide(double w) { return w >= breakpoint; }

    private double sideWidth(double w) {
        double inner = w - gap;
        return sideSize <= 1 ? inner * sideSize : Math.min(sideSize, inner * 0.5);
    }

    @Override public Orientation getContentBias() { return Orientation.HORIZONTAL; }

    @Override protected double computePrefHeight(double width) {
        double w = width < 0 ? getWidth() : width;
        if (w <= 0) w = breakpoint;
        w -= snappedLeftInset() + snappedRightInset();
        if (wide(w)) {
            double sw = sideWidth(w);
            return Math.max(main.prefHeight(w - sw - gap), side.prefHeight(sw)) + snappedTopInset() + snappedBottomInset();
        }
        return main.prefHeight(w) + gap + side.prefHeight(w) + snappedTopInset() + snappedBottomInset();
    }

    @Override protected double computePrefWidth(double height) { return breakpoint; }

    @Override protected double computeMinWidth(double height) { return 300; }

    @Override protected void layoutChildren() {
        double x = snappedLeftInset(), y = snappedTopInset();
        double w = getWidth() - x - snappedRightInset();
        if (wide(w)) {
            double sw = sideWidth(w);
            double mw = w - sw - gap;
            main.resizeRelocate(x, y, mw, main.prefHeight(mw));
            side.resizeRelocate(x + mw + gap, y, sw, side.prefHeight(sw));
        } else {
            double mh = main.prefHeight(w);
            main.resizeRelocate(x, y, w, mh);
            side.resizeRelocate(x, y + mh + gap, w, side.prefHeight(w));
        }
    }
}
