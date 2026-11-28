package com.studyhub.view.pages;

import com.studyhub.model.CalendarEntry;
import com.studyhub.model.EntryKind;
import com.studyhub.model.ItemCategory;
import com.studyhub.util.DateUtil;
import com.studyhub.view.Actions;
import com.studyhub.view.components.EntryRow;
import com.studyhub.view.components.Icons;
import com.studyhub.view.components.TwoColumn;
import com.studyhub.view.components.Ui;
import com.studyhub.view.dialogs.ItemFormDialog;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.SnapshotParameters;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.Tooltip;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.Dragboard;
import javafx.scene.input.MouseButton;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Month / week / day calendar aggregating every dated item. Click a day to see its items, click an item
 * for details, double-click a day to create something on it, drag items between days to reschedule.
 */
public class CalendarPage extends Page {
    public enum Mode { MONTH, WEEK, DAY }

    private Mode mode = Mode.MONTH;
    private LocalDate anchor = LocalDate.now();
    private LocalDate selected = LocalDate.now();
    private final Map<String, CalendarEntry> dragIndex = new HashMap<>();

    public CalendarPage(Actions actions) { super(actions); }

    public void goTo(LocalDate date, Mode m) {
        anchor = date;
        selected = date;
        if (m != null) mode = m;
    }

    @Override
    public void refresh() {
        dragIndex.clear();
        HBox modes = Ui.segmented(List.of(Mode.values()), mode, m -> switch (m) {
            case MONTH -> "Month";
            case WEEK -> "Week";
            case DAY -> "Day";
        }, m -> {
            mode = m;
            anchor = selected;
            refresh();
        });
        MenuButton add = new MenuButton("New");
        add.setGraphic(Icons.get("plus", 14, "on-accent"));
        add.getItems().addAll(
                newItem("Event", ItemCategory.EVENT),
                newItem("Assignment", ItemCategory.SCHOOL_ASSIGNMENT),
                newItem("Test / exam", ItemCategory.TEST),
                newItem("Personal task", ItemCategory.PERSONAL_TASK),
                newItem("Extracurricular task", ItemCategory.EXTRACURRICULAR_TASK));
        root.getChildren().setAll(header("Calendar", "Everything with a date, in one place. Drag items to reschedule.", modes, add));

        HBox nav = Ui.hbox(8,
                Ui.iconButton("chevron-left", "Previous", () -> step(-1)),
                Ui.secondary("Today", null, () -> {
                    anchor = LocalDate.now();
                    selected = anchor;
                    refresh();
                }),
                Ui.iconButton("chevron-right", "Next", () -> step(1)),
                Ui.label(rangeTitle(), "section-title"),
                Ui.spacer(), legend());
        root.getChildren().add(nav);

        Node main = switch (mode) {
            case MONTH -> monthView();
            case WEEK -> weekView();
            case DAY -> dayView(anchor);
        };
        VBox side = new VBox(18, selectedDayCard(), upcomingCard());
        root.getChildren().add(new TwoColumn(main, side, 320, 1050));
    }

    private MenuItem newItem(String label, ItemCategory cat) {
        MenuItem mi = new MenuItem(label);
        mi.setOnAction(e -> create(cat, selected));
        return mi;
    }

    private void create(ItemCategory cat, LocalDate date) {
        ItemFormDialog.Preset p = new ItemFormDialog.Preset();
        p.category = cat;
        p.date = date;
        p.detailed = cat == ItemCategory.EVENT;
        actions.quickAdd(p);
    }

    private void step(int dir) {
        anchor = switch (mode) {
            case MONTH -> anchor.plusMonths(dir).withDayOfMonth(1);
            case WEEK -> anchor.plusWeeks(dir);
            case DAY -> anchor.plusDays(dir);
        };
        if (mode != Mode.MONTH) selected = anchor;
        else if (!(selected.getMonth() == anchor.getMonth() && selected.getYear() == anchor.getYear()))
            selected = anchor.getMonth() == LocalDate.now().getMonth() && anchor.getYear() == LocalDate.now().getYear() ? LocalDate.now() : anchor;
        refresh();
    }

    private String rangeTitle() {
        return switch (mode) {
            case MONTH -> DateUtil.MONTH_YEAR.format(anchor);
            case WEEK -> {
                LocalDate ws = weekStart(anchor), we = ws.plusDays(6);
                yield DateUtil.SHORT.format(ws) + " – " + (ws.getMonth() == we.getMonth() ? String.valueOf(we.getDayOfMonth()) : DateUtil.SHORT.format(we)) + ", " + we.getYear();
            }
            case DAY -> DateUtil.LONG.format(anchor);
        };
    }

    private LocalDate weekStart(LocalDate d) { return DateUtil.startOfWeek(d, ctx.settings.getWeekStart()); }

    private Node legend() {
        HBox h = Ui.hbox(12);
        h.getStyleClass().add("kind-legend");
        for (EntryKind k : EntryKind.values()) h.getChildren().add(Ui.hbox(5, Ui.kindDot(k), Ui.label(k.getLabel())));
        return h;
    }

    // ------------------------------------------------------------------ month

    private Node monthView() {
        LocalDate first = anchor.withDayOfMonth(1);
        LocalDate start = weekStart(first);
        long span = java.time.temporal.ChronoUnit.DAYS.between(start, first.plusMonths(1).minusDays(1)) + 1;
        int rows = (int) Math.ceil(span / 7.0);
        Map<LocalDate, List<CalendarEntry>> map = ctx.calendar.byDate(start, start.plusDays(rows * 7L - 1));
        GridPane grid = new GridPane();
        grid.getStyleClass().add("cal-grid");
        for (int c = 0; c < 7; c++) {
            ColumnConstraints cc = new ColumnConstraints();
            cc.setPercentWidth(100.0 / 7);
            grid.getColumnConstraints().add(cc);
            DayOfWeek dow = start.plusDays(c).getDayOfWeek();
            Label l = Ui.label(dow.getDisplayName(TextStyle.SHORT, Locale.US).toUpperCase(), "cal-weekday");
            grid.add(l, c, 0);
        }
        LocalDate today = LocalDate.now();
        for (int i = 0; i < rows * 7; i++) {
            LocalDate d = start.plusDays(i);
            int col = i % 7, row = i / 7;
            VBox cell = new VBox();
            cell.getStyleClass().add("cal-cell");
            if (col == 0) cell.getStyleClass().add("first-col");
            if (col == 6) cell.getStyleClass().add("last-col");
            if (row == rows - 1) cell.getStyleClass().add("last-row");
            if (d.getMonth() != first.getMonth()) cell.getStyleClass().add("other-month");
            if (d.equals(today)) cell.getStyleClass().add("today");
            if (d.equals(selected)) cell.getStyleClass().add("selected");
            cell.setMinHeight(116);
            cell.setPrefHeight(116);
            Label num = Ui.label(String.valueOf(d.getDayOfMonth()), "day-number");
            cell.getChildren().add(Ui.hbox(4, num));
            List<CalendarEntry> list = map.getOrDefault(d, List.of());
            int max = 3;
            for (int k = 0; k < Math.min(max, list.size()); k++) cell.getChildren().add(chip(list.get(k), false));
            if (list.size() > max) {
                Label more = Ui.label("+" + (list.size() - max) + " more", "more-label");
                more.setOnMouseClicked(e -> {
                    e.consume();
                    goTo(d, Mode.DAY);
                    refresh();
                });
                cell.getChildren().add(more);
            }
            dayInteractions(cell, d);
            grid.add(cell, col, row + 1);
        }
        return grid;
    }

    private void dayInteractions(Region cell, LocalDate d) {
        cell.setOnMouseClicked(e -> {
            if (e.getButton() != MouseButton.PRIMARY) return;
            if (e.getClickCount() >= 2) {
                create(ItemCategory.EVENT, d);
            } else {
                selected = d;
                refresh();
            }
        });
        Tooltip.install(cell, new Tooltip(DateUtil.MEDIUM.format(d) + " — double-click to add"));
        cell.setOnDragOver(e -> {
            Dragboard db = e.getDragboard();
            if (db.hasString() && dragIndex.containsKey(db.getString())) e.acceptTransferModes(TransferMode.MOVE);
            e.consume();
        });
        cell.setOnDragEntered(e -> {
            if (e.getDragboard().hasString()) cell.getStyleClass().add("drag-over");
        });
        cell.setOnDragExited(e -> cell.getStyleClass().remove("drag-over"));
        cell.setOnDragDropped(e -> {
            Dragboard db = e.getDragboard();
            CalendarEntry entry = db.hasString() ? dragIndex.get(db.getString()) : null;
            boolean ok = entry != null && actions.rescheduleEntry(entry, d);
            if (ok) selected = d;
            e.setDropCompleted(ok);
            e.consume();
        });
    }

    private Label chip(CalendarEntry e, boolean big) {
        String text = e.getTitle();
        if (e.getTime() != null) text = DateUtil.formatTime(e.getTime()).replace(":00", "").replace(" ", "").toLowerCase() + "  " + text;
        Label chip = new Label(text);
        chip.getStyleClass().addAll("chip", e.getKind().getStyleClass());
        if (big) {
            chip.getStyleClass().add("big");
            chip.setWrapText(true);
        }
        if (e.isCompleted()) chip.getStyleClass().add("done");
        if (e.isOverdue()) chip.getStyleClass().add("overdue");
        chip.setMaxWidth(Double.MAX_VALUE);
        chip.setMinWidth(0);
        chip.setTooltip(new Tooltip(e.getKind().getLabel() + ": " + e.getTitle() + "\n" + e.getSubtitle()
                + (e.getLocation() != null ? "\n📍 " + e.getLocation() : "") + "\nClick for details · drag to reschedule"));
        dragIndex.put(e.key(), e);
        chip.setOnMouseClicked(ev -> {
            ev.consume();
            if (ev.getButton() == MouseButton.PRIMARY) actions.openEntry(e);
        });
        chip.setOnDragDetected(ev -> {
            Dragboard db = chip.startDragAndDrop(TransferMode.MOVE);
            ClipboardContent cc = new ClipboardContent();
            cc.putString(e.key());
            db.setContent(cc);
            SnapshotParameters sp = new SnapshotParameters();
            sp.setFill(Color.TRANSPARENT);
            db.setDragView(chip.snapshot(sp, null));
            ev.consume();
        });
        return chip;
    }

    // ------------------------------------------------------------------ week

    private Node weekView() {
        LocalDate ws = weekStart(anchor);
        Map<LocalDate, List<CalendarEntry>> map = ctx.calendar.byDate(ws, ws.plusDays(6));
        GridPane grid = new GridPane();
        grid.getStyleClass().add("cal-grid");
        LocalDate today = LocalDate.now();
        for (int c = 0; c < 7; c++) {
            ColumnConstraints cc = new ColumnConstraints();
            cc.setPercentWidth(100.0 / 7);
            grid.getColumnConstraints().add(cc);
            LocalDate d = ws.plusDays(c);
            VBox col = new VBox();
            col.getStyleClass().add("week-col");
            if (c == 0) col.getStyleClass().add("first-col");
            if (d.equals(today)) col.getStyleClass().add("today");
            if (d.equals(selected)) col.getStyleClass().add("selected");
            col.setMinHeight(460);
            VBox head = new VBox(2, Ui.label(d.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.US).toUpperCase(), "cal-weekday"),
                    Ui.label(String.valueOf(d.getDayOfMonth()), "day-number"));
            head.getStyleClass().add("week-col-header");
            ((Label) head.getChildren().get(0)).setStyle("-fx-padding: 0;");
            ((Label) head.getChildren().get(1)).setStyle("-fx-font-size: 16px;");
            col.getChildren().add(head);
            List<CalendarEntry> list = map.getOrDefault(d, List.of());
            if (list.isEmpty()) {
                Label free = Ui.label("—", "text-faint");
                free.setMaxWidth(Double.MAX_VALUE);
                free.setAlignment(Pos.CENTER);
                col.getChildren().add(free);
            }
            for (CalendarEntry e : list) col.getChildren().add(chip(e, true));
            dayInteractions(col, d);
            grid.add(col, c, 0);
        }
        return grid;
    }

    // ------------------------------------------------------------------ day

    private Node dayView(LocalDate d) {
        List<CalendarEntry> list = ctx.calendar.entriesOn(d);
        VBox box = new VBox(0);
        box.getStyleClass().add("card");
        List<CalendarEntry> untimed = new ArrayList<>();
        Map<Integer, List<CalendarEntry>> byHour = new HashMap<>();
        int firstHour = 7, lastHour = 21;
        for (CalendarEntry e : list) {
            if (e.getTime() == null) untimed.add(e);
            else {
                byHour.computeIfAbsent(e.getTime().getHour(), h -> new ArrayList<>()).add(e);
                firstHour = Math.min(firstHour, e.getTime().getHour());
                lastHour = Math.max(lastHour, e.getTime().getHour());
            }
        }
        VBox all = new VBox(2, Ui.label("Due today / all day", "field-label"));
        all.setStyle("-fx-padding: 0 0 10 0;");
        if (untimed.isEmpty()) all.getChildren().add(Ui.label("Nothing without a time.", "text-faint"));
        for (CalendarEntry e : untimed) all.getChildren().add(new EntryRow(actions, e, EntryRow.Style.FULL));
        box.getChildren().add(all);
        for (int h = firstHour; h <= lastHour; h++) {
            HBox row = new HBox();
            row.getStyleClass().add("hour-row");
            String label = h == 0 ? "12 AM" : h < 12 ? h + " AM" : h == 12 ? "12 PM" : (h - 12) + " PM";
            VBox items = new VBox(2);
            Ui.grow(items);
            for (CalendarEntry e : byHour.getOrDefault(h, List.of())) items.getChildren().add(new EntryRow(actions, e, EntryRow.Style.FULL));
            row.getChildren().addAll(Ui.label(label, "hour-label"), items);
            final int hour = h;
            row.setOnMouseClicked(ev -> {
                if (ev.getClickCount() >= 2 && ev.getTarget() == row) {
                    ItemFormDialog.Preset p = new ItemFormDialog.Preset();
                    p.category = ItemCategory.EVENT;
                    p.date = d;
                    p.detailed = true;
                    p.title = "";
                    actions.quickAdd(p);
                }
            });
            Tooltip.install(row, new Tooltip("Double-click to add an event at " + hour + ":00"));
            box.getChildren().add(row);
        }
        return box;
    }

    // ------------------------------------------------------------------ side panel

    private Node selectedDayCard() {
        List<CalendarEntry> list = ctx.calendar.entriesOn(selected);
        VBox box = new VBox(2);
        if (list.isEmpty()) {
            Label none = Ui.label("Nothing scheduled. Double-click a day to add something.", "text-faint");
            none.setWrapText(true);
            box.getChildren().add(none);
        }
        for (CalendarEntry e : list) box.getChildren().add(new EntryRow(actions, e, EntryRow.Style.COMPACT));
        return Ui.panel(DateUtil.relative(selected).equals("Today") ? "Today · " + DateUtil.MEDIUM.format(selected) : DateUtil.MEDIUM.format(selected),
                Ui.iconButton("plus", "Add on this day", () -> create(ItemCategory.EVENT, selected)), box);
    }

    private Node upcomingCard() {
        LocalDate t = LocalDate.now();
        List<CalendarEntry> list = ctx.calendar.entries(t, t.plusDays(7)).stream()
                .filter(e -> e.isCompletable() && !e.isCompleted()).limit(8).toList();
        VBox box = new VBox(2);
        if (list.isEmpty()) box.getChildren().add(Ui.label("No deadlines in the next 7 days.", "text-faint"));
        for (CalendarEntry e : list) box.getChildren().add(new EntryRow(actions, e, EntryRow.Style.COMPACT));
        return Ui.panel("Upcoming deadlines", null, box);
    }
}
