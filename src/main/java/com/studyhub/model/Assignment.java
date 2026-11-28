package com.studyhub.model;

import com.studyhub.util.DateUtil;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Objects;

/**
 * A piece of graded schoolwork belonging to a {@link Course}. Quizzes, tests and exams are
 * represented by the {@link Test} subclass; use {@link #create(AssignmentType)} to get the right type.
 */
public class Assignment {
    private Long id;
    private Long courseId;
    private Long categoryId;
    private String title;
    private String description;
    private AssignmentType type = AssignmentType.HOMEWORK;
    private LocalDate dueDate;
    private LocalTime dueTime;
    private Double pointsPossible;
    private Double pointsEarned;
    private AssignmentStatus status = AssignmentStatus.NOT_COMPLETED;
    private Priority priority = Priority.MEDIUM;
    private Integer estimatedMinutes;
    private Integer actualMinutes;
    private String notes;
    private LocalDateTime completedAt;
    private LocalDateTime gradedAt;
    private LocalDateTime createdAt;

    public Assignment() {}

    /** Factory returning a {@link Test} for assessment types, otherwise a plain assignment. */
    public static Assignment create(AssignmentType type) {
        Assignment a = (type != null && type.isAssessment()) ? new Test() : new Assignment();
        a.setType(type == null ? AssignmentType.HOMEWORK : type);
        return a;
    }

    public EntryKind getEntryKind() { return EntryKind.ASSIGNMENT; }

    public boolean isDone() { return status != AssignmentStatus.NOT_COMPLETED; }

    public boolean isOverdue(LocalDateTime now) {
        return status == AssignmentStatus.NOT_COMPLETED && DateUtil.isPast(dueDate, dueTime, now);
    }

    /** Score as a percentage, or null when ungraded or worth zero points. */
    public Double getPercent() {
        if (status != AssignmentStatus.GRADED || pointsEarned == null || pointsPossible == null || pointsPossible <= 0) return null;
        return pointsEarned / pointsPossible * 100.0;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCourseId() { return courseId; }
    public void setCourseId(Long courseId) { this.courseId = courseId; }
    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public AssignmentType getType() { return type; }
    public void setType(AssignmentType type) { this.type = type == null ? AssignmentType.HOMEWORK : type; }
    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
    public LocalTime getDueTime() { return dueTime; }
    public void setDueTime(LocalTime dueTime) { this.dueTime = dueTime; }
    public Double getPointsPossible() { return pointsPossible; }
    public void setPointsPossible(Double pointsPossible) { this.pointsPossible = pointsPossible; }
    public Double getPointsEarned() { return pointsEarned; }
    public void setPointsEarned(Double pointsEarned) { this.pointsEarned = pointsEarned; }
    public AssignmentStatus getStatus() { return status; }
    public void setStatus(AssignmentStatus status) { this.status = status == null ? AssignmentStatus.NOT_COMPLETED : status; }
    public Priority getPriority() { return priority; }
    public void setPriority(Priority priority) { this.priority = priority == null ? Priority.MEDIUM : priority; }
    public Integer getEstimatedMinutes() { return estimatedMinutes; }
    public void setEstimatedMinutes(Integer estimatedMinutes) { this.estimatedMinutes = estimatedMinutes; }
    public Integer getActualMinutes() { return actualMinutes; }
    public void setActualMinutes(Integer actualMinutes) { this.actualMinutes = actualMinutes; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }
    public LocalDateTime getGradedAt() { return gradedAt; }
    public void setGradedAt(LocalDateTime gradedAt) { this.gradedAt = gradedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    @Override public boolean equals(Object o) {
        return o instanceof Assignment a && id != null && Objects.equals(id, a.id);
    }
    @Override public int hashCode() { return Objects.hashCode(id); }
    @Override public String toString() { return title; }
}
