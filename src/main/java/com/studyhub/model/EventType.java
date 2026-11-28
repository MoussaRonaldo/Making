package com.studyhub.model;

public enum EventType {
    EVENT("Event"),
    MEETING("Meeting"),
    PRACTICE("Practice"),
    COMPETITION("Competition"),
    DEADLINE("Deadline"),
    OTHER("Other");

    private final String label;
    EventType(String label) { this.label = label; }
    public String getLabel() { return label; }

    public static EventType parse(String s) {
        if (s == null || s.isBlank()) return EVENT;
        try { return valueOf(s); } catch (IllegalArgumentException e) { return OTHER; }
    }

    @Override public String toString() { return label; }
}
