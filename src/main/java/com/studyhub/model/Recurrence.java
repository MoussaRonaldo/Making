package com.studyhub.model;

import java.time.LocalDate;

/** Repeat rule for tasks. The interval multiplies the base unit ("every 2 weeks"). */
public enum Recurrence {
    NONE("Does not repeat"),
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly"),
    CUSTOM_DAYS("Every N days");

    private final String label;
    Recurrence(String label) { this.label = label; }
    public String getLabel() { return label; }

    public LocalDate next(LocalDate from, int interval) {
        int n = Math.max(1, interval);
        return switch (this) {
            case NONE -> from;
            case DAILY, CUSTOM_DAYS -> from.plusDays(n);
            case WEEKLY -> from.plusWeeks(n);
            case MONTHLY -> from.plusMonths(n);
        };
    }

    public String describe(int interval) {
        int n = Math.max(1, interval);
        return switch (this) {
            case NONE -> label;
            case DAILY -> n == 1 ? "Every day" : "Every " + n + " days";
            case CUSTOM_DAYS -> "Every " + n + " day" + (n == 1 ? "" : "s");
            case WEEKLY -> n == 1 ? "Every week" : "Every " + n + " weeks";
            case MONTHLY -> n == 1 ? "Every month" : "Every " + n + " months";
        };
    }

    public static Recurrence parse(String s) {
        if (s == null || s.isBlank()) return NONE;
        try { return valueOf(s); } catch (IllegalArgumentException e) { return NONE; }
    }

    @Override public String toString() { return label; }
}
