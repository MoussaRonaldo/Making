package com.studyhub.repository;

import com.studyhub.model.Course;
import com.studyhub.model.GradingMode;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public class CourseRepository {
    private final Database db;

    public CourseRepository(Database db) { this.db = db; }

    public List<Course> findAll() {
        return db.query("SELECT * FROM courses ORDER BY name COLLATE NOCASE", CourseRepository::map);
    }

    public Optional<Course> findById(long id) {
        return db.queryOne("SELECT * FROM courses WHERE id = ?", CourseRepository::map, id);
    }

    public Optional<Course> findByName(String name) {
        return db.queryOne("SELECT * FROM courses WHERE name = ? COLLATE NOCASE", CourseRepository::map, name);
    }

    public List<Course> search(String q) {
        String like = "%" + q + "%";
        return db.query("SELECT * FROM courses WHERE name LIKE ? ESCAPE '\\' OR teacher LIKE ? ESCAPE '\\' OR description LIKE ? ESCAPE '\\' OR room LIKE ? ESCAPE '\\' ORDER BY name",
                CourseRepository::map, like, like, like, like);
    }

    public Course save(Course c) {
        if (c.getId() == null) {
            if (c.getCreatedAt() == null) c.setCreatedAt(LocalDateTime.now());
            long id = db.insert("INSERT INTO courses(name, teacher, description, room, color, grading_mode, created_at) VALUES (?,?,?,?,?,?,?)",
                    c.getName(), c.getTeacher(), c.getDescription(), c.getRoom(), c.getColor(), c.getGradingMode(), c.getCreatedAt());
            c.setId(id);
        } else {
            db.update("UPDATE courses SET name=?, teacher=?, description=?, room=?, color=?, grading_mode=? WHERE id=?",
                    c.getName(), c.getTeacher(), c.getDescription(), c.getRoom(), c.getColor(), c.getGradingMode(), c.getId());
        }
        return c;
    }

    public void delete(long id) { db.update("DELETE FROM courses WHERE id = ?", id); }

    static Course map(ResultSet rs) throws SQLException {
        Course c = new Course();
        c.setId(rs.getLong("id"));
        c.setName(rs.getString("name"));
        c.setTeacher(rs.getString("teacher"));
        c.setDescription(rs.getString("description"));
        c.setRoom(rs.getString("room"));
        String color = rs.getString("color");
        c.setColor(color != null ? color : "#4f6bed");
        c.setGradingMode(GradingMode.parse(rs.getString("grading_mode")));
        c.setCreatedAt(Rows.dateTime(rs, "created_at"));
        return c;
    }
}
