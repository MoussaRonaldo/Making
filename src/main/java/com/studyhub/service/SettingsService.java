package com.studyhub.service;

import com.studyhub.repository.SettingsRepository;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Map;

/** Typed access to user preferences stored in the settings table. */
public class SettingsService {
    public enum Theme { LIGHT, DARK }

    public static final String THEME = "theme";
    public static final String MISSING_AS_ZERO = "grades.missingAsZero";
    public static final String STARTUP_REMINDERS = "reminders.onStartup";
    public static final String WEEK_START = "calendar.weekStart";
    public static final String UPCOMING_DAYS = "dashboard.upcomingDays";
    public static final String LAST_AUTO_BACKUP = "backup.lastAuto";
    public static final String AUTO_BACKUP = "backup.auto";
    public static final String STUDENT_NAME = "profile.name";

    private final SettingsRepository repo;
    private final DataBus bus;

    public SettingsService(SettingsRepository repo, DataBus bus) {
        this.repo = repo;
        this.bus = bus;
    }

    public Theme getTheme() {
        return repo.get(THEME).map(v -> "DARK".equals(v) ? Theme.DARK : Theme.LIGHT).orElse(Theme.LIGHT);
    }

    public void setTheme(Theme t) { put(THEME, t.name()); }

    /** When true, overdue not-completed work counts as 0 points. Ungraded completed work never does. */
    public boolean isMissingAsZero() { return bool(MISSING_AS_ZERO, false); }
    public void setMissingAsZero(boolean v) { put(MISSING_AS_ZERO, String.valueOf(v)); }

    public boolean isStartupReminders() { return bool(STARTUP_REMINDERS, true); }
    public void setStartupReminders(boolean v) { put(STARTUP_REMINDERS, String.valueOf(v)); }

    public boolean isAutoBackup() { return bool(AUTO_BACKUP, true); }
    public void setAutoBackup(boolean v) { put(AUTO_BACKUP, String.valueOf(v)); }

    public DayOfWeek getWeekStart() {
        return repo.get(WEEK_START).map(v -> "MONDAY".equals(v) ? DayOfWeek.MONDAY : DayOfWeek.SUNDAY).orElse(DayOfWeek.SUNDAY);
    }
    public void setWeekStart(DayOfWeek d) { put(WEEK_START, d == DayOfWeek.MONDAY ? "MONDAY" : "SUNDAY"); }

    public int getUpcomingDays() {
        try {
            return Math.max(1, Math.min(60, Integer.parseInt(repo.get(UPCOMING_DAYS).orElse("14"))));
        } catch (NumberFormatException e) {
            return 14;
        }
    }
    public void setUpcomingDays(int d) { put(UPCOMING_DAYS, String.valueOf(Math.max(1, Math.min(60, d)))); }

    public String getStudentName() { return repo.get(STUDENT_NAME).orElse(""); }
    public void setStudentName(String n) { put(STUDENT_NAME, n == null ? "" : n.trim()); }

    public LocalDate getLastAutoBackup() {
        return repo.get(LAST_AUTO_BACKUP).filter(s -> !s.isBlank()).map(LocalDate::parse).orElse(null);
    }
    public void setLastAutoBackup(LocalDate d) { repo.put(LAST_AUTO_BACKUP, d.toString()); }

    public Map<String, String> all() { return repo.all(); }

    private boolean bool(String key, boolean def) {
        return repo.get(key).map(Boolean::parseBoolean).orElse(def);
    }

    private void put(String key, String value) {
        repo.put(key, value);
        bus.publish(DataBus.Topic.SETTINGS);
    }
}
