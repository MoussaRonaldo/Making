package com.studyhub.service;

import com.studyhub.model.Priority;
import com.studyhub.model.Task;
import com.studyhub.model.TaskCategory;
import com.studyhub.repository.AssignmentRepository;
import com.studyhub.repository.CourseRepository;
import com.studyhub.repository.Database;
import com.studyhub.repository.ExtracurricularRepository;
import com.studyhub.repository.TaskRepository;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public class TaskService {
    private final Database db;
    private final TaskRepository repo;
    private final ExtracurricularRepository activities;
    private final CourseRepository courses;
    private final AssignmentRepository assignments;
    private final DataBus bus;
    private final Clock clock;
    private final SettingsService settings;

    public TaskService(Database db, TaskRepository repo, ExtracurricularRepository activities, CourseRepository courses,
                       AssignmentRepository assignments, SettingsService settings, DataBus bus, Clock clock) {
        this.db = db;
        this.repo = repo;
        this.activities = activities;
        this.courses = courses;
        this.assignments = assignments;
        this.settings = settings;
        this.bus = bus;
        this.clock = clock;
    }

    public List<Task> list() { return repo.findAll(); }

    public Optional<Task> get(long id) { return repo.findById(id); }

    public List<Task> children(long parentId) { return repo.findChildren(parentId); }

    public Task save(Task t) {
        validate(t);
        LocalDateTime now = LocalDateTime.now(clock);
        if (t.isCompleted() && t.getCompletedAt() == null) t.setCompletedAt(now);
        if (!t.isCompleted()) t.setCompletedAt(null);
        repo.save(t);
        bus.publish(DataBus.Topic.TASKS);
        return t;
    }

    private void validate(Task t) {
        if (t.getTitle() == null || t.getTitle().isBlank()) throw new ValidationException("Task title is required.");
        t.setTitle(t.getTitle().trim());
        if (t.getEstimatedMinutes() != null && t.getEstimatedMinutes() < 0) throw new ValidationException("Estimated time cannot be negative.");
        if (t.getActualMinutes() != null && t.getActualMinutes() < 0) throw new ValidationException("Time spent cannot be negative.");
        if (t.getActivityId() != null && activities.findById(t.getActivityId()).isEmpty())
            throw new ValidationException("The selected activity no longer exists.");
        if (t.getCourseId() != null && courses.findById(t.getCourseId()).isEmpty())
            throw new ValidationException("The selected class no longer exists.");
        if (t.getAssignmentId() != null && assignments.findById(t.getAssignmentId()).isEmpty())
            throw new ValidationException("The parent assignment no longer exists.");
        if (t.getParentId() != null) {
            if (t.getParentId().equals(t.getId())) throw new ValidationException("A task cannot be its own subtask.");
            if (repo.findById(t.getParentId()).isEmpty()) throw new ValidationException("The parent task no longer exists.");
            if (t.getId() != null && isDescendant(t.getParentId(), t.getId()))
                throw new ValidationException("A task cannot be moved under one of its own subtasks.");
        }
        if (t.getActivityId() != null && t.getCategory() == TaskCategory.PERSONAL) t.setCategory(TaskCategory.EXTRACURRICULAR);
    }

    private boolean isDescendant(long candidate, long ancestor) {
        Long cur = candidate;
        Set<Long> seen = new HashSet<>();
        while (cur != null && seen.add(cur)) {
            if (cur == ancestor) return true;
            cur = repo.findById(cur).map(Task::getParentId).orElse(null);
        }
        return false;
    }

    /** Creates a subtask inheriting the parent's activity/course/category. */
    public Task addSubtask(long parentId, String title, LocalDate due) {
        Task parent = repo.findById(parentId).orElseThrow(() -> new ValidationException("Parent task not found."));
        Task t = new Task(title);
        t.setParentId(parentId);
        t.setActivityId(parent.getActivityId());
        t.setCourseId(parent.getCourseId());
        t.setCategory(parent.getCategory());
        t.setPriority(parent.getPriority());
        t.setDueDate(due);
        t.setSortOrder(repo.findChildren(parentId).size());
        return save(t);
    }

    /** Creates a subtask (checklist step) for an assignment. */
    public Task addAssignmentSubtask(long assignmentId, String title, LocalDate due) {
        var a = assignments.findById(assignmentId).orElseThrow(() -> new ValidationException("Assignment not found."));
        Task t = new Task(title);
        t.setAssignmentId(assignmentId);
        t.setCourseId(a.getCourseId());
        t.setCategory(TaskCategory.SCHOOL);
        t.setPriority(a.getPriority());
        t.setDueDate(due);
        t.setSortOrder(repo.findByAssignment(assignmentId).size());
        return save(t);
    }

    /**
     * Marks a task complete/incomplete. Completing a recurring task creates its next occurrence
     * exactly once. Returns the spawned occurrence, if any.
     */
    public Optional<Task> setCompleted(long id, boolean completed) {
        Task t = repo.findById(id).orElseThrow(() -> new ValidationException("Task no longer exists."));
        Task[] spawned = new Task[1];
        db.inTransaction(() -> {
            t.setCompleted(completed);
            t.setCompletedAt(completed ? LocalDateTime.now(clock) : null);
            if (completed && t.isRecurring() && !t.isRecurrenceSpawned() && t.getDueDate() != null) {
                spawned[0] = spawnNext(t);
                t.setRecurrenceSpawned(true);
            }
            repo.save(t);
        });
        bus.publish(DataBus.Topic.TASKS);
        return Optional.ofNullable(spawned[0]);
    }

    private Task spawnNext(Task t) {
        LocalDate today = LocalDate.now(clock);
        LocalDate next = t.getRecurrence().next(t.getDueDate(), t.getRecurrenceInterval());
        int guard = 0;
        while (next.isBefore(today) && guard++ < 1000) next = t.getRecurrence().next(next, t.getRecurrenceInterval());
        Task n = copyOf(t);
        n.setDueDate(next);
        repo.save(n);
        for (Task child : repo.findChildren(t.getId())) {
            Task c = copyOf(child);
            c.setParentId(n.getId());
            c.setRecurrence(com.studyhub.model.Recurrence.NONE);
            if (child.getDueDate() != null && t.getDueDate() != null) {
                long offset = java.time.temporal.ChronoUnit.DAYS.between(t.getDueDate(), child.getDueDate());
                c.setDueDate(next.plusDays(offset));
            }
            repo.save(c);
        }
        return n;
    }

    private static Task copyOf(Task t) {
        Task n = new Task(t.getTitle());
        n.setParentId(t.getParentId());
        n.setActivityId(t.getActivityId());
        n.setCourseId(t.getCourseId());
        n.setAssignmentId(t.getAssignmentId());
        n.setDescription(t.getDescription());
        n.setCategory(t.getCategory());
        n.setProject(t.isProject());
        n.setDueTime(t.getDueTime());
        n.setDueDate(t.getDueDate());
        n.setPriority(t.getPriority());
        n.setEstimatedMinutes(t.getEstimatedMinutes());
        n.setNotes(t.getNotes());
        n.setRecurrence(t.getRecurrence());
        n.setRecurrenceInterval(t.getRecurrenceInterval());
        n.setSortOrder(t.getSortOrder());
        return n;
    }

    public Task reschedule(long id, LocalDate date) {
        Task t = repo.findById(id).orElseThrow(() -> new ValidationException("Task no longer exists."));
        t.setDueDate(date);
        return save(t);
    }

    public int descendantCount(long id) { return repo.countDescendants(id); }

    /** Deletes the task and (via cascade) all of its subtasks. */
    public void delete(long id) {
        repo.delete(id);
        bus.publish(DataBus.Topic.TASKS);
    }

    // ---- hierarchy & querying ----

    /** Builds a forest from a flat list; tasks whose parent isn't in the list become roots. */
    public static List<Task> buildTree(List<Task> flat) {
        Map<Long, Task> byId = new LinkedHashMap<>();
        for (Task t : flat) {
            t.getChildren().clear();
            byId.put(t.getId(), t);
        }
        List<Task> roots = new ArrayList<>();
        for (Task t : flat) {
            Task parent = t.getParentId() == null ? null : byId.get(t.getParentId());
            if (parent != null) parent.getChildren().add(t);
            else roots.add(t);
        }
        return roots;
    }

    /** Full tree (with all subtasks) of a single task. */
    public Optional<Task> tree(long id) {
        List<Task> all = repo.findAll();
        buildTree(all);
        return all.stream().filter(t -> t.getId() == id).findFirst();
    }

    public List<Task> projects() {
        List<Task> all = repo.findAll();
        buildTree(all);
        return all.stream().filter(Task::isProject).toList();
    }

    /** Root tasks matching the filter, each with its full subtree attached. */
    public List<Task> query(TaskFilter f) {
        List<Task> all = f.activityId == null ? repo.findAll() : repo.findByActivity(f.activityId);
        List<Task> roots = buildTree(all);
        LocalDateTime now = LocalDateTime.now(clock);
        List<Task> out = new ArrayList<>();
        for (Task r : roots) {
            if (matchesCategory(r, f) && subtreeMatches(r, f, now)) out.add(r);
        }
        Comparator<Task> cmp = comparator(f.sort);
        out.sort(cmp);
        for (Task r : out) sortChildren(r, cmp);
        return out;
    }

    private void sortChildren(Task t, Comparator<Task> cmp) {
        t.getChildren().sort(Comparator.comparingInt(Task::getSortOrder).thenComparing(cmp));
        for (Task c : t.getChildren()) sortChildren(c, cmp);
    }

    private boolean subtreeMatches(Task t, TaskFilter f, LocalDateTime now) {
        if (matches(t, f, now)) return true;
        for (Task c : t.getChildren()) if (subtreeMatches(c, f, now)) return true;
        return false;
    }

    private static boolean matchesCategory(Task t, TaskFilter f) {
        return switch (f.category) {
            case ALL -> true;
            case PROJECTS -> t.isProject();
            case PERSONAL -> t.getCategory() == TaskCategory.PERSONAL;
            case SCHOOL -> t.getCategory() == TaskCategory.SCHOOL;
            case EXTRACURRICULAR -> t.getCategory() == TaskCategory.EXTRACURRICULAR;
        };
    }

    private boolean matches(Task t, TaskFilter f, LocalDateTime now) {
        if (f.priority != null && t.getPriority() != f.priority) return false;
        if (f.text != null && !f.text.isBlank()) {
            String q = f.text.toLowerCase(Locale.ROOT);
            if (!(contains(t.getTitle(), q) || contains(t.getDescription(), q) || contains(t.getNotes(), q))) return false;
        }
        LocalDate today = now.toLocalDate();
        DayOfWeek first = settings.getWeekStart();
        LocalDate ws = com.studyhub.util.DateUtil.startOfWeek(today, first);
        return switch (f.status) {
            case ALL -> true;
            case ACTIVE -> !t.isCompleted();
            case COMPLETED -> t.isCompleted();
            case OVERDUE -> t.isOverdue(now);
            case TODAY -> !t.isCompleted() && t.getDueDate() != null && !t.getDueDate().isAfter(today);
            case THIS_WEEK -> t.getDueDate() != null && !t.getDueDate().isBefore(ws) && t.getDueDate().isBefore(ws.plusDays(7));
            case NO_DATE -> !t.isCompleted() && t.getDueDate() == null;
        };
    }

    private static boolean contains(String s, String q) { return s != null && s.toLowerCase(Locale.ROOT).contains(q); }

    public static Comparator<Task> comparator(TaskFilter.Sort sort) {
        Comparator<Task> byDue = Comparator.comparing(Task::getDueDate, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(Task::getDueTime, Comparator.nullsLast(Comparator.naturalOrder()));
        Comparator<Task> byPriority = Comparator.comparing((Task t) -> t.getPriority() == null ? Priority.MEDIUM : t.getPriority(),
                Comparator.comparingInt(Priority::getRank).reversed());
        Comparator<Task> byTitle = Comparator.comparing(Task::getTitle, String.CASE_INSENSITIVE_ORDER);
        return switch (sort) {
            case DUE_DATE -> byDue.thenComparing(byPriority).thenComparing(byTitle);
            case PRIORITY -> byPriority.thenComparing(byDue).thenComparing(byTitle);
            case TITLE -> byTitle;
            case CREATED -> Comparator.comparing(Task::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder()));
            case STATUS -> Comparator.comparing(Task::isCompleted).thenComparing(byDue);
        };
    }
}
