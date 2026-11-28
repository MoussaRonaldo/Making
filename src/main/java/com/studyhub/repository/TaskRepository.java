package com.studyhub.repository;

import com.studyhub.model.Priority;
import com.studyhub.model.Recurrence;
import com.studyhub.model.Task;
import com.studyhub.model.TaskCategory;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public class TaskRepository {
    private static final String ORDER = " ORDER BY sort_order, due_date IS NULL, due_date, due_time IS NULL, due_time, id";
    private final Database db;

    public TaskRepository(Database db) { this.db = db; }

    public List<Task> findAll() { return db.query("SELECT * FROM tasks" + ORDER, TaskRepository::map); }

    public Optional<Task> findById(long id) {
        return db.queryOne("SELECT * FROM tasks WHERE id = ?", TaskRepository::map, id);
    }

    public List<Task> findChildren(long parentId) {
        return db.query("SELECT * FROM tasks WHERE parent_id = ?" + ORDER, TaskRepository::map, parentId);
    }

    public List<Task> findByActivity(long activityId) {
        return db.query("SELECT * FROM tasks WHERE activity_id = ?" + ORDER, TaskRepository::map, activityId);
    }

    public List<Task> findByCourse(long courseId) {
        return db.query("SELECT * FROM tasks WHERE course_id = ?" + ORDER, TaskRepository::map, courseId);
    }

    public List<Task> findByAssignment(long assignmentId) {
        return db.query("SELECT * FROM tasks WHERE assignment_id = ?" + ORDER, TaskRepository::map, assignmentId);
    }

    public List<Task> findDueBetween(LocalDate from, LocalDate to) {
        return db.query("SELECT * FROM tasks WHERE due_date >= ? AND due_date <= ?" + ORDER, TaskRepository::map, from, to);
    }

    public List<Task> findOpenDueBefore(LocalDate date) {
        return db.query("SELECT * FROM tasks WHERE completed = 0 AND due_date <= ?" + ORDER, TaskRepository::map, date);
    }

    public List<Task> findCompletedSince(LocalDateTime since) {
        return db.query("SELECT * FROM tasks WHERE completed = 1 AND completed_at >= ? ORDER BY completed_at DESC", TaskRepository::map, since);
    }

    public List<Task> search(String q) {
        String like = "%" + q + "%";
        return db.query("SELECT * FROM tasks WHERE title LIKE ? ESCAPE '\\' OR description LIKE ? ESCAPE '\\' OR notes LIKE ? ESCAPE '\\'" + ORDER,
                TaskRepository::map, like, like, like);
    }

    public Task save(Task t) {
        if (t.getId() == null) {
            if (t.getCreatedAt() == null) t.setCreatedAt(LocalDateTime.now());
            t.setId(db.insert("""
                    INSERT INTO tasks(parent_id, activity_id, course_id, assignment_id, title, description, category, is_project,
                      due_date, due_time, priority, estimated_minutes, actual_minutes, completed, completed_at, notes,
                      recurrence, recurrence_interval, recurrence_spawned, sort_order, created_at)
                    VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)""",
                    t.getParentId(), t.getActivityId(), t.getCourseId(), t.getAssignmentId(), t.getTitle(), t.getDescription(),
                    t.getCategory(), t.isProject(), t.getDueDate(), t.getDueTime(), t.getPriority(), t.getEstimatedMinutes(),
                    t.getActualMinutes(), t.isCompleted(), t.getCompletedAt(), t.getNotes(), t.getRecurrence(),
                    t.getRecurrenceInterval(), t.isRecurrenceSpawned(), t.getSortOrder(), t.getCreatedAt()));
        } else {
            db.update("""
                    UPDATE tasks SET parent_id=?, activity_id=?, course_id=?, assignment_id=?, title=?, description=?, category=?,
                      is_project=?, due_date=?, due_time=?, priority=?, estimated_minutes=?, actual_minutes=?, completed=?,
                      completed_at=?, notes=?, recurrence=?, recurrence_interval=?, recurrence_spawned=?, sort_order=? WHERE id=?""",
                    t.getParentId(), t.getActivityId(), t.getCourseId(), t.getAssignmentId(), t.getTitle(), t.getDescription(),
                    t.getCategory(), t.isProject(), t.getDueDate(), t.getDueTime(), t.getPriority(), t.getEstimatedMinutes(),
                    t.getActualMinutes(), t.isCompleted(), t.getCompletedAt(), t.getNotes(), t.getRecurrence(),
                    t.getRecurrenceInterval(), t.isRecurrenceSpawned(), t.getSortOrder(), t.getId());
        }
        return t;
    }

    public void delete(long id) { db.update("DELETE FROM tasks WHERE id = ?", id); }

    public int countDescendants(long id) {
        return (int) db.queryLong("""
                WITH RECURSIVE sub(id) AS (SELECT id FROM tasks WHERE parent_id = ?
                  UNION ALL SELECT t.id FROM tasks t JOIN sub ON t.parent_id = sub.id)
                SELECT COUNT(*) FROM sub""", id);
    }

    public int countByActivity(long activityId) {
        return (int) db.queryLong("SELECT COUNT(*) FROM tasks WHERE activity_id = ?", activityId);
    }

    public int countByAssignment(long assignmentId) {
        return (int) db.queryLong("SELECT COUNT(*) FROM tasks WHERE assignment_id = ?", assignmentId);
    }

    static Task map(ResultSet rs) throws SQLException {
        Task t = new Task();
        t.setId(rs.getLong("id"));
        t.setParentId(Rows.longOrNull(rs, "parent_id"));
        t.setActivityId(Rows.longOrNull(rs, "activity_id"));
        t.setCourseId(Rows.longOrNull(rs, "course_id"));
        t.setAssignmentId(Rows.longOrNull(rs, "assignment_id"));
        t.setTitle(rs.getString("title"));
        t.setDescription(rs.getString("description"));
        t.setCategory(TaskCategory.parse(rs.getString("category")));
        t.setProject(Rows.bool(rs, "is_project"));
        t.setDueDate(Rows.date(rs, "due_date"));
        t.setDueTime(Rows.time(rs, "due_time"));
        t.setPriority(Priority.parse(rs.getString("priority")));
        t.setEstimatedMinutes(Rows.intOrNull(rs, "estimated_minutes"));
        t.setActualMinutes(Rows.intOrNull(rs, "actual_minutes"));
        t.setCompleted(Rows.bool(rs, "completed"));
        t.setCompletedAt(Rows.dateTime(rs, "completed_at"));
        t.setNotes(rs.getString("notes"));
        t.setRecurrence(Recurrence.parse(rs.getString("recurrence")));
        t.setRecurrenceInterval(rs.getInt("recurrence_interval"));
        t.setRecurrenceSpawned(Rows.bool(rs, "recurrence_spawned"));
        t.setSortOrder(rs.getInt("sort_order"));
        t.setCreatedAt(Rows.dateTime(rs, "created_at"));
        return t;
    }
}
