package com.studyhub.model;

import com.studyhub.util.DateUtil;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * A general to-do item. Tasks can be standalone, belong to an extracurricular, be linked to a course,
 * be a subtask of another task ({@link #parentId}) or of an assignment ({@link #assignmentId}).
 * A task flagged as {@link #project} groups subtasks and reports progress from them.
 */
public class Task {
    private Long id;
    private Long parentId;
    private Long activityId;
    private Long courseId;
    private Long assignmentId;
    private String title;
    private String description;
    private TaskCategory category = TaskCategory.PERSONAL;
    private boolean project;
    private LocalDate dueDate;
    private LocalTime dueTime;
    private Priority priority = Priority.MEDIUM;
    private Integer estimatedMinutes;
    private Integer actualMinutes;
    private boolean completed;
    private LocalDateTime completedAt;
    private String notes;
    private Recurrence recurrence = Recurrence.NONE;
    private int recurrenceInterval = 1;
    private boolean recurrenceSpawned;
    private int sortOrder;
    private LocalDateTime createdAt;

    /** Populated by TaskService when building hierarchies; not persisted. */
    private final List<Task> children = new ArrayList<>();

    public Task() {}

    public Task(String title) { this.title = title; }

    public EntryKind getEntryKind() { return project ? EntryKind.PROJECT : EntryKind.TASK; }

    public boolean isOverdue(LocalDateTime now) {
        return !completed && DateUtil.isPast(dueDate, dueTime, now);
    }

    public boolean isRecurring() { return recurrence != null && recurrence != Recurrence.NONE; }

    /** Completed leaf subtasks / total leaf subtasks (recursive). */
    public int[] leafProgress() {
        int[] acc = new int[2];
        collectLeaves(this, acc, true);
        return acc;
    }

    private static void collectLeaves(Task t, int[] acc, boolean root) {
        if (t.children.isEmpty()) {
            if (!root) {
                acc[1]++;
                if (t.completed) acc[0]++;
            }
            return;
        }
        for (Task c : t.children) collectLeaves(c, acc, false);
    }

    /** Progress in [0,1]; projects without subtasks report their own completion. */
    public double getProgress() {
        int[] p = leafProgress();
        if (p[1] == 0) return completed ? 1.0 : 0.0;
        return (double) p[0] / p[1];
    }

    public List<Task> getChildren() { return children; }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getParentId() { return parentId; }
    public void setParentId(Long parentId) { this.parentId = parentId; }
    public Long getActivityId() { return activityId; }
    public void setActivityId(Long activityId) { this.activityId = activityId; }
    public Long getCourseId() { return courseId; }
    public void setCourseId(Long courseId) { this.courseId = courseId; }
    public Long getAssignmentId() { return assignmentId; }
    public void setAssignmentId(Long assignmentId) { this.assignmentId = assignmentId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public TaskCategory getCategory() { return category; }
    public void setCategory(TaskCategory category) { this.category = category == null ? TaskCategory.PERSONAL : category; }
    public boolean isProject() { return project; }
    public void setProject(boolean project) { this.project = project; }
    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
    public LocalTime getDueTime() { return dueTime; }
    public void setDueTime(LocalTime dueTime) { this.dueTime = dueTime; }
    public Priority getPriority() { return priority; }
    public void setPriority(Priority priority) { this.priority = priority == null ? Priority.MEDIUM : priority; }
    public Integer getEstimatedMinutes() { return estimatedMinutes; }
    public void setEstimatedMinutes(Integer estimatedMinutes) { this.estimatedMinutes = estimatedMinutes; }
    public Integer getActualMinutes() { return actualMinutes; }
    public void setActualMinutes(Integer actualMinutes) { this.actualMinutes = actualMinutes; }
    public boolean isCompleted() { return completed; }
    public void setCompleted(boolean completed) { this.completed = completed; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public Recurrence getRecurrence() { return recurrence; }
    public void setRecurrence(Recurrence recurrence) { this.recurrence = recurrence == null ? Recurrence.NONE : recurrence; }
    public int getRecurrenceInterval() { return recurrenceInterval; }
    public void setRecurrenceInterval(int recurrenceInterval) { this.recurrenceInterval = Math.max(1, recurrenceInterval); }
    public boolean isRecurrenceSpawned() { return recurrenceSpawned; }
    public void setRecurrenceSpawned(boolean recurrenceSpawned) { this.recurrenceSpawned = recurrenceSpawned; }
    public int getSortOrder() { return sortOrder; }
    public void setSortOrder(int sortOrder) { this.sortOrder = sortOrder; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    @Override public boolean equals(Object o) {
        return o instanceof Task t && id != null && Objects.equals(id, t.id);
    }
    @Override public int hashCode() { return Objects.hashCode(id); }
    @Override public String toString() { return title; }
}
