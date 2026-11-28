package com.studyhub.model;

/** Categories offered by the Quick Add / item form. Each maps onto a persisted entity type. */
public enum ItemCategory {
    SCHOOL_ASSIGNMENT("School assignment"),
    TEST("Test / exam"),
    EXTRACURRICULAR_TASK("Extracurricular task"),
    EVENT("Event"),
    PERSONAL_TASK("Personal task");

    private final String label;
    ItemCategory(String label) { this.label = label; }
    public String getLabel() { return label; }
    public boolean isSchool() { return this == SCHOOL_ASSIGNMENT || this == TEST; }
    public boolean isTask() { return this == EXTRACURRICULAR_TASK || this == PERSONAL_TASK; }

    @Override public String toString() { return label; }
}
