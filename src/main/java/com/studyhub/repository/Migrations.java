package com.studyhub.repository;

import java.util.List;

/**
 * Versioned schema migrations. Each entry upgrades the schema by one version inside a transaction.
 * Never edit a released migration; append a new one instead.
 */
public final class Migrations {
    private Migrations() {}

    private static final List<List<String>> STEPS = List.of(
            // v1 — core schema
            List.of(
                    """
                    CREATE TABLE courses (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        name TEXT NOT NULL,
                        teacher TEXT,
                        description TEXT,
                        room TEXT,
                        color TEXT,
                        grading_mode TEXT NOT NULL DEFAULT 'POINTS',
                        created_at TEXT
                    )""",
                    "CREATE UNIQUE INDEX ux_courses_name ON courses(name COLLATE NOCASE)",
                    """
                    CREATE TABLE grade_categories (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        course_id INTEGER NOT NULL REFERENCES courses(id) ON DELETE CASCADE,
                        name TEXT NOT NULL,
                        weight REAL NOT NULL DEFAULT 0
                    )""",
                    """
                    CREATE TABLE assignments (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        course_id INTEGER NOT NULL REFERENCES courses(id) ON DELETE CASCADE,
                        category_id INTEGER REFERENCES grade_categories(id) ON DELETE SET NULL,
                        title TEXT NOT NULL,
                        description TEXT,
                        type TEXT NOT NULL DEFAULT 'HOMEWORK',
                        due_date TEXT,
                        due_time TEXT,
                        points_possible REAL,
                        points_earned REAL,
                        status TEXT NOT NULL DEFAULT 'NOT_COMPLETED',
                        priority TEXT NOT NULL DEFAULT 'MEDIUM',
                        estimated_minutes INTEGER,
                        actual_minutes INTEGER,
                        notes TEXT,
                        completed_at TEXT,
                        graded_at TEXT,
                        created_at TEXT
                    )""",
                    """
                    CREATE TABLE activities (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        name TEXT NOT NULL,
                        role TEXT,
                        description TEXT,
                        notes TEXT,
                        color TEXT,
                        created_at TEXT
                    )""",
                    "CREATE UNIQUE INDEX ux_activities_name ON activities(name COLLATE NOCASE)",
                    """
                    CREATE TABLE events (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        activity_id INTEGER REFERENCES activities(id) ON DELETE CASCADE,
                        title TEXT NOT NULL,
                        description TEXT,
                        type TEXT NOT NULL DEFAULT 'EVENT',
                        event_date TEXT NOT NULL,
                        start_time TEXT,
                        end_time TEXT,
                        location TEXT,
                        notes TEXT,
                        created_at TEXT
                    )""",
                    """
                    CREATE TABLE tasks (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        parent_id INTEGER REFERENCES tasks(id) ON DELETE CASCADE,
                        activity_id INTEGER REFERENCES activities(id) ON DELETE CASCADE,
                        course_id INTEGER REFERENCES courses(id) ON DELETE SET NULL,
                        assignment_id INTEGER REFERENCES assignments(id) ON DELETE CASCADE,
                        title TEXT NOT NULL,
                        description TEXT,
                        category TEXT NOT NULL DEFAULT 'PERSONAL',
                        is_project INTEGER NOT NULL DEFAULT 0,
                        due_date TEXT,
                        due_time TEXT,
                        priority TEXT NOT NULL DEFAULT 'MEDIUM',
                        estimated_minutes INTEGER,
                        actual_minutes INTEGER,
                        completed INTEGER NOT NULL DEFAULT 0,
                        completed_at TEXT,
                        notes TEXT,
                        recurrence TEXT NOT NULL DEFAULT 'NONE',
                        recurrence_interval INTEGER NOT NULL DEFAULT 1,
                        recurrence_spawned INTEGER NOT NULL DEFAULT 0,
                        sort_order INTEGER NOT NULL DEFAULT 0,
                        created_at TEXT
                    )""",
                    "CREATE TABLE settings (key TEXT PRIMARY KEY, value TEXT)"
            ),
            // v2 — indexes for date-range queries used by the calendar and dashboard
            List.of(
                    "CREATE INDEX ix_assignments_due ON assignments(due_date)",
                    "CREATE INDEX ix_assignments_course ON assignments(course_id)",
                    "CREATE INDEX ix_events_date ON events(event_date)",
                    "CREATE INDEX ix_events_activity ON events(activity_id)",
                    "CREATE INDEX ix_tasks_due ON tasks(due_date)",
                    "CREATE INDEX ix_tasks_parent ON tasks(parent_id)",
                    "CREATE INDEX ix_tasks_activity ON tasks(activity_id)",
                    "CREATE INDEX ix_tasks_assignment ON tasks(assignment_id)"
            )
    );

    /** Tables in dependency order (parents first) — used by backup/restore. */
    public static final List<String> TABLES = List.of(
            "courses", "grade_categories", "assignments", "activities", "events", "tasks", "settings");

    public static int latestVersion() { return STEPS.size(); }

    public static void migrate(Database db) {
        db.execute("CREATE TABLE IF NOT EXISTS schema_version (version INTEGER NOT NULL)");
        if (db.queryLong("SELECT COUNT(*) FROM schema_version") == 0) {
            db.update("INSERT INTO schema_version(version) VALUES (0)");
        }
        int current = (int) db.queryLong("SELECT version FROM schema_version");
        if (current > latestVersion()) {
            throw new DataAccessException("Database was created by a newer version of StudyHub (schema v"
                    + current + "). Please update the application.");
        }
        for (int v = current; v < latestVersion(); v++) {
            final int target = v + 1;
            List<String> step = STEPS.get(v);
            db.inTransaction(() -> {
                for (String sql : step) db.execute(sql);
                db.update("UPDATE schema_version SET version = ?", target);
            });
        }
    }

    public static int currentVersion(Database db) {
        return (int) db.queryLong("SELECT version FROM schema_version");
    }
}
