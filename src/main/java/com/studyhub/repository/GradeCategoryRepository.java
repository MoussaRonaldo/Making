package com.studyhub.repository;

import com.studyhub.model.GradeCategory;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public class GradeCategoryRepository {
    private final Database db;

    public GradeCategoryRepository(Database db) { this.db = db; }

    public List<GradeCategory> findByCourse(long courseId) {
        return db.query("SELECT * FROM grade_categories WHERE course_id = ? ORDER BY id", GradeCategoryRepository::map, courseId);
    }

    public Optional<GradeCategory> findById(long id) {
        return db.queryOne("SELECT * FROM grade_categories WHERE id = ?", GradeCategoryRepository::map, id);
    }

    public GradeCategory save(GradeCategory g) {
        if (g.getId() == null) {
            g.setId(db.insert("INSERT INTO grade_categories(course_id, name, weight) VALUES (?,?,?)",
                    g.getCourseId(), g.getName(), g.getWeight()));
        } else {
            db.update("UPDATE grade_categories SET name=?, weight=? WHERE id=?", g.getName(), g.getWeight(), g.getId());
        }
        return g;
    }

    public void delete(long id) { db.update("DELETE FROM grade_categories WHERE id = ?", id); }

    static GradeCategory map(ResultSet rs) throws SQLException {
        GradeCategory g = new GradeCategory();
        g.setId(rs.getLong("id"));
        g.setCourseId(rs.getLong("course_id"));
        g.setName(rs.getString("name"));
        g.setWeight(rs.getDouble("weight"));
        return g;
    }
}
