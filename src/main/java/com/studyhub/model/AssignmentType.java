package com.studyhub.model;

/** Kind of schoolwork. Assessment types (quiz/test/exam) are materialised as {@link Test}. */
public enum AssignmentType {
    HOMEWORK("Homework", false),
    CLASSWORK("Classwork", false),
    QUIZ("Quiz", true),
    TEST("Test", true),
    EXAM("Exam", true),
    PROJECT("Project", false),
    LAB("Lab", false),
    ESSAY("Essay", false),
    PRESENTATION("Presentation", false),
    OTHER("Other", false);

    private final String label;
    private final boolean assessment;

    AssignmentType(String label, boolean assessment) {
        this.label = label;
        this.assessment = assessment;
    }

    public String getLabel() { return label; }
    public boolean isAssessment() { return assessment; }

    public static AssignmentType parse(String s) {
        if (s == null || s.isBlank()) return HOMEWORK;
        try { return valueOf(s); } catch (IllegalArgumentException e) { return OTHER; }
    }

    @Override public String toString() { return label; }
}
