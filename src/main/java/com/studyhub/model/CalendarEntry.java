package com.studyhub.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.Objects;

/**
 * Read-only projection of an assignment, test, event or task onto a date. Entries are computed on
 * demand from the source tables, so the calendar never stores duplicate records: editing the source
 * item automatically updates every view.
 */
public class CalendarEntry {
    public static final Comparator<CalendarEntry> BY_TIME = Comparator
            .comparing(CalendarEntry::getDate, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(CalendarEntry::getTime, Comparator.nullsFirst(Comparator.naturalOrder()))
            .thenComparing((CalendarEntry e) -> -e.getPriority().getRank())
            .thenComparing(CalendarEntry::getTitle, String.CASE_INSENSITIVE_ORDER);

    private final EntryKind kind;
    private final long sourceId;
    private String title;
    private String subtitle;
    private String description;
    private LocalDate date;
    private LocalTime time;
    private LocalTime endTime;
    private String location;
    private boolean completable = true;
    private boolean completed;
    private boolean overdue;
    private LocalDateTime completedAt;
    private Priority priority = Priority.MEDIUM;
    private Integer estimatedMinutes;
    private String ownerColor;
    private Long courseId;
    private Long activityId;
    private String statusLabel;

    public CalendarEntry(EntryKind kind, long sourceId) {
        this.kind = kind;
        this.sourceId = sourceId;
    }

    /** Stable identity across refreshes, e.g. "TASK:12". */
    public String key() { return kind.name() + ":" + sourceId; }

    public EntryKind getKind() { return kind; }
    public long getSourceId() { return sourceId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getSubtitle() { return subtitle; }
    public void setSubtitle(String subtitle) { this.subtitle = subtitle; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }
    public LocalTime getTime() { return time; }
    public void setTime(LocalTime time) { this.time = time; }
    public LocalTime getEndTime() { return endTime; }
    public void setEndTime(LocalTime endTime) { this.endTime = endTime; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public boolean isCompletable() { return completable; }
    public void setCompletable(boolean completable) { this.completable = completable; }
    public boolean isCompleted() { return completed; }
    public void setCompleted(boolean completed) { this.completed = completed; }
    public boolean isOverdue() { return overdue; }
    public void setOverdue(boolean overdue) { this.overdue = overdue; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }
    public Priority getPriority() { return priority; }
    public void setPriority(Priority priority) { this.priority = priority == null ? Priority.MEDIUM : priority; }
    public Integer getEstimatedMinutes() { return estimatedMinutes; }
    public void setEstimatedMinutes(Integer estimatedMinutes) { this.estimatedMinutes = estimatedMinutes; }
    public String getOwnerColor() { return ownerColor; }
    public void setOwnerColor(String ownerColor) { this.ownerColor = ownerColor; }
    public Long getCourseId() { return courseId; }
    public void setCourseId(Long courseId) { this.courseId = courseId; }
    public Long getActivityId() { return activityId; }
    public void setActivityId(Long activityId) { this.activityId = activityId; }
    public String getStatusLabel() { return statusLabel; }
    public void setStatusLabel(String statusLabel) { this.statusLabel = statusLabel; }

    @Override public boolean equals(Object o) {
        return o instanceof CalendarEntry c && c.kind == kind && c.sourceId == sourceId;
    }
    @Override public int hashCode() { return Objects.hash(kind, sourceId); }
    @Override public String toString() { return kind + " " + title + " @ " + date; }
}
