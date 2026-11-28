package com.studyhub.model;

import java.time.LocalDateTime;
import java.util.Objects;

/** An extracurricular activity (club, team, research...). Independent of school classes. */
public class Extracurricular {
    private Long id;
    private String name;
    private String role;
    private String description;
    private String notes;
    private String color = "#8e4ec6";
    private LocalDateTime createdAt;

    public Extracurricular() {}

    public Extracurricular(String name) { this.name = name; }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    @Override public boolean equals(Object o) {
        return o instanceof Extracurricular e && id != null && Objects.equals(id, e.id);
    }
    @Override public int hashCode() { return Objects.hashCode(id); }
    @Override public String toString() { return name; }
}
