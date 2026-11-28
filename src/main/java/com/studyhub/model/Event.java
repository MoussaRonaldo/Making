package com.studyhub.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Objects;

/** A dated happening: meeting, practice, competition... optionally tied to an extracurricular. */
public class Event {
    private Long id;
    private Long activityId;
    private String title;
    private String description;
    private EventType type = EventType.EVENT;
    private LocalDate date;
    private LocalTime startTime;
    private LocalTime endTime;
    private String location;
    private String notes;
    private LocalDateTime createdAt;

    public Event() {}

    public EntryKind getEntryKind() {
        return type == EventType.COMPETITION ? EntryKind.COMPETITION : EntryKind.EVENT;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getActivityId() { return activityId; }
    public void setActivityId(Long activityId) { this.activityId = activityId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public EventType getType() { return type; }
    public void setType(EventType type) { this.type = type == null ? EventType.EVENT : type; }
    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }
    public LocalTime getStartTime() { return startTime; }
    public void setStartTime(LocalTime startTime) { this.startTime = startTime; }
    public LocalTime getEndTime() { return endTime; }
    public void setEndTime(LocalTime endTime) { this.endTime = endTime; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    @Override public boolean equals(Object o) {
        return o instanceof Event e && id != null && Objects.equals(id, e.id);
    }
    @Override public int hashCode() { return Objects.hashCode(id); }
    @Override public String toString() { return title; }
}
