package com.studyhub.repository;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

public class SettingsRepository {
    private final Database db;

    public SettingsRepository(Database db) { this.db = db; }

    public Optional<String> get(String key) {
        return db.queryOne("SELECT value FROM settings WHERE key = ?", rs -> rs.getString(1), key);
    }

    public void put(String key, String value) {
        db.update("INSERT INTO settings(key, value) VALUES (?, ?) ON CONFLICT(key) DO UPDATE SET value = excluded.value", key, value);
    }

    public Map<String, String> all() {
        Map<String, String> m = new LinkedHashMap<>();
        db.query("SELECT key, value FROM settings ORDER BY key", rs -> {
            m.put(rs.getString(1), rs.getString(2));
            return null;
        });
        return m;
    }
}
