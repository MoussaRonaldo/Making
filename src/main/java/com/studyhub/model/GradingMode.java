package com.studyhub.model;

/** How a course grade is computed. */
public enum GradingMode {
    POINTS("Total points"),
    WEIGHTED("Weighted categories");

    private final String label;
    GradingMode(String label) { this.label = label; }
    public String getLabel() { return label; }

    public static GradingMode parse(String s) {
        if (s == null) return POINTS;
        try { return valueOf(s); } catch (IllegalArgumentException e) { return POINTS; }
    }

    @Override public String toString() { return label; }
}
