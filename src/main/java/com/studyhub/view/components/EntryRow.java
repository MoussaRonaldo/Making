package com.studyhub.view.components;

import com.studyhub.model.CalendarEntry;
import com.studyhub.model.Priority;
import com.studyhub.util.DateUtil;
import com.studyhub.util.DurationUtil;
import com.studyhub.view.Actions;
import javafx.geometry.Pos;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/** A list row for any calendar entry: check-off box, colour bar, title, owner, due info. */
public class EntryRow extends HBox {

    public enum Style { FULL, COMPACT }

    public EntryRow(Actions actions, CalendarEntry e, Style style) {
        getStyleClass().add("item-row");
        if (e.isCompleted()) getStyleClass().add("done");
        if (e.isOverdue()) getStyleClass().add("overdue");
        setAlignment(Pos.CENTER_LEFT);

        Region bar = new Region();
        bar.getStyleClass().addAll("kind-bar", e.getKind().getStyleClass());
        bar.setMinHeight(style == Style.COMPACT ? 26 : 32);
        getChildren().add(bar);

        if (e.isCompletable()) {
            CheckBox cb = new CheckBox();
            cb.setSelected(e.isCompleted());
            cb.setTooltip(new Tooltip(e.isCompleted() ? "Mark incomplete" : "Mark complete"));
            cb.setOnAction(ev -> {
                if (!actions.toggleEntry(e, cb.isSelected())) cb.setSelected(!cb.isSelected());
            });
            getChildren().add(cb);
        } else {
            getChildren().add(Icons.get(e.getKind() == com.studyhub.model.EntryKind.COMPETITION ? "award" : "calendar", 16, "faint"));
        }

        Label title = Ui.label(e.getTitle(), "item-title");
        title.setMinWidth(0);
        VBox text = new VBox(2, title);
        if (e.getSubtitle() != null) {
            HBox sub = Ui.hbox(6);
            if (e.getOwnerColor() != null) sub.getChildren().add(Ui.colorDot(e.getOwnerColor()));
            Label s = Ui.label(e.getSubtitle(), "item-sub");
            s.setMinWidth(0);
            sub.getChildren().add(s);
            if (style == Style.FULL && e.getLocation() != null) {
                sub.getChildren().addAll(Icons.get("pin", 12, "faint"), Ui.label(e.getLocation(), "item-sub"));
            }
            text.getChildren().add(sub);
        }
        text.setMinWidth(0);
        Ui.grow(text);
        getChildren().add(text);

        HBox right = Ui.hbox(8);
        right.setMinWidth(Region.USE_PREF_SIZE);
        if (style == Style.FULL) {
            if (e.getEstimatedMinutes() != null && !e.isCompleted())
                right.getChildren().add(Ui.hbox(3, Icons.get("clock", 12, "faint"), Ui.label(DurationUtil.format(e.getEstimatedMinutes()), "item-meta")));
            if (e.isCompletable() && (e.getPriority() == Priority.HIGH || e.getPriority() == Priority.URGENT) && !e.isCompleted())
                right.getChildren().add(Ui.priorityBadge(e.getPriority()));
            if (e.getKind().isSchoolwork() && e.getStatusLabel() != null && e.getStatusLabel().startsWith("Graded"))
                right.getChildren().add(Ui.badge(e.getStatusLabel().replace("Graded · ", ""), "success"));
        }
        String due = e.isOverdue() ? "Overdue · " + DateUtil.relative(e.getDate())
                : e.getDate() == null ? "No date" : DateUtil.relativeWithTime(e.getDate(), e.getTime());
        if (e.getKind().isEvent() && e.getTime() != null && e.getDate() != null)
            due = DateUtil.relative(e.getDate()) + " · " + DateUtil.formatTime(e.getTime());
        Label dueLabel = Ui.label(due, "item-meta", "due");
        right.getChildren().add(dueLabel);
        getChildren().add(right);

        setOnMouseClicked(ev -> {
            if (ev.getButton() == MouseButton.PRIMARY && !Ui.fromControl(ev, this)) actions.openEntry(e);
        });
    }
}
