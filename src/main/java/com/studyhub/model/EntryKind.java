package com.studyhub.model;

/** Category of an aggregated calendar/dashboard entry. Drives colour-coding. */
public enum EntryKind {
    ASSIGNMENT("Assignment", "kind-assignment"),
    TEST("Test", "kind-test"),
    EVENT("Event", "kind-event"),
    COMPETITION("Competition", "kind-competition"),
    TASK("Task", "kind-task"),
    PROJECT("Project", "kind-project");

    private final String label;
    private final String styleClass;

    EntryKind(String label, String styleClass) {
        this.label = label;
        this.styleClass = styleClass;
    }

    public String getLabel() { return label; }
    public String getStyleClass() { return styleClass; }
    public boolean isSchoolwork() { return this == ASSIGNMENT || this == TEST; }
    public boolean isEvent() { return this == EVENT || this == COMPETITION; }
    public boolean isTask() { return this == TASK || this == PROJECT; }
}
