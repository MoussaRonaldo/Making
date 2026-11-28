package com.studyhub.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** Null-safe column readers for SQLite's loosely typed values. */
final class Rows {
    private Rows() {}

    static Long longOrNull(ResultSet rs, String col) throws SQLException {
        long v = rs.getLong(col);
        return rs.wasNull() ? null : v;
    }

    static Integer intOrNull(ResultSet rs, String col) throws SQLException {
        int v = rs.getInt(col);
        return rs.wasNull() ? null : v;
    }

    static Double doubleOrNull(ResultSet rs, String col) throws SQLException {
        double v = rs.getDouble(col);
        return rs.wasNull() ? null : v;
    }

    static boolean bool(ResultSet rs, String col) throws SQLException {
        return rs.getInt(col) != 0;
    }

    static LocalDate date(ResultSet rs, String col) throws SQLException {
        String s = rs.getString(col);
        return s == null || s.isBlank() ? null : LocalDate.parse(s);
    }

    static LocalTime time(ResultSet rs, String col) throws SQLException {
        String s = rs.getString(col);
        return s == null || s.isBlank() ? null : LocalTime.parse(s);
    }

    static LocalDateTime dateTime(ResultSet rs, String col) throws SQLException {
        String s = rs.getString(col);
        return s == null || s.isBlank() ? null : LocalDateTime.parse(s);
    }
}
