package com.studyhub;

import com.studyhub.util.DateUtil;
import com.studyhub.util.DurationUtil;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.*;

class ParsingTest {
    @Test
    void dates() {
        assertEquals(LocalDate.of(2026, 3, 5), DateUtil.parseDate("3/5/2026"));
        assertEquals(LocalDate.of(2026, 3, 5), DateUtil.parseDate("2026-03-05"));
        assertNull(DateUtil.parseDate("  "));
        assertThrows(IllegalArgumentException.class, () -> DateUtil.parseDate("13/45/2026"));
        assertThrows(IllegalArgumentException.class, () -> DateUtil.parseDate("2/30/2026"));
        assertThrows(IllegalArgumentException.class, () -> DateUtil.parseDate("soon"));
        assertEquals(LocalDate.now().plusDays(1), DateUtil.parseDate("tomorrow"));
    }

    @Test
    void times() {
        assertEquals(LocalTime.of(15, 30), DateUtil.parseTime("3:30 PM"));
        assertEquals(LocalTime.of(15, 30), DateUtil.parseTime("15:30"));
        assertEquals(LocalTime.of(14, 0), DateUtil.parseTime("2pm"));
        assertEquals(LocalTime.of(9, 5), DateUtil.parseTime("9:05 am"));
        assertThrows(IllegalArgumentException.class, () -> DateUtil.parseTime("25:00"));
    }

    @Test
    void durations() {
        assertEquals(90, DurationUtil.parseMinutes("90"));
        assertEquals(90, DurationUtil.parseMinutes("1h 30m"));
        assertEquals(90, DurationUtil.parseMinutes("1.5h"));
        assertEquals(45, DurationUtil.parseMinutes("45 min"));
        assertEquals(120, DurationUtil.parseMinutes("2 hours"));
        assertNull(DurationUtil.parseMinutes(""));
        assertThrows(IllegalArgumentException.class, () -> DurationUtil.parseMinutes("a while"));
        assertEquals("1h 30m", DurationUtil.format(90));
    }
}
