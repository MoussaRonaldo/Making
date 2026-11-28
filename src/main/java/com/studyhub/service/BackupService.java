package com.studyhub.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.studyhub.model.Assignment;
import com.studyhub.model.Course;
import com.studyhub.repository.DataAccessException;
import com.studyhub.repository.Database;
import com.studyhub.repository.Migrations;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.ResultSetMetaData;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * JSON export/import of the complete database, raw database copies, automatic daily backups and CSV export.
 * The JSON format is a generic table dump so it automatically covers new columns added by migrations.
 */
public class BackupService {
    public static final String FORMAT = "studyhub-backup";
    private static final int KEEP_AUTO_BACKUPS = 10;

    private final Database db;
    private final SettingsService settings;
    private final CourseService courses;
    private final AssignmentService assignments;
    private final DataBus bus;
    private final Clock clock;
    private final ObjectMapper mapper = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);

    public BackupService(Database db, SettingsService settings, CourseService courses, AssignmentService assignments,
                         DataBus bus, Clock clock) {
        this.db = db;
        this.settings = settings;
        this.courses = courses;
        this.assignments = assignments;
        this.bus = bus;
        this.clock = clock;
    }

    public Map<String, Object> snapshot() {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("format", FORMAT);
        root.put("schemaVersion", Migrations.currentVersion(db));
        root.put("exportedAt", LocalDateTime.now(clock).withNano(0).toString());
        Map<String, Object> tables = new LinkedHashMap<>();
        for (String table : Migrations.TABLES) tables.put(table, dumpTable(table));
        root.put("tables", tables);
        return root;
    }

    private List<Map<String, Object>> dumpTable(String table) {
        return db.query("SELECT * FROM " + table, rs -> {
            ResultSetMetaData md = rs.getMetaData();
            Map<String, Object> row = new LinkedHashMap<>();
            for (int i = 1; i <= md.getColumnCount(); i++) row.put(md.getColumnName(i), rs.getObject(i));
            return row;
        });
    }

    public void exportJson(Path file) {
        try {
            Path parent = file.toAbsolutePath().getParent();
            if (parent != null) Files.createDirectories(parent);
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            mapper.writeValue(tmp.toFile(), snapshot());
            Files.move(tmp, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not write backup: " + e.getMessage(), e);
        }
    }

    /** Replaces ALL current data with the backup's contents. Atomic: on any error nothing changes. */
    public void importJson(Path file) {
        JsonNode root;
        try {
            root = mapper.readTree(file.toFile());
        } catch (IOException e) {
            throw new ValidationException("The file is not a valid StudyHub backup (unreadable JSON).");
        }
        if (root == null || !FORMAT.equals(root.path("format").asText()))
            throw new ValidationException("The file is not a StudyHub backup.");
        int version = root.path("schemaVersion").asInt(-1);
        if (version < 1 || version > Migrations.latestVersion())
            throw new ValidationException("Unsupported backup version " + version + ".");
        JsonNode tables = root.path("tables");
        if (!tables.isObject()) throw new ValidationException("Backup contains no tables.");

        db.inTransaction(() -> {
            db.execute("PRAGMA defer_foreign_keys = ON");
            List<String> reversed = new ArrayList<>(Migrations.TABLES);
            java.util.Collections.reverse(reversed);
            for (String t : reversed) db.update("DELETE FROM " + t);
            for (String t : Migrations.TABLES) {
                JsonNode rows = tables.path(t);
                if (!rows.isArray()) continue;
                List<String> allowed = columns(t);
                for (JsonNode row : rows) insertRow(t, row, allowed);
            }
        });
        bus.publish(DataBus.Topic.ALL);
    }

    private List<String> columns(String table) {
        return db.query("PRAGMA table_info(" + table + ")", rs -> rs.getString("name"));
    }

    private void insertRow(String table, JsonNode row, List<String> allowed) {
        List<String> cols = new ArrayList<>();
        List<Object> vals = new ArrayList<>();
        Iterator<Map.Entry<String, JsonNode>> it = row.fields();
        while (it.hasNext()) {
            Map.Entry<String, JsonNode> f = it.next();
            if (!allowed.contains(f.getKey())) continue; // ignore unknown columns safely
            cols.add(f.getKey());
            JsonNode v = f.getValue();
            vals.add(v.isNull() ? null : v.isIntegralNumber() ? (Object) v.asLong() : v.isNumber() ? (Object) v.asDouble()
                    : v.isBoolean() ? (Object) (v.asBoolean() ? 1 : 0) : v.asText());
        }
        if (cols.isEmpty()) return;
        String sql = "INSERT INTO " + table + "(" + String.join(",", cols) + ") VALUES ("
                + String.join(",", java.util.Collections.nCopies(cols.size(), "?")) + ")";
        db.update(sql, vals.toArray());
    }

    /** Writes a consistent copy of the SQLite database file. */
    public void exportDatabaseCopy(Path file) {
        try {
            Files.deleteIfExists(file);
            db.update("VACUUM INTO ?", file.toAbsolutePath().toString());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (DataAccessException e) {
            throw new DataAccessException("Could not copy database: " + e.getMessage(), e);
        }
    }

    /** Creates at most one automatic JSON backup per day in {@code dir}, keeping the newest 10. */
    public Path autoBackup(Path dir) {
        LocalDate today = LocalDate.now(clock);
        LocalDate last = settings.getLastAutoBackup();
        if (!settings.isAutoBackup() || (last != null && !last.isBefore(today))) return null;
        Path file = dir.resolve("auto-" + today + ".json");
        exportJson(file);
        settings.setLastAutoBackup(today);
        prune(dir);
        return file;
    }

    private void prune(Path dir) {
        try (Stream<Path> s = Files.list(dir)) {
            List<Path> autos = s.filter(p -> p.getFileName().toString().startsWith("auto-") && p.toString().endsWith(".json"))
                    .sorted(Comparator.comparing(Path::getFileName).reversed()).toList();
            for (int i = KEEP_AUTO_BACKUPS; i < autos.size(); i++) Files.deleteIfExists(autos.get(i));
        } catch (IOException ignored) {
            // pruning is best-effort
        }
    }

    public List<Path> listBackups(Path dir) {
        try (Stream<Path> s = Files.list(dir)) {
            return s.filter(p -> p.toString().endsWith(".json"))
                    .sorted(Comparator.comparing((Path p) -> p.toFile().lastModified()).reversed()).toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    public String timestampedName(String prefix, String ext) {
        return prefix + "-" + LocalDateTime.now(clock).format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + "." + ext;
    }

    /** Spreadsheet-friendly export of all assignments and grades. */
    public void exportAssignmentsCsv(Path file) {
        Map<Long, Course> cs = courses.byId();
        try (Writer w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            w.write("Class,Title,Type,Due date,Due time,Status,Points earned,Points possible,Percent,Priority,Estimated minutes\n");
            for (Assignment a : assignments.list()) {
                Course c = cs.get(a.getCourseId());
                Double pct = a.getPercent();
                w.write(String.join(",",
                        csv(c == null ? "" : c.getName()), csv(a.getTitle()), csv(a.getType().getLabel()),
                        a.getDueDate() == null ? "" : a.getDueDate().toString(),
                        a.getDueTime() == null ? "" : a.getDueTime().toString(),
                        csv(a.getStatus().getLabel()),
                        a.getPointsEarned() == null ? "" : String.valueOf(a.getPointsEarned()),
                        a.getPointsPossible() == null ? "" : String.valueOf(a.getPointsPossible()),
                        pct == null ? "" : String.format(java.util.Locale.US, "%.2f", pct),
                        a.getPriority().getLabel(),
                        a.getEstimatedMinutes() == null ? "" : String.valueOf(a.getEstimatedMinutes())));
                w.write("\n");
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Could not write CSV: " + e.getMessage(), e);
        }
    }

    private static String csv(String s) {
        if (s == null) return "";
        if (s.contains(",") || s.contains("\"") || s.contains("\n")) return "\"" + s.replace("\"", "\"\"") + "\"";
        return s;
    }

    /** Permanently removes every record (settings are kept). */
    public void deleteAllData() {
        db.inTransaction(() -> {
            List<String> reversed = new ArrayList<>(Migrations.TABLES);
            java.util.Collections.reverse(reversed);
            for (String t : reversed) if (!t.equals("settings")) db.update("DELETE FROM " + t);
        });
        bus.publish(DataBus.Topic.ALL);
    }
}
