package com.studyhub.service;

import com.studyhub.model.CalendarEntry;
import com.studyhub.model.Course;
import com.studyhub.model.GradeSummary;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Read-side queries backing the Dashboard and Weekly Overview. */
public class DashboardService {
    public enum Filter {
        TODAY("Today"), UPCOMING("Upcoming"), THIS_WEEK("This week"), OVERDUE("Overdue"), COMPLETED("Completed"), ALL("All");
        private final String label;
        Filter(String label) { this.label = label; }
        public String getLabel() { return label; }
    }

    public record DayLoad(LocalDate date, int minutes, int count, int unestimated) {}

    public record CourseGrade(Course course, GradeSummary summary) {}

    public record WeekOverview(LocalDate start, Map<LocalDate, List<CalendarEntry>> byDay, List<CalendarEntry> tests,
                               List<CalendarEntry> events, List<CalendarEntry> incomplete, List<CalendarEntry> completed,
                               int totalMinutes) {}

    private final CalendarService calendar;
    private final CourseService courses;
    private final GradeService grades;
    private final SettingsService settings;
    private final Clock clock;

    public DashboardService(CalendarService calendar, CourseService courses, GradeService grades, SettingsService settings, Clock clock) {
        this.calendar = calendar;
        this.courses = courses;
        this.grades = grades;
        this.settings = settings;
        this.clock = clock;
    }

    public LocalDate today() { return LocalDate.now(clock); }

    public LocalDate weekStart(LocalDate d) { return com.studyhub.util.DateUtil.startOfWeek(d, settings.getWeekStart()); }

    public List<CalendarEntry> filtered(Filter f) {
        LocalDate today = today();
        return switch (f) {
            case TODAY -> merge(calendar.overdue(), calendar.entriesOn(today));
            case UPCOMING -> calendar.entries(today.plusDays(1), today.plusDays(settings.getUpcomingDays())).stream()
                    .filter(e -> !e.isCompleted()).toList();
            case THIS_WEEK -> {
                LocalDate ws = weekStart(today);
                yield calendar.entries(ws, ws.plusDays(6));
            }
            case OVERDUE -> calendar.overdue();
            case COMPLETED -> calendar.completedSince(LocalDateTime.now(clock).minusDays(14));
            case ALL -> merge(calendar.overdue(), calendar.entries(today.minusDays(7), today.plusDays(60)));
        };
    }

    private static List<CalendarEntry> merge(List<CalendarEntry> a, List<CalendarEntry> b) {
        Set<CalendarEntry> s = new LinkedHashSet<>(a);
        s.addAll(b);
        return new ArrayList<>(s);
    }

    public List<CalendarEntry> tomorrow() { return calendar.entriesOn(today().plusDays(1)); }

    public List<CalendarEntry> upcomingTests() {
        LocalDate t = today();
        return calendar.entries(t, t.plusDays(Math.max(14, settings.getUpcomingDays()))).stream()
                .filter(e -> e.getKind() == com.studyhub.model.EntryKind.TEST && !e.isCompleted()).toList();
    }

    public List<CalendarEntry> upcomingEvents() {
        LocalDate t = today();
        return calendar.entries(t, t.plusDays(Math.max(14, settings.getUpcomingDays()))).stream()
                .filter(e -> e.getKind().isEvent() && !e.isCompleted()).toList();
    }

    public List<CalendarEntry> recentlyCompleted(int limit) {
        return calendar.completedSince(LocalDateTime.now(clock).minusDays(7)).stream().limit(limit).toList();
    }

    public List<CalendarEntry> overdue() { return calendar.overdue(); }

    /** Estimated minutes of unfinished work due on each of the 7 days starting at {@code start}. */
    public List<DayLoad> workload(LocalDate start) {
        Map<LocalDate, List<CalendarEntry>> m = calendar.byDate(start, start.plusDays(6));
        List<DayLoad> out = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            LocalDate d = start.plusDays(i);
            int minutes = 0, count = 0, unest = 0;
            for (CalendarEntry e : m.getOrDefault(d, List.of())) {
                if (!e.isCompletable() || e.isCompleted()) continue;
                count++;
                if (e.getEstimatedMinutes() != null && e.getEstimatedMinutes() > 0) minutes += e.getEstimatedMinutes();
                else unest++;
            }
            out.add(new DayLoad(d, minutes, count, unest));
        }
        return out;
    }

    public List<CourseGrade> courseGrades() {
        List<CourseGrade> out = new ArrayList<>();
        for (Course c : courses.list()) out.add(new CourseGrade(c, grades.summarize(c)));
        return out;
    }

    public WeekOverview week(LocalDate anyDay) {
        LocalDate ws = weekStart(anyDay);
        List<CalendarEntry> all = calendar.entries(ws, ws.plusDays(6));
        Map<LocalDate, List<CalendarEntry>> byDay = new LinkedHashMap<>();
        for (int i = 0; i < 7; i++) byDay.put(ws.plusDays(i), new ArrayList<>());
        List<CalendarEntry> tests = new ArrayList<>(), events = new ArrayList<>(), incomplete = new ArrayList<>(), completed = new ArrayList<>();
        int minutes = 0;
        for (CalendarEntry e : all) {
            byDay.get(e.getDate()).add(e);
            if (e.getKind() == com.studyhub.model.EntryKind.TEST) tests.add(e);
            if (e.getKind().isEvent()) events.add(e);
            if (e.isCompletable()) {
                if (e.isCompleted()) completed.add(e);
                else {
                    incomplete.add(e);
                    if (e.getEstimatedMinutes() != null) minutes += e.getEstimatedMinutes();
                }
            }
        }
        return new WeekOverview(ws, byDay, tests, events, incomplete, completed, minutes);
    }
}
