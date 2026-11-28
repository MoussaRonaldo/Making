package com.studyhub.view.components;

import com.studyhub.model.Course;
import com.studyhub.model.Extracurricular;
import com.studyhub.model.Priority;
import com.studyhub.model.Task;
import com.studyhub.util.DateUtil;
import com.studyhub.util.DurationUtil;
import com.studyhub.view.Actions;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.Tooltip;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Renders tasks hierarchically (projects → subtasks → sub-subtasks) with inline actions. */
public class TaskTree extends VBox {
    private final Actions actions;
    private final Set<Long> collapsed = new HashSet<>();
    private Map<Long, Course> courses = Map.of();
    private Map<Long, Extracurricular> activities = Map.of();
    private boolean showOwner = true;

    public TaskTree(Actions actions) {
        super(2);
        this.actions = actions;
    }

    public void setShowOwner(boolean v) { showOwner = v; }

    public void setRoots(List<Task> roots) {
        courses = actions.ctx().courses.byId();
        activities = actions.ctx().activities.byId();
        getChildren().clear();
        LocalDateTime now = LocalDateTime.now();
        for (Task t : roots) getChildren().add(node(t, now));
    }

    private VBox node(Task t, LocalDateTime now) {
        VBox container = new VBox(2);
        container.getStyleClass().add("task-node");
        HBox row = new HBox(10);
        row.getStyleClass().add("item-row");
        if (t.isCompleted()) row.getStyleClass().add("done");
        if (t.isOverdue(now)) row.getStyleClass().add("overdue");
        row.setAlignment(Pos.CENTER_LEFT);

        boolean hasChildren = !t.getChildren().isEmpty();
        boolean isCollapsed = collapsed.contains(t.getId());
        if (hasChildren) {
            Button exp = Ui.iconButton(isCollapsed ? "chevron-right" : "chevron-down", isCollapsed ? "Expand" : "Collapse", () -> {
                if (!collapsed.remove(t.getId())) collapsed.add(t.getId());
                VBox replacement = node(t, LocalDateTime.now());
                int idx = ((VBox) container.getParent()).getChildren().indexOf(container);
                ((VBox) container.getParent()).getChildren().set(idx, replacement);
            });
            exp.setPadding(new javafx.geometry.Insets(2));
            row.getChildren().add(exp);
        } else {
            Region pad = new Region();
            pad.setMinWidth(24);
            row.getChildren().add(pad);
        }

        CheckBox cb = new CheckBox();
        cb.setSelected(t.isCompleted());
        cb.setTooltip(new Tooltip(t.isCompleted() ? "Mark incomplete" : "Mark complete"));
        cb.setOnAction(e -> actions.toggleTask(t, cb.isSelected()));
        row.getChildren().add(cb);

        if (t.isProject()) row.getChildren().add(Icons.get("folder", 16, "accent"));

        Label title = Ui.label(t.getTitle(), "item-title");
        if (t.isProject()) title.setStyle("-fx-font-weight: bold;");
        HBox meta = Ui.hbox(6);
        if (showOwner && t.getParentId() == null) {
            String owner = null;
            String color = null;
            if (t.getActivityId() != null && activities.containsKey(t.getActivityId())) {
                owner = activities.get(t.getActivityId()).getName();
                color = activities.get(t.getActivityId()).getColor();
            } else if (t.getCourseId() != null && courses.containsKey(t.getCourseId())) {
                owner = courses.get(t.getCourseId()).getName();
                color = courses.get(t.getCourseId()).getColor();
            } else if (t.getParentId() == null) {
                owner = t.getCategory().getLabel();
            }
            if (owner != null) {
                if (color != null) meta.getChildren().add(Ui.colorDot(color));
                meta.getChildren().add(Ui.label(owner, "item-sub"));
            }
        }
        if (t.isRecurring()) meta.getChildren().addAll(Icons.get("repeat", 12, "faint"), Ui.label(t.getRecurrence().describe(t.getRecurrenceInterval()), "item-sub"));
        if (t.getEstimatedMinutes() != null && !t.isCompleted())
            meta.getChildren().addAll(Icons.get("clock", 12, "faint"), Ui.label(DurationUtil.format(t.getEstimatedMinutes()), "item-sub"));
        if (t.getNotes() != null) meta.getChildren().add(Ui.label("· notes", "item-sub"));
        VBox text = new VBox(2, title);
        if (!meta.getChildren().isEmpty()) text.getChildren().add(meta);
        text.setMinWidth(0);
        Ui.grow(text);
        row.getChildren().add(text);

        if (hasChildren || t.isProject()) {
            int[] p = t.leafProgress();
            ProgressBar bar = new ProgressBar(t.getProgress());
            bar.setPrefWidth(90);
            bar.getStyleClass().add("thin");
            if (t.getProgress() >= 1.0) bar.getStyleClass().add("success");
            row.getChildren().add(Ui.hbox(6, bar, Ui.label(p[0] + "/" + p[1], "item-meta")));
        }
        if (!t.isCompleted() && (t.getPriority() == Priority.HIGH || t.getPriority() == Priority.URGENT))
            row.getChildren().add(Ui.priorityBadge(t.getPriority()));
        if (t.getDueDate() != null) {
            String due = (t.isOverdue(now) ? "Overdue · " : "") + DateUtil.relativeWithTime(t.getDueDate(), t.getDueTime());
            Label d = Ui.label(due, "item-meta", "due");
            d.setMinWidth(Region.USE_PREF_SIZE);
            row.getChildren().add(d);
        }

        HBox act = Ui.hbox(0,
                Ui.iconButton("subtask", "Add subtask", () -> actions.addSubtask(t)),
                Ui.iconButton("edit", "Edit", () -> actions.editTask(t)),
                Ui.iconButton("trash", "Delete", () -> actions.deleteTask(t)));
        act.getStyleClass().add("row-actions");
        row.getChildren().add(act);

        ContextMenu menu = new ContextMenu();
        MenuItem open = new MenuItem("Open details");
        open.setOnAction(e -> actions.openTask(t));
        MenuItem edit = new MenuItem("Edit…");
        edit.setOnAction(e -> actions.editTask(t));
        MenuItem sub = new MenuItem("Add subtask…");
        sub.setOnAction(e -> actions.addSubtask(t));
        MenuItem today = new MenuItem("Due today");
        today.setOnAction(e -> actions.attempt(() -> actions.ctx().tasks.reschedule(t.getId(), java.time.LocalDate.now())));
        MenuItem tomorrow = new MenuItem("Due tomorrow");
        tomorrow.setOnAction(e -> actions.attempt(() -> actions.ctx().tasks.reschedule(t.getId(), java.time.LocalDate.now().plusDays(1))));
        MenuItem del = new MenuItem("Delete…");
        del.setOnAction(e -> actions.deleteTask(t));
        menu.getItems().addAll(open, edit, sub, new SeparatorMenuItem(), today, tomorrow, new SeparatorMenuItem(), del);
        row.setOnContextMenuRequested(e -> menu.show(row, e.getScreenX(), e.getScreenY()));
        row.setOnMouseClicked(e -> {
            if (e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 1 && !Ui.fromControl(e, row))
                actions.openTask(t);
        });

        container.getChildren().add(row);
        if (hasChildren && !isCollapsed) {
            VBox kids = new VBox(2);
            kids.getStyleClass().add("subtask-container");
            for (Task c : t.getChildren()) kids.getChildren().add(node(c, now));
            VBox.setMargin(kids, new javafx.geometry.Insets(0, 0, 0, 22));
            container.getChildren().add(kids);
        }
        return container;
    }
}
