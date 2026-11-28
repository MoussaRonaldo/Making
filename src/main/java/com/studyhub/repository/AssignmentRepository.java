package com.studyhub.repository;

import com.studyhub.model.Assignment;
import com.studyhub.model.AssignmentStatus;
import com.studyhub.model.AssignmentType;
import com.studyhub.model.Priority;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public class AssignmentRepository {
    private static final String ORDER = " ORDER BY due_date IS NULL, due_date, due_time IS NULL, due_time, title COLLATE NOCASE";
    private final Database db;

    public AssignmentRepository(Database db) { this.db = db; }

    public List<Assignment> findAll() {
        return db.query("SELECT * FROM assignments" + ORDER, AssignmentRepository::map);
    }

    public List<Assignment> findByCourse(long courseId) {
        return db.query("SELECT * FROM assignments WHERE course_id = ?" + ORDER, AssignmentRepository::map, courseId);
    }

    public Optional<Assignment> findById(long id) {
        return db.queryOne("SELECT * FROM assignments WHERE id = ?", AssignmentRepository::map, id);
    }

    public List<Assignment> findDueBetween(LocalDate from, LocalDate to) {
        return db.query("SELECT * FROM assignments WHERE due_date >= ? AND due_date <= ?" + ORDER,
                AssignmentRepository::map, from, to);
    }

    public List<Assignment> findOpenDueBefore(LocalDate date) {
        return db.query("SELECT * FROM assignments WHERE status = 'NOT_COMPLETED' AND due_date <= ?" + ORDER,
                AssignmentRepository::map, date);
    }

    public List<Assignment> findCompletedSince(LocalDateTime since) {
        return db.query("SELECT * FROM assignments WHERE status <> 'NOT_COMPLETED' AND completed_at >= ? ORDER BY completed_at DESC",
                AssignmentRepository::map, since);
    }

    public List<Assignment> search(String q) {
        String like = "%" + q + "%";
        return db.query("SELECT * FROM assignments WHERE title LIKE ? ESCAPE '\\' OR description LIKE ? ESCAPE '\\' OR notes LIKE ? ESCAPE '\\'" + ORDER,
                AssignmentRepository::map, like, like, like);
    }

    public boolean existsDuplicate(Assignment a) {
        return db.queryLong("SELECT COUNT(*) FROM assignments WHERE course_id = ? AND title = ? COLLATE NOCASE AND "
                        + "IFNULL(due_date,'') = IFNULL(?,'') AND id <> ?",
                a.getCourseId(), a.getTitle(), a.getDueDate(), a.getId() == null ? -1 : a.getId()) > 0;
    }

    public Assignment save(Assignment a) {
        if (a.getId() == null) {
            if (a.getCreatedAt() == null) a.setCreatedAt(LocalDateTime.now());
            a.setId(db.insert("""
                    INSERT INTO assignments(course_id, category_id, title, description, type, due_date, due_time,
                      points_possible, points_earned, status, priority, estimated_minutes, actual_minutes, notes,
                      completed_at, graded_at, created_at) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)""",
                    a.getCourseId(), a.getCategoryId(), a.getTitle(), a.getDescription(), a.getType(), a.getDueDate(), a.getDueTime(),
                    a.getPointsPossible(), a.getPointsEarned(), a.getStatus(), a.getPriority(), a.getEstimatedMinutes(),
                    a.getActualMinutes(), a.getNotes(), a.getCompletedAt(), a.getGradedAt(), a.getCreatedAt()));
        } else {
            db.update("""
                    UPDATE assignments SET course_id=?, category_id=?, title=?, description=?, type=?, due_date=?, due_time=?,
                      points_possible=?, points_earned=?, status=?, priority=?, estimated_minutes=?, actual_minutes=?, notes=?,
                      completed_at=?, graded_at=? WHERE id=?""",
                    a.getCourseId(), a.getCategoryId(), a.getTitle(), a.getDescription(), a.getType(), a.getDueDate(), a.getDueTime(),
                    a.getPointsPossible(), a.getPointsEarned(), a.getStatus(), a.getPriority(), a.getEstimatedMinutes(),
                    a.getActualMinutes(), a.getNotes(), a.getCompletedAt(), a.getGradedAt(), a.getId());
        }
        return a;
    }

    public void delete(long id) { db.update("DELETE FROM assignments WHERE id = ?", id); }

    public int countByCourse(long courseId) {
        return (int) db.queryLong("SELECT COUNT(*) FROM assignments WHERE course_id = ?", courseId);
    }

    static Assignment map(ResultSet rs) throws SQLException {
        Assignment a = Assignment.create(AssignmentType.parse(rs.getString("type")));
        a.setId(rs.getLong("id"));
        a.setCourseId(rs.getLong("course_id"));
        a.setCategoryId(Rows.longOrNull(rs, "category_id"));
        a.setTitle(rs.getString("title"));
        a.setDescription(rs.getString("description"));
        a.setDueDate(Rows.date(rs, "due_date"));
        a.setDueTime(Rows.time(rs, "due_time"));
        a.setPointsPossible(Rows.doubleOrNull(rs, "points_possible"));
        a.setPointsEarned(Rows.doubleOrNull(rs, "points_earned"));
        a.setStatus(AssignmentStatus.parse(rs.getString("status")));
        a.setPriority(Priority.parse(rs.getString("priority")));
        a.setEstimatedMinutes(Rows.intOrNull(rs, "estimated_minutes"));
        a.setActualMinutes(Rows.intOrNull(rs, "actual_minutes"));
        a.setNotes(rs.getString("notes"));
        a.setCompletedAt(Rows.dateTime(rs, "completed_at"));
        a.setGradedAt(Rows.dateTime(rs, "graded_at"));
        a.setCreatedAt(Rows.dateTime(rs, "created_at"));
        return a;
    }
}
