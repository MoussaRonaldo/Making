package com.studyhub.view.pages;

import com.studyhub.model.CalendarEntry;
import com.studyhub.model.Event;
import com.studyhub.model.EventType;
import com.studyhub.model.Extracurricular;
import com.studyhub.model.Task;
import com.studyhub.service.CalendarService;
import com.studyhub.service.TaskFilter;
import com.studyhub.util.DateUtil;
import com.studyhub.view.Actions;
import com.studyhub.view.Navigator;
import com.studyhub.view.components.EntryRow;
import com.studyhub.view.components.Icons;
import com.studyhub.view.components.TaskTree;
import com.studyhub.view.components.TwoColumn;
import com.studyhub.view.components.Ui;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** One activity: events & competitions, hierarchical tasks/projects, deadlines, notes. */
public class ActivityDetailPage extends Page {
    private enum EventView { UPCOMING, PAST, ALL }
    private enum TaskView { ACTIVE, COMPLETED, ALL }

    private long activityId;
    private EventView eventView = EventView.UPCOMING;
    private TaskView taskView = TaskView.ACTIVE;
    private final TaskTree tree;

    public ActivityDetailPage(Actions actions) {
        super(actions);
        tree = new TaskTree(actions);
        tree.setShowOwner(false);
    }

    public void setActivity(long id) {
        if (id != activityId) {
            eventView = EventView.UPCOMING;
            taskView = TaskView.ACTIVE;
        }
        activityId = id;
        scrollToTop();
    }

    public long getActivityId() { return activityId; }

    @Override
    public void refresh() {
        Extracurricular a = ctx.activities.get(activityId).orElse(null);
        if (a == null) {
            root.getChildren().setAll(backLink("Extracurriculars", () -> actions.nav().show(Navigator.Page.ACTIVITIES)),
                    Ui.card(null, Ui.emptyState("alert", "Activity not found", "It may have been deleted.", null)));
            return;
        }
        Region dot = Ui.colorDot(a.getColor());
        dot.setStyle(dot.getStyle() + "-fx-min-width: 14; -fx-min-height: 14;");
        VBox text = new VBox(4, Ui.hbox(12, dot, Ui.label(a.getName(), "page-title")));
        if (a.getRole() != null) text.getChildren().add(Ui.hbox(6, Icons.get("user", 13, "faint"), Ui.label(a.getRole(), "page-subtitle")));
        HBox head = Ui.hbox(8, text, Ui.spacer(),
                Ui.iconButton("edit", "Edit activity", () -> actions.editActivity(a)),
                Ui.iconButton("trash", "Delete activity", () -> actions.deleteActivity(a)),
                Ui.secondary("New project", "folder", () -> actions.newTask(a.getId(), true)),
                Ui.secondary("New task", "plus", () -> actions.newTask(a.getId(), false)),
                Ui.primary("New event", "calendar", () -> actions.newEvent(a.getId(), null)));

        VBox main = new VBox(18, eventsCard(a), tasksCard(a));
        VBox side = new VBox(18);
        if (a.getDescription() != null) {
            Label d = Ui.label(a.getDescription(), "text-muted");
            d.setWrapText(true);
            side.getChildren().add(Ui.panel("About", null, d));
        }
        side.getChildren().addAll(deadlinesCard(a), locationsCard(a), notesCard(a));
        root.getChildren().setAll(backLink("All extracurriculars", () -> actions.nav().show(Navigator.Page.ACTIVITIES)), head,
                new TwoColumn(main, side, 340, 960));
    }

    private Node eventsCard(Extracurricular a) {
        LocalDate today = LocalDate.now();
        CalendarService.Context cx = ctx.calendar.context();
        List<Event> all = ctx.events.byActivity(a.getId());
        List<Event> shown = all.stream().filter(e -> switch (eventView) {
            case UPCOMING -> !e.getDate().isBefore(today);
            case PAST -> e.getDate().isBefore(today);
            case ALL -> true;
        }).sorted(eventView == EventView.PAST ? Comparator.comparing(Event::getDate).reversed() : Comparator.comparing(Event::getDate)).toList();
        HBox seg = Ui.segmented(List.of(EventView.values()), eventView, v -> switch (v) {
            case UPCOMING -> "Upcoming";
            case PAST -> "Past";
            case ALL -> "All";
        }, v -> {
            eventView = v;
            refresh();
        });
        VBox list = new VBox(2);
        if (all.isEmpty()) {
            list.getChildren().add(Ui.emptyState("calendar", "No events yet", "Add meetings, practices and competitions — they appear on your calendar.",
                    Ui.primary("Add event", "plus", () -> actions.newEvent(a.getId(), null))));
        } else if (shown.isEmpty()) {
            list.getChildren().add(Ui.label(eventView == EventView.UPCOMING ? "No upcoming events." : "No past events.", "text-faint"));
        }
        for (Event e : shown) list.getChildren().add(new EntryRow(actions, ctx.calendar.of(e, cx), EntryRow.Style.FULL));
        return Ui.panel("Events & competitions", null, seg, list);
    }

    private Node tasksCard(Extracurricular a) {
        TaskFilter f = new TaskFilter().activity(a.getId()).status(switch (taskView) {
            case ACTIVE -> TaskFilter.Status.ACTIVE;
            case COMPLETED -> TaskFilter.Status.COMPLETED;
            case ALL -> TaskFilter.Status.ALL;
        });
        List<Task> roots = ctx.tasks.query(f);
        tree.setRoots(roots);
        HBox seg = Ui.segmented(List.of(TaskView.values()), taskView, v -> switch (v) {
            case ACTIVE -> "Active";
            case COMPLETED -> "Completed";
            case ALL -> "All";
        }, v -> {
            taskView = v;
            refresh();
        });
        Node content;
        if (roots.isEmpty()) {
            content = taskView == TaskView.ACTIVE
                    ? Ui.emptyState("tasks", "No open tasks", "Break prep work into tasks, or create a project with subtasks to track progress.",
                    Ui.secondary("Add task", "plus", () -> actions.newTask(a.getId(), false)))
                    : Ui.label("Nothing here.", "text-faint");
        } else content = tree;
        Button addQuick = Ui.linkButton("+ Add task", () -> actions.newTask(a.getId(), false));
        return Ui.panel("Tasks & projects", addQuick, seg, content);
    }

    private Node deadlinesCard(Extracurricular a) {
        LocalDate t = LocalDate.now();
        List<CalendarEntry> list = new ArrayList<>(ctx.calendar.entries(t, t.plusDays(90)).stream()
                .filter(e -> a.getId().equals(e.getActivityId()) && !e.isCompleted()).limit(8).toList());
        VBox box = new VBox(2);
        if (list.isEmpty()) box.getChildren().add(Ui.label("No upcoming deadlines.", "text-faint"));
        for (CalendarEntry e : list) box.getChildren().add(new EntryRow(actions, e, EntryRow.Style.COMPACT));
        return Ui.panel("Upcoming deadlines", null, box);
    }

    private Node locationsCard(Extracurricular a) {
        List<Event> comps = ctx.events.byActivity(a.getId()).stream()
                .filter(e -> e.getType() == EventType.COMPETITION || e.getLocation() != null).toList();
        VBox box = new VBox(6);
        if (comps.isEmpty()) box.getChildren().add(Ui.label("Competition venues you add to events are listed here.", "text-faint"));
        for (Event e : comps) {
            Label title = Ui.label(e.getTitle(), "item-title");
            Label where = Ui.label((e.getLocation() == null ? "Location TBD" : e.getLocation()) + " · " + DateUtil.MEDIUM.format(e.getDate()), "item-sub");
            HBox row = Ui.hbox(8, Icons.get("pin", 15, e.getType() == EventType.COMPETITION ? "accent" : "faint"), new VBox(2, title, where));
            row.getStyleClass().add("item-row");
            row.setOnMouseClicked(ev -> actions.openEntry(new CalendarEntry(e.getEntryKind(), e.getId())));
            box.getChildren().add(row);
        }
        ((Label) box.getChildren().stream().filter(n -> n instanceof Label).findFirst().orElse(new Label())).setWrapText(true);
        return Ui.panel("Competitions & locations", null, box);
    }

    private Node notesCard(Extracurricular a) {
        TextArea notes = new TextArea(a.getNotes() == null ? "" : a.getNotes());
        notes.setWrapText(true);
        notes.setPrefRowCount(6);
        notes.setPromptText("Meeting times, contacts, links, ideas…");
        Label status = Ui.label("Saved automatically", "text-faint", "text-small");
        Runnable save = () -> {
            String v = notes.getText().isBlank() ? null : notes.getText();
            if (java.util.Objects.equals(v, a.getNotes())) return;
            a.setNotes(v);
            if (actions.attempt(() -> ctx.activities.save(a))) status.setText("Saved " + DateUtil.formatTime(java.time.LocalTime.now()));
        };
        notes.focusedProperty().addListener((o, was, is) -> {
            if (!is) save.run();
        });
        return Ui.panel("Notes", Ui.linkButton("Save", save), notes, status);
    }
}
