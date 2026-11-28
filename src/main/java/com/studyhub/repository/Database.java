package com.studyhub.repository;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Thin JDBC wrapper around a single SQLite connection (appropriate for a single-user desktop app).
 * All access is synchronized; transactions are re-entrant. Foreign keys are enforced.
 */
public class Database implements AutoCloseable {
    private final Connection connection;
    private final String url;
    private int txDepth = 0;

    public Database(Path file) {
        this("jdbc:sqlite:" + file.toAbsolutePath());
    }

    private Database(String url) {
        this.url = url;
        try {
            this.connection = DriverManager.getConnection(url);
            try (Statement st = connection.createStatement()) {
                st.execute("PRAGMA foreign_keys = ON");
                st.execute("PRAGMA busy_timeout = 5000");
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not open database (" + url + "): " + e.getMessage(), e);
        }
        Migrations.migrate(this);
    }

    public static Database inMemory() { return new Database("jdbc:sqlite::memory:"); }

    public String getUrl() { return url; }

    Connection connection() { return connection; }

    public synchronized <T> List<T> query(String sql, RowMapper<T> mapper, Object... params) {
        try (PreparedStatement ps = prepare(sql, params); ResultSet rs = ps.executeQuery()) {
            List<T> out = new ArrayList<>();
            while (rs.next()) out.add(mapper.map(rs));
            return out;
        } catch (SQLException e) {
            throw new DataAccessException("Query failed: " + e.getMessage(), e);
        }
    }

    public <T> Optional<T> queryOne(String sql, RowMapper<T> mapper, Object... params) {
        List<T> list = query(sql, mapper, params);
        return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
    }

    public long queryLong(String sql, Object... params) {
        return queryOne(sql, rs -> rs.getLong(1), params).orElse(0L);
    }

    public synchronized int update(String sql, Object... params) {
        try (PreparedStatement ps = prepare(sql, params)) {
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw translate(e);
        }
    }

    /** Executes an INSERT and returns the generated row id. */
    public synchronized long insert(String sql, Object... params) {
        try (PreparedStatement ps = prepare(sql, params)) {
            ps.executeUpdate();
            try (Statement st = connection.createStatement(); ResultSet rs = st.executeQuery("SELECT last_insert_rowid()")) {
                return rs.next() ? rs.getLong(1) : -1;
            }
        } catch (SQLException e) {
            throw translate(e);
        }
    }

    public synchronized void execute(String sql) {
        try (Statement st = connection.createStatement()) {
            st.execute(sql);
        } catch (SQLException e) {
            throw translate(e);
        }
    }

    @FunctionalInterface
    public interface SqlWork { void run() throws Exception; }

    /** Runs work atomically. Nested calls join the outer transaction. */
    public synchronized void inTransaction(SqlWork work) {
        boolean outer = txDepth == 0;
        try {
            if (outer) connection.setAutoCommit(false);
            txDepth++;
            work.run();
            txDepth--;
            if (outer) {
                connection.commit();
                connection.setAutoCommit(true);
            }
        } catch (Exception e) {
            txDepth = Math.max(0, txDepth - 1);
            if (outer) {
                try {
                    connection.rollback();
                    connection.setAutoCommit(true);
                } catch (SQLException rollbackError) {
                    e.addSuppressed(rollbackError);
                }
            }
            if (e instanceof RuntimeException re) throw re;
            throw new DataAccessException("Transaction failed: " + e.getMessage(), e);
        }
    }

    private PreparedStatement prepare(String sql, Object... params) throws SQLException {
        PreparedStatement ps = connection.prepareStatement(sql);
        for (int i = 0; i < params.length; i++) ps.setObject(i + 1, toSql(params[i]));
        return ps;
    }

    static Object toSql(Object v) {
        if (v == null) return null;
        if (v instanceof LocalDate d) return d.toString();
        if (v instanceof LocalTime t) return t.truncatedTo(ChronoUnit.MINUTES).toString();
        if (v instanceof LocalDateTime dt) return dt.truncatedTo(ChronoUnit.SECONDS).toString();
        if (v instanceof Enum<?> e) return e.name();
        if (v instanceof Boolean b) return b ? 1 : 0;
        return v;
    }

    private DataAccessException translate(SQLException e) {
        String msg = e.getMessage() == null ? "" : e.getMessage();
        if (msg.contains("UNIQUE constraint failed")) {
            return new DataAccessException("A record with the same name already exists.", e);
        }
        if (msg.contains("FOREIGN KEY constraint failed")) {
            return new DataAccessException("The referenced record no longer exists.", e);
        }
        if (msg.contains("NOT NULL constraint failed")) {
            return new DataAccessException("A required field is missing.", e);
        }
        return new DataAccessException("Database error: " + msg, e);
    }

    @Override
    public synchronized void close() {
        try {
            connection.close();
        } catch (SQLException ignored) {
            // closing on shutdown; nothing useful to do
        }
    }
}
