package com.studyhub.util;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Parses and formats durations expressed in minutes ("90", "1h 30m", "1.5h", "45 min"). */
public final class DurationUtil {
    private DurationUtil() {}

    private static final Pattern HM = Pattern.compile("^(?:(\\d+(?:\\.\\d+)?)\\s*h(?:ours?|rs?)?)?\\s*(?:(\\d+)\\s*m(?:in(?:utes?)?)?)?$");

    public static Integer parseMinutes(String text) {
        if (text == null || text.isBlank()) return null;
        String t = text.trim().toLowerCase(Locale.ROOT);
        if (t.matches("\\d+")) return Integer.parseInt(t);
        Matcher m = HM.matcher(t);
        if (m.matches() && (m.group(1) != null || m.group(2) != null)) {
            double hours = m.group(1) == null ? 0 : Double.parseDouble(m.group(1));
            int mins = m.group(2) == null ? 0 : Integer.parseInt(m.group(2));
            return (int) Math.round(hours * 60) + mins;
        }
        throw new IllegalArgumentException("Invalid duration: \"" + text + "\" (e.g. 45, 1h 30m, 1.5h)");
    }

    public static String format(Integer minutes) {
        if (minutes == null || minutes <= 0) return "";
        int h = minutes / 60, m = minutes % 60;
        if (h == 0) return m + "m";
        if (m == 0) return h + "h";
        return h + "h " + m + "m";
    }
}
