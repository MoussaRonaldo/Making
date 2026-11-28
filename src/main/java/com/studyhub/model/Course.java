package com.studyhub.model;

import java.time.LocalDateTime;
import java.util.Objects;

/** A school class. Assignments and tests belong to exactly one course. */
public class Course {
    private Long id;
    private String name;
    private String teacher;
    private String description;
    private String room;
    private String color = "#4f6bed";
    private GradingMode gradingMode = GradingMode.POINTS;
    private LocalDateTime createdAt;

    public Course() {}

    public Course(String name, String teacher) {
        this.name = name;
        this.teacher = teacher;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getTeacher() { return teacher; }
    public void setTeacher(String teacher) { this.teacher = teacher; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getRoom() { return room; }
    public void setRoom(String room) { this.room = room; }
    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }
    public GradingMode getGradingMode() { return gradingMode; }
    public void setGradingMode(GradingMode gradingMode) { this.gradingMode = gradingMode == null ? GradingMode.POINTS : gradingMode; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    @Override public boolean equals(Object o) {
        return o instanceof Course c && id != null && Objects.equals(id, c.id);
    }
    @Override public int hashCode() { return Objects.hashCode(id); }
    @Override public String toString() { return name; }
}
