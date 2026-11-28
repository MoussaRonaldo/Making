package com.studyhub.model;

public enum TaskCategory {
    PERSONAL("Personal"),
    SCHOOL("School"),
    EXTRACURRICULAR("Extracurricular");

    private final String label;
    TaskCategory(String label) { this.label = label; }
    public String getLabel() { return label; }

    public static TaskCategory parse(String s) {
        if (s == null || s.isBlank()) return PERSONAL;
        try { return valueOf(s); } catch (IllegalArgumentException e) { return PERSONAL; }
    }

    @Override public String toString() { return label; }
}
