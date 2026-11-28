package com.studyhub.repository;

import com.studyhub.model.Event;
import com.studyhub.model.EventType;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public class EventRepository {
    private static final String ORDER = " ORDER BY event_date, start_time IS NULL, start_time, title COLLATE NOCASE";
    private final Database db;

    public EventRepository(Database db) { this.db = db; }

    public List<Event> findAll() { return db.query("SELECT * FROM events" + ORDER, EventRepository::map); }

    public Optional<Event> findById(long id) {
        return db.queryOne("SELECT * FROM events WHERE id = ?", EventRepository::map, id);
    }

    public List<Event> findByActivity(long activityId) {
        return db.query("SELECT * FROM events WHERE activity_id = ?" + ORDER, EventRepository::map, activityId);
    }

    public List<Event> findBetween(LocalDate from, LocalDate to) {
        return db.query("SELECT * FROM events WHERE event_date >= ? AND event_date <= ?" + ORDER, EventRepository::map, from, to);
    }

    public List<Event> search(String q) {
        String like = "%" + q + "%";
        return db.query("SELECT * FROM events WHERE title LIKE ? ESCAPE '\\' OR description LIKE ? ESCAPE '\\' OR location LIKE ? ESCAPE '\\' OR notes LIKE ? ESCAPE '\\'" + ORDER,
                EventRepository::map, like, like, like, like);
    }

    public boolean existsDuplicate(Event e) {
        return db.queryLong("SELECT COUNT(*) FROM events WHERE title = ? COLLATE NOCASE AND event_date = ? AND "
                        + "IFNULL(start_time,'') = IFNULL(?,'') AND IFNULL(activity_id,-1) = IFNULL(?,-1) AND id <> ?",
                e.getTitle(), e.getDate(), e.getStartTime(), e.getActivityId(), e.getId() == null ? -1 : e.getId()) > 0;
    }

    public Event save(Event e) {
        if (e.getId() == null) {
            if (e.getCreatedAt() == null) e.setCreatedAt(LocalDateTime.now());
            e.setId(db.insert("""
                    INSERT INTO events(activity_id, title, description, type, event_date, start_time, end_time, location, notes, created_at)
                    VALUES (?,?,?,?,?,?,?,?,?,?)""",
                    e.getActivityId(), e.getTitle(), e.getDescription(), e.getType(), e.getDate(), e.getStartTime(),
                    e.getEndTime(), e.getLocation(), e.getNotes(), e.getCreatedAt()));
        } else {
            db.update("""
                    UPDATE events SET activity_id=?, title=?, description=?, type=?, event_date=?, start_time=?, end_time=?,
                      location=?, notes=? WHERE id=?""",
                    e.getActivityId(), e.getTitle(), e.getDescription(), e.getType(), e.getDate(), e.getStartTime(),
                    e.getEndTime(), e.getLocation(), e.getNotes(), e.getId());
        }
        return e;
    }

    public void delete(long id) { db.update("DELETE FROM events WHERE id = ?", id); }

    public int countByActivity(long activityId) {
        return (int) db.queryLong("SELECT COUNT(*) FROM events WHERE activity_id = ?", activityId);
    }

    static Event map(ResultSet rs) throws SQLException {
        Event e = new Event();
        e.setId(rs.getLong("id"));
        e.setActivityId(Rows.longOrNull(rs, "activity_id"));
        e.setTitle(rs.getString("title"));
        e.setDescription(rs.getString("description"));
        e.setType(EventType.parse(rs.getString("type")));
        e.setDate(Rows.date(rs, "event_date"));
        e.setStartTime(Rows.time(rs, "start_time"));
        e.setEndTime(Rows.time(rs, "end_time"));
        e.setLocation(rs.getString("location"));
        e.setNotes(rs.getString("notes"));
        e.setCreatedAt(Rows.dateTime(rs, "created_at"));
        return e;
    }
}
