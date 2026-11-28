package com.studyhub.service;

import com.studyhub.model.Assignment;
import com.studyhub.model.AssignmentStatus;
import com.studyhub.model.CalendarEntry;
import com.studyhub.model.Course;
import com.studyhub.model.EntryKind;
import com.studyhub.model.Event;
import com.studyhub.model.Extracurricular;
import com.studyhub.model.Task;
import com.studyhub.repository.AssignmentRepository;
import com.studyhub.repository.CourseRepository;
import com.studyhub.repository.EventRepository;
import com.studyhub.repository.ExtracurricularRepository;
import com.studyhub.repository.TaskRepository;
import com.studyhub.util.NumberUtil;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Aggregates assignments, tests, events and tasks into {@link CalendarEntry} projections. Nothing is
 * copied into a separate calendar table, so there is a single source of truth for every item.
 */
public class CalendarService {
    private final AssignmentRepository assignments;
    private final EventRepository events;
    private final TaskRepository tasks;
    private final CourseRepository courses;
    private final ExtracurricularRepository activities;
    private final AssignmentService assignmentService;
    private final EventService eventService;
    private final TaskService taskService;
    private final Clock clock;

    public CalendarService(AssignmentRepository assignments, EventRepository events, TaskRepository tasks,
                           CourseRepository courses, ExtracurricularRepository activities,
                           AssignmentService assignmentService, EventService eventService, TaskService taskService, Clock clock) {
        this.assignments = assignments;
        this.events = events;
        this.tasks = tasks;
        this.courses = courses;
        this.activities = activities;
        this.assignmentService = assignmentService;
        this.eventService = eventService;
        this.taskService = taskService;
        this.clock = clock;
    }

    /** Lookup context so a batch of projections only loads courses/activities once. */
    public final class Context {
        final Map<Long, Course> courseMap = new HashMap<>();
        final Map<Long, Extracurricular> activityMap = new HashMap<>();
        final Map<Long, String> assignmentTitles = new HashMap<>();
        final Map<Long, String> taskTitles = new HashMap<>();
        final LocalDateTime now = LocalDateTime.now(clock);

        Context() {
            for (Course c : courses.findAll()) courseMap.put(c.getId(), c);
            for (Extracurricular e : activities.findAll()) activityMap.put(e.getId(), e);
        }

        String assignmentTitle(long id) {
            return assignmentTitles.computeIfAbsent(id, k -> assignments.findById(k).map(Assignment::getTitle).orElse(""));
        }

        String taskTitle(long id) {
            return taskTitles.computeIfAbsent(id, k -> tasks.findById(k).map(Task::getTitle).orElse(""));
        }
    }

    public Context context() { return new Context(); }

    public List<CalendarEntry> entries(LocalDate from, LocalDate to) {
        Context ctx = new Context();
        List<CalendarEntry> out = new ArrayList<>();
        for (Assignment a : assignments.findDueBetween(from, to)) out.add(of(a, ctx));
        for (Event e : events.findBetween(from, to)) out.add(of(e, ctx));
        for (Task t : tasks.findDueBetween(from, to)) out.add(of(t, ctx));
        out.sort(CalendarEntry.BY_TIME);
        return out;
    }

    public List<CalendarEntry> entriesOn(LocalDate date) { return entries(date, date); }

    public Map<LocalDate, List<CalendarEntry>> byDate(LocalDate from, LocalDate to) {
        Map<LocalDate, List<CalendarEntry>> m = new TreeMap<>();
        for (CalendarEntry e : entries(from, to)) m.computeIfAbsent(e.getDate(), d -> new ArrayList<>()).add(e);
        return m;
    }

    /** Unfinished assignments/tasks whose due date/time has passed. */
    public List<CalendarEntry> overdue() {
        Context ctx = new Context();
        LocalDate today = ctx.now.toLocalDate();
        List<CalendarEntry> out = new ArrayList<>();
        for (Assignment a : assignments.findOpenDueBefore(today)) if (a.isOverdue(ctx.now)) out.add(of(a, ctx));
        for (Task t : tasks.findOpenDueBefore(today)) if (t.isOverdue(ctx.now)) out.add(of(t, ctx));
        out.sort(CalendarEntry.BY_TIME);
        return out;
    }

    public List<CalendarEntry> completedSince(LocalDateTime since) {
        Context ctx = new Context();
        List<CalendarEntry> out = new ArrayList<>();
        for (Assignment a : assignments.findCompletedSince(since)) out.add(of(a, ctx));
        for (Task t : tasks.findCompletedSince(since)) out.add(of(t, ctx));
        out.sort((x, y) -> {
            LocalDateTime a = x.getCompletedAt(), b = y.getCompletedAt();
            if (a == null || b == null) return a == null ? (b == null ? 0 : 1) : -1;
            return b.compareTo(a);
        });
        return out;
    }

    // ---- projections ----

    public CalendarEntry of(Assignment a, Context ctx) {
        CalendarEntry e = new CalendarEntry(a.getEntryKind(), a.getId());
        e.setTitle(a.getTitle());
        Course c = ctx.courseMap.get(a.getCourseId());
        e.setSubtitle((c == null ? "" : c.getName()) + " · " + a.getType().getLabel());
        e.setOwnerColor(c == null ? null : c.getColor());
        e.setCourseId(a.getCourseId());
        e.setDescription(a.getDescription());
        e.setDate(a.getDueDate());
        e.setTime(a.getDueTime());
        e.setCompleted(a.isDone());
        e.setCompletedAt(a.getCompletedAt());
        e.setOverdue(a.isOverdue(ctx.now));
        e.setPriority(a.getPriority());
        e.setEstimatedMinutes(a.getEstimatedMinutes());
        String status = a.getStatus().getLabel();
        if (a.getStatus() == AssignmentStatus.GRADED)
            status = "Graded · " + NumberUtil.trim(a.getPointsEarned()) + "/" + NumberUtil.trim(a.getPointsPossible());
        e.setStatusLabel(status);
        return e;
    }

    public CalendarEntry of(Event ev, Context ctx) {
        CalendarEntry e = new CalendarEntry(ev.getEntryKind(), ev.getId());
        e.setTitle(ev.getTitle());
        Extracurricular act = ev.getActivityId() == null ? null : ctx.activityMap.get(ev.getActivityId());
        e.setSubtitle((act == null ? "Event" : act.getName()) + " · " + ev.getType().getLabel());
        e.setOwnerColor(act == null ? null : act.getColor());
        e.setActivityId(ev.getActivityId());
        e.setDescription(ev.getDescription());
        e.setDate(ev.getDate());
        e.setTime(ev.getStartTime());
        e.setEndTime(ev.getEndTime());
        e.setLocation(ev.getLocation());
        e.setCompletable(false);
        LocalDateTime end = ev.getDate().atTime(ev.getEndTime() != null ? ev.getEndTime()
                : ev.getStartTime() != null ? ev.getStartTime() : java.time.LocalTime.MAX);
        e.setCompleted(end.isBefore(ctx.now));
        e.setStatusLabel(e.isCompleted() ? "Past" : "Upcoming");
        e.setPriority(ev.getType() == com.studyhub.model.EventType.COMPETITION ? com.studyhub.model.Priority.HIGH : com.studyhub.model.Priority.MEDIUM);
        return e;
    }

    public CalendarEntry of(Task t, Context ctx) {
        CalendarEntry e = new CalendarEntry(t.getEntryKind(), t.getId());
        e.setTitle(t.getTitle());
        String owner;
        if (t.getParentId() != null) owner = "↳ " + ctx.taskTitle(t.getParentId());
        else if (t.getAssignmentId() != null) owner = "↳ " + ctx.assignmentTitle(t.getAssignmentId());
        else if (t.getActivityId() != null && ctx.activityMap.containsKey(t.getActivityId())) owner = ctx.activityMap.get(t.getActivityId()).getName();
        else if (t.getCourseId() != null && ctx.courseMap.containsKey(t.getCourseId())) owner = ctx.courseMap.get(t.getCourseId()).getName();
        else owner = t.getCategory().getLabel();
        e.setSubtitle(owner + (t.isProject() ? " · Project" : ""));
        if (t.getActivityId() != null && ctx.activityMap.containsKey(t.getActivityId()))
            e.setOwnerColor(ctx.activityMap.get(t.getActivityId()).getColor());
        else if (t.getCourseId() != null && ctx.courseMap.containsKey(t.getCourseId()))
            e.setOwnerColor(ctx.courseMap.get(t.getCourseId()).getColor());
        e.setActivityId(t.getActivityId());
        e.setCourseId(t.getCourseId());
        e.setDescription(t.getDescription());
        e.setDate(t.getDueDate());
        e.setTime(t.getDueTime());
        e.setCompleted(t.isCompleted());
        e.setCompletedAt(t.getCompletedAt());
        e.setOverdue(t.isOverdue(ctx.now));
        e.setPriority(t.getPriority());
        e.setEstimatedMinutes(t.getEstimatedMinutes());
        e.setStatusLabel(t.isCompleted() ? "Completed" : "Open");
        return e;
    }

    // ---- actions dispatched by entry kind ----

    public void setCompleted(CalendarEntry e, boolean completed) {
        switch (e.getKind()) {
            case ASSIGNMENT, TEST -> assignmentService.setCompleted(e.getSourceId(), completed);
            case TASK, PROJECT -> taskService.setCompleted(e.getSourceId(), completed);
            default -> throw new ValidationException("Events cannot be checked off.");
        }
    }

    public void reschedule(CalendarEntry e, LocalDate date) {
        if (date == null) throw new ValidationException("Choose a valid date.");
        switch (e.getKind()) {
            case ASSIGNMENT, TEST -> assignmentService.reschedule(e.getSourceId(), date);
            case EVENT, COMPETITION -> eventService.reschedule(e.getSourceId(), date);
            case TASK, PROJECT -> taskService.reschedule(e.getSourceId(), date);
        }
    }

    public void delete(CalendarEntry e) {
        switch (e.getKind()) {
            case ASSIGNMENT, TEST -> assignmentService.delete(e.getSourceId());
            case EVENT, COMPETITION -> eventService.delete(e.getSourceId());
            case TASK, PROJECT -> taskService.delete(e.getSourceId());
        }
    }

    /** Re-reads an entry from its source (null if it was deleted). */
    public CalendarEntry reload(EntryKind kind, long id) {
        Context ctx = new Context();
        return switch (kind) {
            case ASSIGNMENT, TEST -> assignments.findById(id).map(a -> of(a, ctx)).orElse(null);
            case EVENT, COMPETITION -> events.findById(id).map(ev -> of(ev, ctx)).orElse(null);
            case TASK, PROJECT -> tasks.findById(id).map(t -> of(t, ctx)).orElse(null);
        };
    }
}
