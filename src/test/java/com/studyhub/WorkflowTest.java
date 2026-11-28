package com.studyhub;

import com.studyhub.model.*;
import com.studyhub.repository.Database;
import com.studyhub.repository.Migrations;
import com.studyhub.service.DashboardService;
import com.studyhub.service.TaskFilter;
import com.studyhub.service.ValidationException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.*;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** End-to-end tests of the acceptance workflows against a real SQLite file. */
class WorkflowTest {
    static final LocalDate TODAY = LocalDate.of(2026, 11, 18); // a Wednesday
    static final Clock CLOCK = Clock.fixed(TODAY.atTime(10, 0).atZone(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault());

    @TempDir Path dir;
    Path dbFile;
    AppContext ctx;

    @BeforeEach
    void open() {
        dbFile = dir.resolve("test.db");
        ctx = new AppContext(new Database(dbFile), CLOCK);
    }

    @AfterEach
    void close() { ctx.close(); }

    private void reopen() {
        ctx.close();
        ctx = new AppContext(new Database(dbFile), CLOCK);
    }

    private Course course(String name) {
        Course c = new Course(name, "Ms. Rivera");
        return ctx.courses.save(c);
    }

    private Assignment assignment(Course c, String title, AssignmentType type, LocalDate due, double possible) {
        Assignment a = Assignment.create(type);
        a.setCourseId(c.getId());
        a.setTitle(title);
        a.setDueDate(due);
        a.setPointsPossible(possible);
        return ctx.assignments.save(a);
    }

    @Test
    void emptyDatabaseIsUsable() {
        assertEquals(Migrations.latestVersion(), Migrations.currentVersion(ctx.db));
        assertTrue(ctx.courses.list().isEmpty());
        for (DashboardService.Filter f : DashboardService.Filter.values()) assertTrue(ctx.dashboard.filtered(f).isEmpty());
        assertEquals(7, ctx.dashboard.workload(TODAY).size());
        assertEquals(0, ctx.search.search("anything").total());
        assertTrue(ctx.calendar.overdue().isEmpty());
    }

    @Test
    void classAssignmentCalendarAndGradeWorkflow() {
        // 1-2: create class, add assignment
        Course chem = course("AP Chemistry");
        assertTrue(ctx.courses.get(chem.getId()).isPresent());
        Assignment lab = assignment(chem, "Titration lab", AssignmentType.LAB, TODAY.plusDays(2), 50);

        // 3: appears in calendar
        List<CalendarEntry> onDay = ctx.calendar.entriesOn(TODAY.plusDays(2));
        assertEquals(1, onDay.size());
        assertEquals("Titration lab", onDay.get(0).getTitle());
        assertEquals(EntryKind.ASSIGNMENT, onDay.get(0).getKind());

        // 4: change deadline -> calendar moves it, no duplicates
        lab.setDueDate(TODAY.plusDays(5));
        ctx.assignments.save(lab);
        assertTrue(ctx.calendar.entriesOn(TODAY.plusDays(2)).isEmpty());
        assertEquals(1, ctx.calendar.entriesOn(TODAY.plusDays(5)).size());
        assertEquals(1, ctx.calendar.entries(TODAY.minusDays(30), TODAY.plusDays(30)).size());

        // 5: complete -> ungraded; must not affect grade
        ctx.assignments.setCompleted(lab.getId(), true);
        GradeSummary s = ctx.grades.summarize(chem);
        assertNull(s.getPercent(), "ungraded work must not be treated as zero");
        assertEquals(1, s.getUngradedCount());

        // 6: grade -> recalculates
        ctx.assignments.grade(lab.getId(), 45, null);
        s = ctx.grades.summarize(chem);
        assertEquals(90.0, s.getPercent(), 1e-9);
        assertEquals("A-", s.getLetter());

        Assignment quiz = assignment(chem, "Unit 3 quiz", AssignmentType.QUIZ, TODAY.minusDays(1), 50);
        assertInstanceOf(com.studyhub.model.Test.class, quiz);
        ctx.assignments.grade(quiz.getId(), 35, null);
        assertEquals(80.0, ctx.grades.summarize(chem).getPercent(), 1e-9);
        assertEquals(2, ctx.grades.trend(chem).size());
    }

    @Test
    void missingWorkOnlyCountsAsZeroWhenConfigured() {
        Course c = course("History");
        Assignment graded = assignment(c, "Essay", AssignmentType.ESSAY, TODAY.minusDays(5), 100);
        ctx.assignments.grade(graded.getId(), 80, null);
        assignment(c, "Late worksheet", AssignmentType.HOMEWORK, TODAY.minusDays(2), 100); // missing
        Assignment done = assignment(c, "Reading log", AssignmentType.HOMEWORK, TODAY.minusDays(2), 100);
        ctx.assignments.setCompleted(done.getId(), true); // completed, ungraded

        GradeSummary s = ctx.grades.summarize(c);
        assertEquals(80.0, s.getPercent(), 1e-9);
        assertEquals(1, s.getMissingCount());
        assertEquals(1, s.getUngradedCount());

        ctx.settings.setMissingAsZero(true);
        s = ctx.grades.summarize(ctx.courses.get(c.getId()).orElseThrow());
        assertEquals(40.0, s.getPercent(), 1e-9, "missing counts as 0, ungraded still excluded");
    }

    @Test
    void weightedCategories() {
        Course c = course("Physics");
        ctx.courses.saveCategories(c.getId(), GradingMode.WEIGHTED, List.of(
                new GradeCategory(null, "Homework", 40), new GradeCategory(null, "Tests", 60)));
        List<GradeCategory> cats = ctx.courses.categories(c.getId());
        Assignment hw = assignment(c, "HW1", AssignmentType.HOMEWORK, TODAY, 10);
        hw.setCategoryId(cats.get(0).getId());
        ctx.assignments.save(hw);
        ctx.assignments.grade(hw.getId(), 10, null);
        Assignment t = assignment(c, "Test 1", AssignmentType.TEST, TODAY, 100);
        t.setCategoryId(cats.get(1).getId());
        ctx.assignments.save(t);
        ctx.assignments.grade(t.getId(), 50, null);

        Course reloaded = ctx.courses.get(c.getId()).orElseThrow();
        GradeSummary s = ctx.grades.summarize(reloaded);
        assertEquals(GradingMode.WEIGHTED, s.getMode());
        assertEquals(100 * 0.4 + 50 * 0.6, s.getPercent(), 1e-9);
        // points mode would give 60/110
        assertEquals(2, s.getCategories().size());
    }

    @Test
    void extracurricularEventsAndTasks() {
        Extracurricular so = ctx.activities.save(new Extracurricular("Science Olympiad"));
        Event regionals = new Event();
        regionals.setActivityId(so.getId());
        regionals.setTitle("Regional competition");
        regionals.setType(EventType.COMPETITION);
        regionals.setDate(TODAY.plusDays(10));
        regionals.setStartTime(LocalTime.of(8, 0));
        regionals.setLocation("State University");
        ctx.events.save(regionals);

        List<CalendarEntry> entries = ctx.calendar.entriesOn(TODAY.plusDays(10));
        assertEquals(1, entries.size());
        assertEquals(EntryKind.COMPETITION, entries.get(0).getKind());
        assertEquals("State University", entries.get(0).getLocation());
        assertEquals(1, ctx.dashboard.upcomingEvents().size());

        Task study = new Task("Study anatomy flashcards");
        study.setActivityId(so.getId());
        study.setDueDate(TODAY.plusDays(3));
        ctx.tasks.save(study);
        assertEquals(TaskCategory.EXTRACURRICULAR, ctx.tasks.get(study.getId()).orElseThrow().getCategory());
        assertEquals(1, ctx.tasks.query(new TaskFilter().activity(so.getId()).status(TaskFilter.Status.ALL)).size());

        // 15: delete activity -> its events and tasks are removed
        ctx.activities.delete(so.getId());
        assertTrue(ctx.calendar.entries(TODAY, TODAY.plusDays(30)).isEmpty());
        assertTrue(ctx.tasks.list().isEmpty());
    }

    @Test
    void projectsSubtasksAndProgress() {
        Task project = new Task("Research paper");
        project.setProject(true);
        project.setDueDate(TODAY.plusDays(20));
        ctx.tasks.save(project);
        Task read = ctx.tasks.addSubtask(project.getId(), "Read 5 papers", TODAY.plusDays(5));
        ctx.tasks.addSubtask(project.getId(), "Derive model", null);
        Task code = ctx.tasks.addSubtask(project.getId(), "Write simulation", null);
        ctx.tasks.addSubtask(code.getId(), "Unit tests", null);

        Task tree = ctx.tasks.tree(project.getId()).orElseThrow();
        assertEquals(3, tree.getChildren().size());
        assertEquals(0.0, tree.getProgress());
        ctx.tasks.setCompleted(read.getId(), true);
        tree = ctx.tasks.tree(project.getId()).orElseThrow();
        assertEquals(1.0 / 3.0, tree.getProgress(), 1e-9); // leaves: read, derive, unit tests

        assertThrows(ValidationException.class, () -> {
            Task p = ctx.tasks.get(project.getId()).orElseThrow();
            p.setParentId(code.getId()); // cycle
            ctx.tasks.save(p);
        });

        assertEquals(4, ctx.tasks.descendantCount(project.getId()));
        ctx.tasks.delete(project.getId());
        assertTrue(ctx.tasks.list().isEmpty(), "subtasks are deleted with their parent");
    }

    @Test
    void recurringTaskSpawnsNextOccurrenceOnce() {
        Task t = new Task("Practice violin");
        t.setDueDate(TODAY);
        t.setRecurrence(Recurrence.WEEKLY);
        ctx.tasks.save(t);
        assertTrue(ctx.tasks.setCompleted(t.getId(), true).isPresent());
        ctx.tasks.setCompleted(t.getId(), false);
        assertTrue(ctx.tasks.setCompleted(t.getId(), true).isEmpty(), "no duplicate occurrence");
        List<Task> all = ctx.tasks.list();
        assertEquals(2, all.size());
        assertTrue(all.stream().anyMatch(x -> TODAY.plusWeeks(1).equals(x.getDueDate()) && !x.isCompleted()));
    }

    @Test
    void persistenceAcrossRestartAndSearch() {
        Course c = course("Calculus BC");
        assignment(c, "Integration worksheet", AssignmentType.HOMEWORK, TODAY.plusDays(1), 20);
        Extracurricular hosa = ctx.activities.save(new Extracurricular("HOSA"));
        Task t = new Task("Email advisor");
        t.setDueDate(TODAY);
        ctx.tasks.save(t);
        ctx.settings.setTheme(com.studyhub.service.SettingsService.Theme.DARK);

        reopen();

        assertEquals(1, ctx.courses.list().size());
        assertEquals(1, ctx.assignments.list().size());
        assertEquals("HOSA", ctx.activities.get(hosa.getId()).orElseThrow().getName());
        assertEquals(com.studyhub.service.SettingsService.Theme.DARK, ctx.settings.getTheme());
        assertEquals(1, ctx.search.search("calc").courses().size());
        assertEquals(1, ctx.search.search("integration").assignments().size());
        assertEquals(1, ctx.search.search("advisor").tasks().size());
        assertEquals(1, ctx.search.search("hosa").activities().size());
        assertEquals(0, ctx.search.search("%").total());
    }

    @Test
    void searchTreatsWildcardsLiterally() {
        ctx.tasks.save(new Task("Score 100% on quiz"));
        ctx.tasks.save(new Task("Read file_name docs"));
        ctx.tasks.save(new Task("Read filename docs"));
        assertEquals(1, ctx.search.search("100%").tasks().size());
        assertEquals(1, ctx.search.search("file_name").tasks().size(), "underscore is not a wildcard");
        assertEquals(2, ctx.search.search("read").tasks().size(), "search is case-insensitive");
    }

    @Test
    void deletingCourseCascadesAssignmentsButKeepsLinkedTasks() {
        Course c = course("Biology");
        Assignment a = assignment(c, "Cell project", AssignmentType.PROJECT, TODAY.plusDays(3), 100);
        ctx.tasks.addAssignmentSubtask(a.getId(), "Buy poster board", TODAY.plusDays(1));
        Task linked = new Task("Ask about extra credit");
        linked.setCourseId(c.getId());
        ctx.tasks.save(linked);

        ctx.courses.delete(c.getId());
        assertTrue(ctx.assignments.list().isEmpty());
        List<Task> remaining = ctx.tasks.list();
        assertEquals(1, remaining.size(), "assignment subtasks go away, general tasks stay");
        assertNull(remaining.get(0).getCourseId());
    }

    @Test
    void validationAndDuplicatePrevention() {
        course("English");
        assertThrows(ValidationException.class, () -> course("english"));
        assertThrows(ValidationException.class, () -> ctx.courses.save(new Course("  ", null)));
        Course c = ctx.courses.list().get(0);
        assignment(c, "Essay draft", AssignmentType.ESSAY, TODAY, 10);
        assertThrows(ValidationException.class, () -> assignment(c, "essay draft", AssignmentType.ESSAY, TODAY, 10));
        assertThrows(ValidationException.class, () -> assignment(c, "Neg", AssignmentType.HOMEWORK, TODAY, -5));

        Event e = new Event();
        e.setTitle("Meeting");
        assertThrows(ValidationException.class, () -> ctx.events.save(e), "date required");
        e.setDate(TODAY);
        e.setStartTime(LocalTime.of(15, 0));
        e.setEndTime(LocalTime.of(14, 0));
        assertThrows(ValidationException.class, () -> ctx.events.save(e), "end before start");

        Assignment graded = Assignment.create(AssignmentType.HOMEWORK);
        graded.setCourseId(c.getId());
        graded.setTitle("No score");
        graded.setStatus(AssignmentStatus.GRADED);
        assertThrows(ValidationException.class, () -> ctx.assignments.save(graded));
    }

    @Test
    void dashboardFiltersAndOverdue() {
        Course c = course("Spanish");
        assignment(c, "Overdue vocab", AssignmentType.HOMEWORK, TODAY.minusDays(2), 10);
        assignment(c, "Today oral", AssignmentType.PRESENTATION, TODAY, 10);
        assignment(c, "Next week test", AssignmentType.TEST, TODAY.plusDays(6), 100);
        Task done = new Task("Done thing");
        done.setDueDate(TODAY);
        ctx.tasks.save(done);
        ctx.tasks.setCompleted(done.getId(), true);

        assertEquals(1, ctx.dashboard.filtered(DashboardService.Filter.OVERDUE).size());
        assertEquals(3, ctx.dashboard.filtered(DashboardService.Filter.TODAY).size()); // overdue + today items
        assertEquals(1, ctx.dashboard.filtered(DashboardService.Filter.UPCOMING).size());
        assertEquals(1, ctx.dashboard.filtered(DashboardService.Filter.COMPLETED).size());
        assertEquals(1, ctx.dashboard.upcomingTests().size());
        DashboardService.WeekOverview w = ctx.dashboard.week(TODAY);
        assertEquals(7, w.byDay().size());
        assertEquals(1, w.completed().size());
    }

    @Test
    void calendarRescheduleAndCompleteThroughEntries() {
        Course c = course("Art");
        assignment(c, "Sketchbook", AssignmentType.HOMEWORK, TODAY, 10);
        CalendarEntry e = ctx.calendar.entriesOn(TODAY).get(0);
        ctx.calendar.reschedule(e, TODAY.plusDays(3));
        assertEquals(TODAY.plusDays(3), ctx.assignments.list().get(0).getDueDate());
        ctx.calendar.setCompleted(e, true);
        assertEquals(AssignmentStatus.COMPLETED, ctx.assignments.list().get(0).getStatus());
    }

    @Test
    void backupRoundTripAndRejectsGarbage() throws Exception {
        Course c = course("Economics");
        Assignment a = assignment(c, "Supply curves", AssignmentType.HOMEWORK, TODAY, 10);
        ctx.tasks.addAssignmentSubtask(a.getId(), "Read ch. 4", null);
        Extracurricular x = ctx.activities.save(new Extracurricular("Debate"));
        Task p = new Task("Case prep");
        p.setActivityId(x.getId());
        p.setProject(true);
        ctx.tasks.save(p);
        ctx.tasks.addSubtask(p.getId(), "Research", null);

        Path backup = dir.resolve("b.json");
        ctx.backup.exportJson(backup);
        ctx.backup.deleteAllData();
        assertTrue(ctx.courses.list().isEmpty());
        ctx.backup.importJson(backup);
        assertEquals(1, ctx.courses.list().size());
        assertEquals(3, ctx.tasks.list().size());
        assertEquals(1, ctx.tasks.tree(p.getId()).orElseThrow().getChildren().size());

        Path bad = dir.resolve("bad.json");
        Files.writeString(bad, "{\"hello\": 1}");
        assertThrows(ValidationException.class, () -> ctx.backup.importJson(bad));
        assertEquals(1, ctx.courses.list().size(), "failed import leaves data untouched");

        Path copy = dir.resolve("copy.db");
        ctx.backup.exportDatabaseCopy(copy);
        assertTrue(Files.size(copy) > 0);
        try (Database d = new Database(copy)) {
            assertEquals(1, d.queryLong("SELECT COUNT(*) FROM courses"));
        }
        Path csv = dir.resolve("a.csv");
        ctx.backup.exportAssignmentsCsv(csv);
        assertTrue(Files.readString(csv).contains("Supply curves"));

        assertNotNull(ctx.backup.autoBackup(dir));
        assertNull(ctx.backup.autoBackup(dir), "only one automatic backup per day");
    }
}
