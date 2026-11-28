package com.studyhub.model;

/** The three lifecycle states of a graded piece of schoolwork. */
public enum AssignmentStatus {
    NOT_COMPLETED("Not completed"),
    COMPLETED("Completed · ungraded"),
    GRADED("Graded");

    private final String label;
    AssignmentStatus(String label) { this.label = label; }
    public String getLabel() { return label; }

    public static AssignmentStatus parse(String s) {
        if (s == null || s.isBlank()) return NOT_COMPLETED;
        try { return valueOf(s); } catch (IllegalArgumentException e) { return NOT_COMPLETED; }
    }

    @Override public String toString() { return label; }
}
