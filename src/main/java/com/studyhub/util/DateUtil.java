package com.studyhub.util;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Locale;

/** Date/time parsing, formatting and relative-description helpers. */
public final class DateUtil {
    private DateUtil() {}

    public static final DateTimeFormatter SHORT = DateTimeFormatter.ofPattern("MMM d", Locale.US);
    public static final DateTimeFormatter MEDIUM = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US);
    public static final DateTimeFormatter LONG = DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy", Locale.US);
    public static final DateTimeFormatter MONTH_YEAR = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US);
    public static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("h:mm a", Locale.US);
    public static final DateTimeFormatter INPUT_DATE = DateTimeFormatter.ofPattern("MM/dd/uuuu", Locale.US)
            .withResolverStyle(ResolverStyle.STRICT);

    private static final List<DateTimeFormatter> DATE_INPUTS = List.of(
            DateTimeFormatter.ofPattern("M/d/uuuu", Locale.US).withResolverStyle(ResolverStyle.STRICT),
            DateTimeFormatter.ofPattern("uuuu-MM-dd", Locale.US).withResolverStyle(ResolverStyle.STRICT),
            DateTimeFormatter.ofPattern("M-d-uuuu", Locale.US).withResolverStyle(ResolverStyle.STRICT),
            DateTimeFormatter.ofPattern("M/d/uu", Locale.US).withResolverStyle(ResolverStyle.STRICT));

    private static final List<DateTimeFormatter> TIME_INPUTS = List.of(
            DateTimeFormatter.ofPattern("H:mm", Locale.US),
            DateTimeFormatter.ofPattern("h:mm a", Locale.US),
            DateTimeFormatter.ofPattern("h:mma", Locale.US),
            DateTimeFormatter.ofPattern("h a", Locale.US),
            DateTimeFormatter.ofPattern("ha", Locale.US),
            DateTimeFormatter.ofPattern("H", Locale.US));

    /** Parses user-entered dates in several formats. Returns null for blank input. */
    public static LocalDate parseDate(String text) {
        if (text == null || text.isBlank()) return null;
        String t = text.trim();
        String lower = t.toLowerCase(Locale.ROOT);
        LocalDate today = LocalDate.now();
        switch (lower) {
            case "today": return today;
            case "tomorrow": case "tmr": return today.plusDays(1);
            case "yesterday": return today.minusDays(1);
            default: break;
        }
        for (DateTimeFormatter f : DATE_INPUTS) {
            try { return LocalDate.parse(t, f); } catch (DateTimeParseException ignored) { }
        }
        throw new IllegalArgumentException("Invalid date: \"" + text + "\" (use MM/DD/YYYY)");
    }

    /** Parses times like "14:30", "2:30 PM", "2pm". Returns null for blank input. */
    public static LocalTime parseTime(String text) {
        if (text == null || text.isBlank()) return null;
        String t = text.trim().toUpperCase(Locale.ROOT).replace(".", "");
        for (DateTimeFormatter f : TIME_INPUTS) {
            try { return LocalTime.parse(t, f); } catch (DateTimeParseException ignored) { }
        }
        throw new IllegalArgumentException("Invalid time: \"" + text + "\" (e.g. 3:30 PM or 15:30)");
    }

    public static String formatTime(LocalTime t) { return t == null ? "" : TIME.format(t); }

    public static String formatInputDate(LocalDate d) { return d == null ? "" : INPUT_DATE.format(d); }

    /** True when a due date (+optional time) is strictly in the past relative to {@code now}. */
    public static boolean isPast(LocalDate date, LocalTime time, LocalDateTime now) {
        if (date == null) return false;
        if (time == null) return date.isBefore(now.toLocalDate());
        return LocalDateTime.of(date, time).isBefore(now);
    }

    /** "Today", "Tomorrow", "Yesterday", "In 3 days", "2 days ago", or a short date. */
    public static String relative(LocalDate date) {
        if (date == null) return "No date";
        long d = ChronoUnit.DAYS.between(LocalDate.now(), date);
        if (d == 0) return "Today";
        if (d == 1) return "Tomorrow";
        if (d == -1) return "Yesterday";
        if (d > 1 && d < 7) return date.getDayOfWeek().getDisplayName(java.time.format.TextStyle.FULL, Locale.US);
        if (d < 0 && d > -14) return (-d) + " days ago";
        if (date.getYear() == LocalDate.now().getYear()) return SHORT.format(date);
        return DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US).format(date);
    }

    public static String relativeWithTime(LocalDate date, LocalTime time) {
        String r = relative(date);
        return time == null ? r : r + " · " + formatTime(time);
    }

    public static LocalDate startOfWeek(LocalDate d, DayOfWeek firstDay) {
        return d.with(TemporalAdjusters.previousOrSame(firstDay));
    }

    public static String greeting(LocalTime now) {
        int h = now.getHour();
        if (h < 5) return "Working late";
        if (h < 12) return "Good morning";
        if (h < 17) return "Good afternoon";
        return "Good evening";
    }
}
