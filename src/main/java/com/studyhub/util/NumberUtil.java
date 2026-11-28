package com.studyhub.util;

import java.util.Locale;

public final class NumberUtil {
    private NumberUtil() {}

    /** Formats 10.0 as "10" and 9.5 as "9.5". */
    public static String trim(Double d) {
        if (d == null) return "—";
        if (Math.abs(d - Math.rint(d)) < 1e-9) return String.valueOf((long) Math.rint(d));
        return String.format(Locale.US, "%.2f", d).replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    public static String percent(Double p) {
        if (p == null) return "—";
        return String.format(Locale.US, "%.1f%%", p);
    }

    public static Double parseOptional(String text, String field) {
        if (text == null || text.isBlank()) return null;
        try {
            return Double.parseDouble(text.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(field + " must be a number");
        }
    }
}
