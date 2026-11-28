package com.studyhub.model;

/** Priority level shared by assignments and tasks. Higher rank = more important. */
public enum Priority {
    LOW("Low", 0), MEDIUM("Medium", 1), HIGH("High", 2), URGENT("Urgent", 3);

    private final String label;
    private final int rank;

    Priority(String label, int rank) {
        this.label = label;
        this.rank = rank;
    }

    public String getLabel() { return label; }
    public int getRank() { return rank; }

    public static Priority parse(String s) {
        if (s == null || s.isBlank()) return MEDIUM;
        try { return valueOf(s); } catch (IllegalArgumentException e) { return MEDIUM; }
    }

    @Override public String toString() { return label; }
}
