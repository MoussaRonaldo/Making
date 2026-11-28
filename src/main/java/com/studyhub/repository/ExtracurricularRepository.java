package com.studyhub.repository;

import com.studyhub.model.Extracurricular;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public class ExtracurricularRepository {
    private final Database db;

    public ExtracurricularRepository(Database db) { this.db = db; }

    public List<Extracurricular> findAll() {
        return db.query("SELECT * FROM activities ORDER BY name COLLATE NOCASE", ExtracurricularRepository::map);
    }

    public Optional<Extracurricular> findById(long id) {
        return db.queryOne("SELECT * FROM activities WHERE id = ?", ExtracurricularRepository::map, id);
    }

    public Optional<Extracurricular> findByName(String name) {
        return db.queryOne("SELECT * FROM activities WHERE name = ? COLLATE NOCASE", ExtracurricularRepository::map, name);
    }

    public List<Extracurricular> search(String q) {
        String like = "%" + q + "%";
        return db.query("SELECT * FROM activities WHERE name LIKE ? ESCAPE '\\' OR description LIKE ? ESCAPE '\\' OR notes LIKE ? ESCAPE '\\' OR role LIKE ? ESCAPE '\\' ORDER BY name",
                ExtracurricularRepository::map, like, like, like, like);
    }

    public Extracurricular save(Extracurricular e) {
        if (e.getId() == null) {
            if (e.getCreatedAt() == null) e.setCreatedAt(LocalDateTime.now());
            e.setId(db.insert("INSERT INTO activities(name, role, description, notes, color, created_at) VALUES (?,?,?,?,?,?)",
                    e.getName(), e.getRole(), e.getDescription(), e.getNotes(), e.getColor(), e.getCreatedAt()));
        } else {
            db.update("UPDATE activities SET name=?, role=?, description=?, notes=?, color=? WHERE id=?",
                    e.getName(), e.getRole(), e.getDescription(), e.getNotes(), e.getColor(), e.getId());
        }
        return e;
    }

    public void delete(long id) { db.update("DELETE FROM activities WHERE id = ?", id); }

    static Extracurricular map(ResultSet rs) throws SQLException {
        Extracurricular e = new Extracurricular();
        e.setId(rs.getLong("id"));
        e.setName(rs.getString("name"));
        e.setRole(rs.getString("role"));
        e.setDescription(rs.getString("description"));
        e.setNotes(rs.getString("notes"));
        String color = rs.getString("color");
        e.setColor(color != null ? color : "#8e4ec6");
        e.setCreatedAt(Rows.dateTime(rs, "created_at"));
        return e;
    }
}
