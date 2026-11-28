package com.studyhub.service;

import com.studyhub.model.Assignment;
import com.studyhub.model.AssignmentStatus;
import com.studyhub.model.Task;
import com.studyhub.repository.AssignmentRepository;
import com.studyhub.repository.CourseRepository;
import com.studyhub.repository.GradeCategoryRepository;
import com.studyhub.repository.TaskRepository;
import com.studyhub.util.DateUtil;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public class AssignmentService {
    private final AssignmentRepository repo;
    private final CourseRepository courses;
    private final GradeCategoryRepository categories;
    private final TaskRepository tasks;
    private final DataBus bus;
    private final Clock clock;

    public AssignmentService(AssignmentRepository repo, CourseRepository courses, GradeCategoryRepository categories,
                             TaskRepository tasks, DataBus bus, Clock clock) {
        this.repo = repo;
        this.courses = courses;
        this.categories = categories;
        this.tasks = tasks;
        this.bus = bus;
        this.clock = clock;
    }

    public List<Assignment> list() { return repo.findAll(); }

    public List<Assignment> byCourse(long courseId) { return repo.findByCourse(courseId); }

    public Optional<Assignment> get(long id) { return repo.findById(id); }

    public List<Task> subtasks(long assignmentId) { return tasks.findByAssignment(assignmentId); }

    /** Validates and persists. Returns a freshly loaded instance (the subclass may change with the type). */
    public Assignment save(Assignment a) {
        validate(a);
        LocalDateTime now = LocalDateTime.now(clock);
        if (a.getStatus() == AssignmentStatus.NOT_COMPLETED) {
            a.setCompletedAt(null);
            a.setGradedAt(null);
        } else if (a.getCompletedAt() == null) {
            a.setCompletedAt(now);
        }
        if (a.getStatus() == AssignmentStatus.GRADED && a.getGradedAt() == null) a.setGradedAt(now);
        if (a.getStatus() != AssignmentStatus.GRADED) a.setGradedAt(null);
        repo.save(a);
        bus.publish(DataBus.Topic.ASSIGNMENTS);
        return repo.findById(a.getId()).orElse(a);
    }

    private void validate(Assignment a) {
        if (a.getTitle() == null || a.getTitle().isBlank()) throw new ValidationException("Title is required.");
        a.setTitle(a.getTitle().trim());
        if (a.getCourseId() == null || courses.findById(a.getCourseId()).isEmpty())
            throw new ValidationException("Please choose a class for this assignment.");
        if (a.getPointsPossible() != null && a.getPointsPossible() < 0)
            throw new ValidationException("Points possible cannot be negative.");
        if (a.getPointsEarned() != null && a.getPointsEarned() < 0)
            throw new ValidationException("Points earned cannot be negative.");
        if (a.getStatus() == AssignmentStatus.GRADED && a.getPointsEarned() == null)
            throw new ValidationException("Enter the points earned to mark this as graded.");
        if (a.getStatus() != AssignmentStatus.GRADED) a.setPointsEarned(null);
        if (a.getEstimatedMinutes() != null && a.getEstimatedMinutes() < 0)
            throw new ValidationException("Estimated time cannot be negative.");
        if (a.getCategoryId() != null) {
            categories.findById(a.getCategoryId())
                    .filter(c -> c.getCourseId().equals(a.getCourseId()))
                    .orElseThrow(() -> new ValidationException("The selected grade category does not belong to this class."));
        }
        if (repo.existsDuplicate(a)) {
            throw new ValidationException("\"" + a.getTitle() + "\"" + (a.getDueDate() == null ? "" : " due " + DateUtil.SHORT.format(a.getDueDate()))
                    + " already exists in this class.");
        }
    }

    /** Toggles between Not completed and Completed (ungraded). Unchecking a graded item removes its grade. */
    public Assignment setCompleted(long id, boolean completed) {
        Assignment a = require(id);
        if (completed) {
            if (a.getStatus() == AssignmentStatus.NOT_COMPLETED) a.setStatus(AssignmentStatus.COMPLETED);
        } else {
            a.setStatus(AssignmentStatus.NOT_COMPLETED);
            a.setPointsEarned(null);
        }
        return save(a);
    }

    public Assignment grade(long id, double earned, Double possible) {
        Assignment a = require(id);
        if (possible != null) a.setPointsPossible(possible);
        a.setPointsEarned(earned);
        a.setStatus(AssignmentStatus.GRADED);
        a.setGradedAt(LocalDateTime.now(clock));
        return save(a);
    }

    public Assignment clearGrade(long id) {
        Assignment a = require(id);
        a.setPointsEarned(null);
        a.setStatus(AssignmentStatus.COMPLETED);
        return save(a);
    }

    public Assignment reschedule(long id, LocalDate newDate) {
        Assignment a = require(id);
        a.setDueDate(newDate);
        return save(a);
    }

    public int subtaskCount(long id) { return tasks.countByAssignment(id); }

    public void delete(long id) {
        repo.delete(id);
        bus.publish(DataBus.Topic.ALL);
    }

    private Assignment require(long id) {
        return repo.findById(id).orElseThrow(() -> new ValidationException("Assignment no longer exists."));
    }
}
