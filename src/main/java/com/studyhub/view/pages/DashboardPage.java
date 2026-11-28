package com.studyhub.view.pages;

import com.studyhub.model.CalendarEntry;
import com.studyhub.model.EntryKind;
import com.studyhub.model.Task;
import com.studyhub.service.DashboardService;
import com.studyhub.service.DashboardService.Filter;
import com.studyhub.util.DateUtil;
import com.studyhub.util.DurationUtil;
import com.studyhub.util.NumberUtil;
import com.studyhub.view.Actions;
import com.studyhub.view.Navigator;
import com.studyhub.view.components.EntryRow;
import com.studyhub.view.components.Icons;
import com.studyhub.view.components.TwoColumn;
import com.studyhub.view.components.Ui;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Landing page: daily checklist with filters, grades, workload, upcoming tests/events, weekly overview. */
public class DashboardPage extends Page {
    private enum Tab { TODAY, WEEK }

    private Tab tab = Tab.TODAY;
    private Filter filter = Filter.TODAY;
    private LocalDate weekAnchor = LocalDate.now();
    private final DashboardService dash;

    public DashboardPage(Actions actions) {
        super(actions);
        this.dash = ctx.dashboard;
    }

    @Override
    public void refresh() {
        LocalDate today = LocalDate.now();
        String name = ctx.settings.getStudentName();
        String greet = DateUtil.greeting(LocalTime.now()) + (name.isBlank() ? "" : ", " + name);
        HBox tabs = Ui.segmented(List.of(Tab.TODAY, Tab.WEEK), tab, t -> t == Tab.TODAY ? "Today" : "Weekly overview", t -> {
            tab = t;
            refresh();
        });
        root.getChildren().setAll(header(greet, DateUtil.LONG.format(today), tabs));
        if (tab == Tab.TODAY) buildToday(today);
        else buildWeek();
    }

    // ================================================================== TODAY

    private void buildToday(LocalDate today) {
        List<CalendarEntry> overdue = dash.overdue();
        List<CalendarEntry> todays = ctx.calendar.entriesOn(today);
        DashboardService.WeekOverview week = dash.week(today);
        long dueToday = todays.stream().filter(e -> e.isCompletable() && !e.isCompleted()).count();
        long doneToday = todays.stream().filter(e -> e.isCompletable() && e.isCompleted()).count();
        List<CalendarEntry> recent = dash.recentlyCompleted(6);

        HBox stats = new HBox(14,
                stat("tasks", "accent", String.valueOf(dueToday), "Due today" + (doneToday > 0 ? " · " + doneToday + " done" : ""), Filter.TODAY),
                stat("alert", "danger", String.valueOf(overdue.size()), "Overdue", Filter.OVERDUE),
                stat("calendar", "warning", String.valueOf(week.incomplete().size()), "Left this week · " + hours(week.totalMinutes()), Filter.THIS_WEEK),
                stat("check-circle", "success", String.valueOf(dash.filtered(Filter.COMPLETED).size()), "Completed (14 days)", Filter.COMPLETED));
        stats.getChildren().forEach(Ui::grow);

        VBox main = new VBox(18, checklistCard(), tomorrowCard());
        VBox side = new VBox(18, gradesCard(), workloadCard(today), testsCard(), eventsCard(), recentCard(recent));
        root.getChildren().addAll(stats, new TwoColumn(main, side, 380, 980));
    }

    private Node stat(String icon, String tone, String value, String label, Filter target) {
        StackPane ic = new StackPane(Icons.get(icon, 17));
        ic.getStyleClass().addAll("stat-icon", tone);
        Label l = Ui.label(label, "stat-label");
        l.setWrapText(true);
        VBox v = new VBox(2, Ui.label(value, "stat-value"), l);
        v.setMinWidth(0);
        HBox card = Ui.hbox(14, ic, v);
        card.getStyleClass().addAll("card", "stat-card");
        card.setOnMouseClicked(e -> {
            filter = target;
            refresh();
        });
        Tooltip.install(card, new Tooltip("Show in checklist"));
        return card;
    }

    private Node checklistCard() {
        HBox filters = Ui.segmented(List.of(Filter.values()), filter, Filter::getLabel, f -> {
            filter = f;
            refresh();
        });
        VBox list = new VBox(2);
        List<CalendarEntry> entries = dash.filtered(filter);
        if (entries.isEmpty()) {
            list.getChildren().add(switch (filter) {
                case TODAY -> Ui.emptyState("check-circle", "You're all caught up", "Nothing is due today. Add a task below or use Quick Add (Ctrl+N).", null);
                case OVERDUE -> Ui.emptyState("check-circle", "No overdue work", "Everything with a deadline is on track.", null);
                case COMPLETED -> Ui.emptyState("inbox", "Nothing completed yet", "Items you check off in the last two weeks appear here.", null);
                default -> Ui.emptyState("inbox", "Nothing scheduled", "Assignments, tests, events and tasks with due dates show up here automatically.",
                        Ui.primary("Quick add", "plus", actions::quickAdd));
            });
        } else if (filter == Filter.COMPLETED) {
            for (CalendarEntry e : entries) list.getChildren().add(new EntryRow(actions, e, EntryRow.Style.FULL));
        } else {
            LocalDate today = LocalDate.now();
            Map<String, List<CalendarEntry>> groups = new LinkedHashMap<>();
            for (CalendarEntry e : entries) {
                String key = e.isOverdue() ? "Overdue" : e.getDate() == null ? "No date"
                        : e.getDate().equals(today) ? "Today" : e.getDate().equals(today.plusDays(1)) ? "Tomorrow" : DateUtil.MEDIUM.format(e.getDate());
                groups.computeIfAbsent(key, k -> new ArrayList<>()).add(e);
            }
            groups.forEach((k, v) -> {
                Label h = Ui.groupHeader(k + "  ·  " + v.size());
                if (k.equals("Overdue")) h.getStyleClass().add("danger");
                list.getChildren().add(h);
                for (CalendarEntry e : v) list.getChildren().add(new EntryRow(actions, e, EntryRow.Style.FULL));
            });
        }

        TextField add = new TextField();
        add.setPromptText("+  Add a task for today and press Enter");
        add.getStyleClass().add("inline-add");
        add.setOnAction(e -> {
            String text = add.getText();
            if (text == null || text.isBlank()) return;
            Task t = new Task(text.trim());
            t.setDueDate(LocalDate.now());
            if (actions.attempt(() -> ctx.tasks.save(t))) {
                actions.nav().toast().show("Added “" + t.getTitle() + "” to today");
            }
        });
        String title = switch (filter) {
            case TODAY -> "Today's checklist";
            case UPCOMING -> "Upcoming · next " + ctx.settings.getUpcomingDays() + " days";
            case THIS_WEEK -> "This week";
            case OVERDUE -> "Overdue";
            case COMPLETED -> "Recently completed";
            case ALL -> "Everything";
        };
        VBox card = Ui.panel(title, null, filters, list, add);
        // put filters on their own line under the title for narrow widths
        return card;
    }

    private Node tomorrowCard() {
        List<CalendarEntry> list = dash.tomorrow();
        VBox box = new VBox(2);
        if (list.isEmpty()) box.getChildren().add(Ui.label("Nothing scheduled for tomorrow.", "text-faint"));
        for (CalendarEntry e : list) box.getChildren().add(new EntryRow(actions, e, EntryRow.Style.FULL));
        return Ui.panel("Tomorrow · " + DateUtil.MEDIUM.format(LocalDate.now().plusDays(1)), null, box);
    }

    private Node gradesCard() {
        VBox box = new VBox(4);
        List<DashboardService.CourseGrade> grades = dash.courseGrades();
        if (grades.isEmpty()) {
            box.getChildren().add(Ui.emptyState("book", "No classes yet", "Add your classes to track grades.",
                    Ui.secondary("Add class", "plus", actions::newCourse)));
        }
        double sum = 0;
        int n = 0;
        for (DashboardService.CourseGrade g : grades) {
            HBox row = Ui.hbox(10, Ui.colorDot(g.course().getColor()), Ui.grow(Ui.label(g.course().getName(), "item-title")));
            if (g.summary().getMissingCount() > 0) row.getChildren().add(Ui.badge(g.summary().getMissingCount() + " missing", "danger"));
            row.getChildren().add(Ui.gradePill(g.summary().getPercent()));
            row.getStyleClass().add("item-row");
            row.setOnMouseClicked(e -> actions.nav().openCourse(g.course().getId()));
            box.getChildren().add(row);
            if (g.summary().getPercent() != null) {
                sum += g.summary().getPercent();
                n++;
            }
        }
        Node right = n > 0 ? Ui.label("Avg " + NumberUtil.percent(sum / n), "text-muted") : null;
        return Ui.panel("Current grades", right, box);
    }

    private Node workloadCard(LocalDate today) {
        LocalDate ws = dash.weekStart(today);
        List<DashboardService.DayLoad> loads = dash.workload(ws);
        int max = Math.max(240, loads.stream().mapToInt(DashboardService.DayLoad::minutes).max().orElse(0));
        int total = loads.stream().mapToInt(DashboardService.DayLoad::minutes).sum();
        int count = loads.stream().mapToInt(DashboardService.DayLoad::count).sum();
        HBox bars = new HBox(8);
        bars.setAlignment(Pos.BOTTOM_CENTER);
        for (DashboardService.DayLoad d : loads) {
            double h = 96;
            Region fill = new Region();
            fill.getStyleClass().add("bar-fill");
            if (d.minutes() > 300) fill.getStyleClass().add("overload");
            else if (d.minutes() > 180) fill.getStyleClass().add("heavy");
            double fh = d.minutes() == 0 ? (d.count() > 0 ? 4 : 0) : Math.max(6, h * d.minutes() / max);
            fill.setMinHeight(fh);
            fill.setPrefHeight(fh);
            fill.setMaxHeight(fh);
            StackPane track = new StackPane(fill);
            track.getStyleClass().add("bar-track");
            track.setMinHeight(h);
            track.setPrefHeight(h);
            track.setMaxWidth(Double.MAX_VALUE);
            StackPane.setAlignment(fill, Pos.BOTTOM_CENTER);
            fill.setMaxWidth(Double.MAX_VALUE);
            VBox col = new VBox(4, Ui.label(d.minutes() > 0 ? DurationUtil.format(d.minutes()) : d.count() > 0 ? d.count() + "" : "", "bar-value"),
                    track, Ui.label(d.date().getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.US), "bar-day"));
            col.setAlignment(Pos.BOTTOM_CENTER);
            col.getStyleClass().add("bar-col");
            if (d.date().equals(today)) col.getStyleClass().add("today");
            Ui.grow(col);
            Tooltip.install(col, new Tooltip(DateUtil.MEDIUM.format(d.date()) + ": " + d.count() + " item(s), "
                    + DurationUtil.format(d.minutes()) + (d.unestimated() > 0 ? " (+" + d.unestimated() + " without estimate)" : "")));
            col.setOnMouseClicked(e -> actions.nav().openCalendarAt(d.date()));
            col.setStyle("-fx-cursor: hand;");
            bars.getChildren().add(col);
        }
        Label summary = Ui.label(count == 0 ? "No open work due this week." : count + " open item" + (count == 1 ? "" : "s") + " · "
                + (total > 0 ? DurationUtil.format(total) + " estimated" : "add time estimates to see workload"), "text-muted");
        summary.setWrapText(true);
        return Ui.panel("Weekly workload", null, bars, summary);
    }

    private Node testsCard() {
        List<CalendarEntry> tests = dash.upcomingTests();
        VBox box = new VBox(2);
        if (tests.isEmpty()) box.getChildren().add(Ui.label("No tests in the next two weeks.", "text-faint"));
        for (CalendarEntry e : tests.subList(0, Math.min(5, tests.size()))) box.getChildren().add(new EntryRow(actions, e, EntryRow.Style.COMPACT));
        return Ui.panel("Upcoming tests", null, box);
    }

    private Node eventsCard() {
        List<CalendarEntry> events = dash.upcomingEvents();
        VBox box = new VBox(2);
        if (events.isEmpty()) box.getChildren().add(Ui.label("No upcoming events.", "text-faint"));
        for (CalendarEntry e : events.subList(0, Math.min(5, events.size()))) box.getChildren().add(new EntryRow(actions, e, EntryRow.Style.COMPACT));
        return Ui.panel("Upcoming events", null, box);
    }

    private Node recentCard(List<CalendarEntry> recent) {
        VBox box = new VBox(2);
        if (recent.isEmpty()) box.getChildren().add(Ui.label("Completed items will show up here.", "text-faint"));
        for (CalendarEntry e : recent) box.getChildren().add(new EntryRow(actions, e, EntryRow.Style.COMPACT));
        return Ui.panel("Recently completed", null, box);
    }

    private static String hours(int minutes) {
        return minutes <= 0 ? "no estimates" : DurationUtil.format(minutes);
    }

    // ================================================================== WEEK

    private void buildWeek() {
        DashboardService.WeekOverview w = dash.week(weekAnchor);
        LocalDate ws = w.start();
        LocalDate we = ws.plusDays(6);
        javafx.scene.control.Button thisWeek = Ui.secondary("This week", null, () -> { weekAnchor = LocalDate.now(); refresh(); });
        thisWeek.setMinWidth(Region.USE_PREF_SIZE);
        Label range = Ui.label(DateUtil.SHORT.format(ws) + " – " + DateUtil.SHORT.format(we) + ", " + we.getYear(), "section-title");
        range.setMinWidth(Region.USE_PREF_SIZE);
        HBox nav = Ui.hbox(8,
                Ui.iconButton("chevron-left", "Previous week", () -> { weekAnchor = weekAnchor.minusWeeks(1); refresh(); }),
                thisWeek,
                Ui.iconButton("chevron-right", "Next week", () -> { weekAnchor = weekAnchor.plusWeeks(1); refresh(); }),
                range,
                Ui.spacer(),
                Ui.label(w.incomplete().size() + " to do · " + w.completed().size() + " done · " + w.tests().size() + " test"
                        + (w.tests().size() == 1 ? "" : "s") + " · " + w.events().size() + " event" + (w.events().size() == 1 ? "" : "s")
                        + (w.totalMinutes() > 0 ? " · " + DurationUtil.format(w.totalMinutes()) + " planned" : ""), "text-muted"));
        root.getChildren().add(nav);

        GridPane strip = new GridPane();
        strip.setHgap(10);
        int i = 0;
        LocalDate today = LocalDate.now();
        for (Map.Entry<LocalDate, List<CalendarEntry>> day : w.byDay().entrySet()) {
            ColumnConstraints cc = new ColumnConstraints();
            cc.setPercentWidth(100.0 / 7);
            strip.getColumnConstraints().add(cc);
            VBox col = new VBox(6);
            col.getStyleClass().add("card");
            col.setStyle("-fx-padding: 12; -fx-spacing: 6;");
            Label dn = Ui.label(day.getKey().getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.US).toUpperCase(), "cal-weekday");
            dn.setStyle("-fx-padding: 0;");
            dn.setMinWidth(Region.USE_PREF_SIZE);
            Label num = Ui.label(String.valueOf(day.getKey().getDayOfMonth()), "day-number");
            num.setMinWidth(Region.USE_PREF_SIZE);
            VBox head = new VBox(2, dn, num);
            col.getChildren().add(head);
            if (day.getKey().equals(today)) {
                num.setStyle("-fx-background-color: -c-accent; -fx-text-fill: -c-on-accent; -fx-font-weight: bold;");
            }
            if (day.getValue().isEmpty()) col.getChildren().add(Ui.label("Free", "text-faint"));
            for (CalendarEntry e : day.getValue()) col.getChildren().add(chip(e));
            col.setOnMouseClicked(ev -> {
                if (ev.getClickCount() == 2) actions.nav().openCalendarAt(day.getKey());
            });
            strip.add(col, i++, 0);
        }
        root.getChildren().add(strip);

        VBox left = new VBox(18,
                listCard("Due this week", w.incomplete(), "Nothing left to do this week."),
                listCard("Completed this week", w.completed(), "Nothing completed yet this week."));
        VBox right = new VBox(18,
                listCard("Tests this week", w.tests(), "No tests this week."),
                listCard("Important events", w.events(), "No events this week."));
        root.getChildren().add(new TwoColumn(left, right, 0.45, 900));
    }

    private Node chip(CalendarEntry e) {
        Label chip = new Label((e.getTime() != null ? DateUtil.formatTime(e.getTime()) + " " : "") + e.getTitle());
        chip.getStyleClass().addAll("chip", e.getKind().getStyleClass());
        if (e.isCompleted()) chip.getStyleClass().add("done");
        if (e.isOverdue()) chip.getStyleClass().add("overdue");
        chip.setWrapText(true);
        chip.setMaxWidth(Double.MAX_VALUE);
        chip.setTooltip(new Tooltip(e.getTitle() + "\n" + e.getSubtitle()));
        chip.setOnMouseClicked(ev -> {
            ev.consume();
            actions.openEntry(e);
        });
        return chip;
    }

    private Node listCard(String title, List<CalendarEntry> entries, String empty) {
        VBox box = new VBox(2);
        if (entries.isEmpty()) box.getChildren().add(Ui.label(empty, "text-faint"));
        for (CalendarEntry e : entries) box.getChildren().add(new EntryRow(actions, e, EntryRow.Style.FULL));
        return Ui.panel(title + (entries.isEmpty() ? "" : "  ·  " + entries.size()), null, box);
    }


}
