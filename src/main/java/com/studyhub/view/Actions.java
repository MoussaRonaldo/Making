package com.studyhub.view;

import com.studyhub.AppContext;
import com.studyhub.model.Assignment;
import com.studyhub.model.CalendarEntry;
import com.studyhub.model.Course;
import com.studyhub.model.EntryKind;
import com.studyhub.model.Event;
import com.studyhub.model.Extracurricular;
import com.studyhub.model.Task;
import com.studyhub.repository.DataAccessException;
import com.studyhub.service.ValidationException;
import com.studyhub.util.DateUtil;
import com.studyhub.view.dialogs.ActivityDialog;
import com.studyhub.view.dialogs.CourseDialog;
import com.studyhub.view.dialogs.Dialogs;
import com.studyhub.view.dialogs.EntryDetailDialog;
import com.studyhub.view.dialogs.GradeDialog;
import com.studyhub.view.dialogs.ItemFormDialog;
import javafx.stage.Window;

import java.time.LocalDate;
import java.util.Optional;

/**
 * Controller-level UI actions shared by every page (open, edit, complete, delete, reschedule...).
 * Centralising them guarantees identical behaviour (confirmations, error handling, toasts) everywhere.
 */
public class Actions {
    private final AppContext ctx;
    private final Navigator nav;

    public Actions(AppContext ctx, Navigator nav) {
        this.ctx = ctx;
        this.nav = nav;
    }

    public AppContext ctx() { return ctx; }
    public Navigator nav() { return nav; }
    public Window owner() { return nav.window(); }

    /** Runs an action, translating domain/database errors into a friendly dialog. */
    public boolean attempt(Runnable r) {
        try {
            r.run();
            return true;
        } catch (ValidationException e) {
            Dialogs.error(owner(), "Can't do that", e.getMessage());
        } catch (DataAccessException e) {
            Dialogs.error(owner(), "Database error", e.getMessage());
        } catch (IllegalArgumentException e) {
            Dialogs.error(owner(), "Invalid input", e.getMessage());
        } catch (RuntimeException e) {
            e.printStackTrace();
            Dialogs.error(owner(), "Something went wrong", String.valueOf(e.getMessage()));
        }
        return false;
    }

    // ---------------------------------------------------------------- creation

    public void quickAdd() { quickAdd(new ItemFormDialog.Preset()); }

    public void quickAdd(ItemFormDialog.Preset preset) {
        ItemFormDialog.create(this, preset).ifPresent(saved -> nav.toast().show("Added “" + titleOf(saved) + "”"));
    }

    private static String titleOf(Object o) {
        if (o instanceof Assignment a) return a.getTitle();
        if (o instanceof Task t) return t.getTitle();
        if (o instanceof Event e) return e.getTitle();
        return "item";
    }

    // ---------------------------------------------------------------- entries

    public void openEntry(CalendarEntry e) {
        CalendarEntry fresh = ctx.calendar.reload(e.getKind(), e.getSourceId());
        if (fresh == null) {
            nav.toast().error("That item no longer exists.");
            return;
        }
        new EntryDetailDialog(this, fresh).show();
    }

    public void openTask(Task t) { openEntry(new CalendarEntry(t.getEntryKind(), t.getId())); }

    public void editEntry(CalendarEntry e) {
        switch (e.getKind()) {
            case ASSIGNMENT, TEST -> editAssignment(e.getSourceId());
            case EVENT, COMPETITION -> editEvent(e.getSourceId());
            case TASK, PROJECT -> ctx.tasks.get(e.getSourceId()).ifPresent(this::editTask);
        }
    }

    public boolean toggleEntry(CalendarEntry e, boolean done) {
        boolean ok = attempt(() -> ctx.calendar.setCompleted(e, done));
        if (ok && done) nav.toast().show("Completed “" + e.getTitle() + "”", "Undo", () -> attempt(() -> ctx.calendar.setCompleted(e, false)), false);
        return ok;
    }

    public boolean deleteEntry(CalendarEntry e) {
        return switch (e.getKind()) {
            case ASSIGNMENT, TEST -> deleteAssignment(e.getSourceId());
            case EVENT, COMPETITION -> deleteEvent(e.getSourceId());
            case TASK, PROJECT -> ctx.tasks.get(e.getSourceId()).map(this::deleteTask).orElse(false);
        };
    }

    public boolean rescheduleEntry(CalendarEntry e, LocalDate date) {
        if (date == null || date.equals(e.getDate())) return false;
        boolean ok = attempt(() -> ctx.calendar.reschedule(e, date));
        if (ok) nav.toast().show("Moved “" + e.getTitle() + "” to " + DateUtil.MEDIUM.format(date));
        return ok;
    }

    /** Navigates to the class or activity that owns the entry, if any. */
    public void openOwner(CalendarEntry e) {
        if (e.getKind().isSchoolwork() && e.getCourseId() != null) nav.openCourse(e.getCourseId());
        else if (e.getActivityId() != null) nav.openActivity(e.getActivityId());
        else if (e.getCourseId() != null) nav.openCourse(e.getCourseId());
        else if (e.getKind().isTask()) nav.show(Navigator.Page.TASKS);
    }

    // ---------------------------------------------------------------- assignments

    public void newAssignment(long courseId, boolean test) {
        ItemFormDialog.Preset p = new ItemFormDialog.Preset();
        p.category = test ? com.studyhub.model.ItemCategory.TEST : com.studyhub.model.ItemCategory.SCHOOL_ASSIGNMENT;
        p.courseId = courseId;
        p.detailed = true;
        quickAdd(p);
    }

    public void editAssignment(long id) {
        ctx.assignments.get(id).ifPresentOrElse(
                a -> ItemFormDialog.editAssignment(this, a).ifPresent(s -> nav.toast().show("Saved changes")),
                () -> nav.toast().error("That assignment no longer exists."));
    }

    public void gradeAssignment(long id) {
        ctx.assignments.get(id).ifPresent(a -> new GradeDialog(this, a).showAndWait());
    }

    public boolean deleteAssignment(long id) {
        Optional<Assignment> a = ctx.assignments.get(id);
        if (a.isEmpty()) return false;
        int subs = ctx.assignments.subtaskCount(id);
        String extra = subs > 0 ? " Its " + subs + " subtask" + (subs == 1 ? "" : "s") + " will also be deleted." : "";
        if (!Dialogs.confirm(owner(), "Delete " + a.get().getType().getLabel().toLowerCase() + "?",
                "“" + a.get().getTitle() + "” and its grade will be permanently removed." + extra, "Delete", true)) return false;
        boolean ok = attempt(() -> ctx.assignments.delete(id));
        if (ok) nav.toast().show("Deleted “" + a.get().getTitle() + "”");
        return ok;
    }

    // ---------------------------------------------------------------- tasks

    public void newTask(Long activityId, boolean project) {
        ItemFormDialog.Preset p = new ItemFormDialog.Preset();
        p.category = activityId != null ? com.studyhub.model.ItemCategory.EXTRACURRICULAR_TASK : com.studyhub.model.ItemCategory.PERSONAL_TASK;
        p.activityId = activityId;
        p.project = project;
        p.detailed = true;
        quickAdd(p);
    }

    public void editTask(Task t) {
        ItemFormDialog.editTask(this, t).ifPresent(s -> nav.toast().show("Saved changes"));
    }

    public void toggleTask(Task t, boolean done) {
        boolean[] spawned = {false};
        boolean ok = attempt(() -> spawned[0] = ctx.tasks.setCompleted(t.getId(), done).isPresent());
        if (ok && done) {
            String msg = "Completed “" + t.getTitle() + "”" + (spawned[0] ? " · next occurrence scheduled" : "");
            nav.toast().show(msg, spawned[0] ? null : "Undo", spawned[0] ? null : () -> attempt(() -> ctx.tasks.setCompleted(t.getId(), false)), false);
        }
    }

    public void addSubtask(Task parent) {
        Dialogs.prompt(owner(), "Add subtask", "Subtask of “" + parent.getTitle() + "”", "")
                .ifPresent(title -> attempt(() -> ctx.tasks.addSubtask(parent.getId(), title, null)));
    }

    public void addAssignmentSubtask(long assignmentId) {
        Dialogs.prompt(owner(), "Add subtask", "Step / subtask", "")
                .ifPresent(title -> attempt(() -> ctx.tasks.addAssignmentSubtask(assignmentId, title, null)));
    }

    public boolean deleteTask(Task t) {
        int subs = ctx.tasks.descendantCount(t.getId());
        String what = t.isProject() ? "project" : "task";
        String extra = subs > 0 ? " This also deletes " + subs + " subtask" + (subs == 1 ? "" : "s") + "." : "";
        if (!Dialogs.confirm(owner(), "Delete " + what + "?", "“" + t.getTitle() + "” will be permanently removed." + extra, "Delete", true))
            return false;
        boolean ok = attempt(() -> ctx.tasks.delete(t.getId()));
        if (ok) nav.toast().show("Deleted “" + t.getTitle() + "”");
        return ok;
    }

    // ---------------------------------------------------------------- events

    public void newEvent(Long activityId, LocalDate date) {
        ItemFormDialog.Preset p = new ItemFormDialog.Preset();
        p.category = com.studyhub.model.ItemCategory.EVENT;
        p.activityId = activityId;
        p.date = date;
        p.detailed = true;
        quickAdd(p);
    }

    public void editEvent(long id) {
        ctx.events.get(id).ifPresentOrElse(
                e -> ItemFormDialog.editEvent(this, e).ifPresent(s -> nav.toast().show("Saved changes")),
                () -> nav.toast().error("That event no longer exists."));
    }

    public boolean deleteEvent(long id) {
        Optional<Event> e = ctx.events.get(id);
        if (e.isEmpty()) return false;
        if (!Dialogs.confirm(owner(), "Delete event?", "“" + e.get().getTitle() + "” on "
                + DateUtil.MEDIUM.format(e.get().getDate()) + " will be permanently removed.", "Delete", true)) return false;
        boolean ok = attempt(() -> ctx.events.delete(id));
        if (ok) nav.toast().show("Deleted “" + e.get().getTitle() + "”");
        return ok;
    }

    // ---------------------------------------------------------------- courses & activities

    public Optional<Course> newCourse() {
        Optional<Course> c = new CourseDialog(this, null).showAndWait();
        c.ifPresent(x -> nav.toast().show("Created class “" + x.getName() + "”", "Open", () -> nav.openCourse(x.getId()), false));
        return c;
    }

    public void editCourse(Course c) { new CourseDialog(this, c).showAndWait(); }

    public boolean deleteCourse(Course c) {
        int n = ctx.courses.assignmentCount(c.getId());
        String msg = "“" + c.getName() + "” will be permanently removed"
                + (n > 0 ? ", along with its " + n + " assignment" + (n == 1 ? "" : "s") + ", tests and grades." : ".")
                + " Tasks linked to this class are kept.";
        if (!Dialogs.confirm(owner(), "Delete class?", msg, "Delete class", true)) return false;
        boolean ok = attempt(() -> ctx.courses.delete(c.getId()));
        if (ok) {
            nav.toast().show("Deleted class “" + c.getName() + "”");
            nav.show(Navigator.Page.CLASSES);
        }
        return ok;
    }

    public Optional<Extracurricular> newActivity() {
        Optional<Extracurricular> a = new ActivityDialog(this, null).showAndWait();
        a.ifPresent(x -> nav.toast().show("Created “" + x.getName() + "”", "Open", () -> nav.openActivity(x.getId()), false));
        return a;
    }

    public void editActivity(Extracurricular e) { new ActivityDialog(this, e).showAndWait(); }

    public boolean deleteActivity(Extracurricular e) {
        int ev = ctx.activities.eventCount(e.getId()), tk = ctx.activities.taskCount(e.getId());
        String msg = "“" + e.getName() + "” will be permanently removed"
                + (ev + tk > 0 ? ", together with " + ev + " event" + (ev == 1 ? "" : "s") + " and " + tk + " task" + (tk == 1 ? "" : "s") + "." : ".");
        if (!Dialogs.confirm(owner(), "Delete activity?", msg, "Delete activity", true)) return false;
        boolean ok = attempt(() -> ctx.activities.delete(e.getId()));
        if (ok) {
            nav.toast().show("Deleted “" + e.getName() + "”");
            nav.show(Navigator.Page.ACTIVITIES);
        }
        return ok;
    }

    public static boolean isSchool(EntryKind k) { return k.isSchoolwork(); }
}
