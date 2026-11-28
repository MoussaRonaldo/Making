package com.studyhub.view.dialogs;

import com.studyhub.AppContext;
import com.studyhub.model.Assignment;
import com.studyhub.model.AssignmentStatus;
import com.studyhub.model.CalendarEntry;
import com.studyhub.model.Event;
import com.studyhub.model.Task;
import com.studyhub.util.DateUtil;
import com.studyhub.util.DurationUtil;
import com.studyhub.util.NumberUtil;
import com.studyhub.view.Actions;
import com.studyhub.view.components.Fields;
import com.studyhub.view.components.Ui;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.List;

/** Read view of any calendar item with one-click actions (complete, grade, edit, move, delete, open owner). */
public class EntryDetailDialog extends Dialog<Void> {
    private final Actions actions;
    private final AppContext ctx;
    private CalendarEntry entry;

    public EntryDetailDialog(Actions actions, CalendarEntry entry) {
        this.actions = actions;
        this.ctx = actions.ctx();
        this.entry = entry;
        setTitle(entry.getKind().getLabel());
        getDialogPane().getButtonTypes().setAll(ButtonType.CLOSE);
        Dialogs.style(this, actions.owner());
        rebuild();
    }

    private void rebuild() {
        CalendarEntry fresh = ctx.calendar.reload(entry.getKind(), entry.getSourceId());
        if (fresh == null) {
            close();
            return;
        }
        entry = fresh;
        VBox root = new VBox(14);
        root.setPrefWidth(520);

        HBox badges = Ui.hbox(6, Ui.kindBadge(entry.getKind()));
        if (entry.getStatusLabel() != null)
            badges.getChildren().add(Ui.badge(entry.getStatusLabel(), entry.isCompleted() ? "success" : ""));
        if (entry.isOverdue()) badges.getChildren().add(Ui.badge("Overdue", "danger"));
        if (entry.isCompletable()) badges.getChildren().add(Ui.priorityBadge(entry.getPriority()));
        Label title = Ui.label(entry.getTitle(), "dialog-title");
        title.setWrapText(true);
        root.getChildren().addAll(badges, title);

        if (entry.getSubtitle() != null) {
            Button owner = Ui.linkButton(entry.getSubtitle() + "  →", () -> {
                close();
                actions.openOwner(entry);
            });
            owner.setGraphic(Ui.colorDot(entry.getOwnerColor()));
            root.getChildren().add(owner);
        }

        GridPane grid = new GridPane();
        grid.setHgap(14);
        grid.setVgap(9);
        int[] r = {0};
        String when = entry.getDate() == null ? "No date" : DateUtil.LONG.format(entry.getDate());
        if (entry.getTime() != null) when += " · " + DateUtil.formatTime(entry.getTime())
                + (entry.getEndTime() != null ? " – " + DateUtil.formatTime(entry.getEndTime()) : "");
        addRow(grid, r, entry.getKind().isEvent() ? "When" : "Due", when);
        if (entry.getLocation() != null) addRow(grid, r, "Location", entry.getLocation());
        if (entry.getEstimatedMinutes() != null) addRow(grid, r, "Estimated", DurationUtil.format(entry.getEstimatedMinutes()));

        List<Task> subtasks = List.of();
        String notes = null;
        switch (entry.getKind()) {
            case ASSIGNMENT, TEST -> {
                Assignment a = ctx.assignments.get(entry.getSourceId()).orElse(null);
                if (a != null) {
                    String pts = a.getStatus() == AssignmentStatus.GRADED
                            ? NumberUtil.trim(a.getPointsEarned()) + " / " + NumberUtil.trim(a.getPointsPossible())
                            + (a.getPercent() != null ? "  (" + NumberUtil.percent(a.getPercent()) + ")" : "")
                            : "— / " + NumberUtil.trim(a.getPointsPossible());
                    addRow(grid, r, "Score", pts);
                    if (a.getActualMinutes() != null) addRow(grid, r, "Time spent", DurationUtil.format(a.getActualMinutes()));
                    if (a.getCompletedAt() != null) addRow(grid, r, "Completed", DateUtil.MEDIUM.format(a.getCompletedAt()) + " · " + DateUtil.formatTime(a.getCompletedAt().toLocalTime()));
                    notes = a.getNotes();
                    subtasks = ctx.assignments.subtasks(a.getId());
                }
            }
            case EVENT, COMPETITION -> {
                Event ev = ctx.events.get(entry.getSourceId()).orElse(null);
                if (ev != null) {
                    addRow(grid, r, "Type", ev.getType().getLabel());
                    notes = ev.getNotes();
                }
            }
            case TASK, PROJECT -> {
                Task t = ctx.tasks.tree(entry.getSourceId()).orElse(null);
                if (t != null) {
                    if (t.isRecurring()) addRow(grid, r, "Repeats", t.getRecurrence().describe(t.getRecurrenceInterval()));
                    if (t.getActualMinutes() != null) addRow(grid, r, "Time spent", DurationUtil.format(t.getActualMinutes()));
                    if (t.getCompletedAt() != null) addRow(grid, r, "Completed", DateUtil.MEDIUM.format(t.getCompletedAt()) + " · " + DateUtil.formatTime(t.getCompletedAt().toLocalTime()));
                    notes = t.getNotes();
                    subtasks = t.getChildren();
                    if (!subtasks.isEmpty()) {
                        int[] p = t.leafProgress();
                        ProgressBar bar = new ProgressBar(t.getProgress());
                        bar.setPrefWidth(220);
                        grid.add(Ui.label("Progress", "detail-key"), 0, r[0]);
                        grid.add(Ui.hbox(8, bar, Ui.label(p[0] + " of " + p[1] + " done", "text-muted")), 1, r[0]++);
                    }
                }
            }
        }
        if (entry.getDescription() != null) addRow(grid, r, "Description", entry.getDescription());
        if (notes != null) addRow(grid, r, "Notes", notes);
        root.getChildren().add(grid);

        if (entry.getKind().isTask() || entry.getKind().isSchoolwork()) root.getChildren().add(subtaskSection(subtasks));

        DatePicker move = Fields.datePicker(entry.getDate());
        move.setPrefWidth(160);
        Button moveBtn = Ui.secondary("Reschedule", "calendar", () -> {
            try {
                var d = Fields.readDate(move, "Date", true);
                if (actions.rescheduleEntry(entry, d)) rebuild();
            } catch (IllegalArgumentException ex) {
                Dialogs.error(actions.owner(), "Invalid date", ex.getMessage());
            }
        });
        root.getChildren().add(Ui.hbox(8, Ui.label("Move to", "detail-key"), move, moveBtn));

        HBox footer = Ui.hbox(8);
        footer.setPadding(new javafx.geometry.Insets(8, 0, 0, 0));
        footer.getChildren().add(Ui.button("Delete", "trash", "danger"));
        ((Button) footer.getChildren().get(0)).setOnAction(e -> {
            if (actions.deleteEntry(entry)) close();
        });
        footer.getChildren().add(Ui.spacer());
        footer.getChildren().add(Ui.secondary("Edit", "edit", () -> {
            close();
            actions.editEntry(entry);
        }));
        if (entry.getKind().isSchoolwork()) {
            footer.getChildren().add(Ui.secondary("Grade", "check-circle", () -> {
                actions.gradeAssignment(entry.getSourceId());
                rebuild();
            }));
        }
        if (entry.isCompletable()) {
            Button done = Ui.primary(entry.isCompleted() ? "Mark incomplete" : "Mark complete", "check", () -> {
                if (actions.toggleEntry(entry, !entry.isCompleted())) rebuild();
            });
            footer.getChildren().add(done);
        }
        root.getChildren().add(footer);
        getDialogPane().setContent(root);
        if (getDialogPane().getScene() != null && getDialogPane().getScene().getWindow() != null)
            getDialogPane().getScene().getWindow().sizeToScene();
    }

    private Node subtaskSection(List<Task> subtasks) {
        VBox box = new VBox(4);
        box.getChildren().add(Ui.label("Subtasks", "field-label"));
        if (subtasks.isEmpty()) box.getChildren().add(Ui.label("No subtasks yet.", "text-faint"));
        for (Task s : subtasks) box.getChildren().add(subtaskRow(s, 0));
        box.getChildren().add(Ui.linkButton("+ Add subtask", () -> {
            if (entry.getKind().isSchoolwork()) actions.addAssignmentSubtask(entry.getSourceId());
            else ctx.tasks.get(entry.getSourceId()).ifPresent(actions::addSubtask);
            rebuild();
        }));
        return box;
    }

    private Node subtaskRow(Task t, int depth) {
        CheckBox cb = new CheckBox(t.getTitle());
        cb.setSelected(t.isCompleted());
        cb.setOnAction(e -> {
            actions.attempt(() -> ctx.tasks.setCompleted(t.getId(), cb.isSelected()));
            rebuild();
        });
        HBox row = Ui.hbox(8, cb);
        if (t.getDueDate() != null) row.getChildren().add(Ui.label(DateUtil.relative(t.getDueDate()), t.isOverdue(java.time.LocalDateTime.now()) ? "text-danger" : "text-faint"));
        row.setPadding(new javafx.geometry.Insets(2, 0, 2, depth * 22));
        VBox v = new VBox(2, row);
        for (Task c : t.getChildren()) v.getChildren().add(subtaskRow(c, depth + 1));
        return v;
    }

    private static void addRow(GridPane g, int[] row, String key, String value) {
        Label k = Ui.label(key, "detail-key");
        Label v = Ui.label(value, "detail-value");
        v.setMaxWidth(380);
        GridPane.setValignment(k, javafx.geometry.VPos.TOP);
        g.add(k, 0, row[0]);
        g.add(v, 1, row[0]++);
    }


}
