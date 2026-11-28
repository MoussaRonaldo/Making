package com.studyhub.view.pages;

import com.studyhub.model.Assignment;
import com.studyhub.model.AssignmentStatus;
import com.studyhub.model.CalendarEntry;
import com.studyhub.model.Course;
import com.studyhub.model.GradeCategory;
import com.studyhub.model.GradePoint;
import com.studyhub.model.GradeSummary;
import com.studyhub.model.GradingMode;
import com.studyhub.model.ItemCategory;
import com.studyhub.model.Task;
import com.studyhub.util.DateUtil;
import com.studyhub.util.NumberUtil;
import com.studyhub.view.Actions;
import com.studyhub.view.Navigator;
import com.studyhub.view.components.Icons;
import com.studyhub.view.components.TaskTree;
import com.studyhub.view.components.TwoColumn;
import com.studyhub.view.components.Ui;
import com.studyhub.view.dialogs.CategoriesDialog;
import com.studyhub.view.dialogs.ItemFormDialog;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.Tooltip;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** A single class: assignments & tests, grade summary, category breakdown, trend chart, related tasks. */
public class ClassDetailPage extends Page {
    private enum View {
        UPCOMING("Upcoming"), MISSING("Missing"), UNGRADED("Ungraded"), GRADED("Graded"), ALL("All");
        final String label;
        View(String l) { label = l; }
    }

    private long courseId;
    private View view = View.UPCOMING;
    private final TaskTree taskTree;

    public ClassDetailPage(Actions actions) {
        super(actions);
        taskTree = new TaskTree(actions);
        taskTree.setShowOwner(false);
    }

    public void setCourse(long id) {
        if (id != courseId) view = View.UPCOMING;
        courseId = id;
        scrollToTop();
    }

    public long getCourseId() { return courseId; }

    @Override
    public void refresh() {
        Course c = ctx.courses.get(courseId).orElse(null);
        if (c == null) {
            root.getChildren().setAll(backLink("Classes", () -> actions.nav().show(Navigator.Page.CLASSES)),
                    Ui.card(null, Ui.emptyState("alert", "Class not found", "This class may have been deleted.", null)));
            return;
        }
        GradeSummary s = ctx.grades.summarize(c);
        List<Assignment> all = ctx.assignments.byCourse(courseId);

        Region dot = Ui.colorDot(c.getColor());
        dot.setStyle(dot.getStyle() + "-fx-min-width: 14; -fx-min-height: 14;");
        HBox title = Ui.hbox(12, dot, Ui.label(c.getName(), "page-title"));
        String sub = String.join(" · ", java.util.stream.Stream.of(c.getTeacher(), c.getRoom())
                .filter(x -> x != null && !x.isBlank()).toList());
        VBox text = new VBox(4, title);
        if (!sub.isBlank()) text.getChildren().add(Ui.hbox(6, Icons.get("user", 13, "faint"), Ui.label(sub, "page-subtitle")));
        HBox head = Ui.hbox(8, text, Ui.spacer(),
                Ui.iconButton("edit", "Edit class", () -> actions.editCourse(c)),
                Ui.iconButton("trash", "Delete class", () -> actions.deleteCourse(c)),
                Ui.secondary("Add test", "plus", () -> actions.newAssignment(courseId, true)),
                Ui.primary("Add assignment", "plus", () -> actions.newAssignment(courseId, false)));

        VBox main = new VBox(18, assignmentsCard(c, all), tasksCard(c));
        VBox side = new VBox(18, gradeCard(c, s));
        if (s.getMode() == GradingMode.WEIGHTED && !s.getCategories().isEmpty()) side.getChildren().add(categoryCard(s));
        side.getChildren().add(trendCard(c));
        if (c.getDescription() != null) {
            Label d = Ui.label(c.getDescription(), "text-muted");
            d.setWrapText(true);
            side.getChildren().add(Ui.panel("About this class", null, d));
        }
        root.getChildren().setAll(backLink("All classes", () -> actions.nav().show(Navigator.Page.CLASSES)), head,
                new TwoColumn(main, side, 360, 960));
    }

    // ------------------------------------------------------------------ assignments

    private Node assignmentsCard(Course c, List<Assignment> all) {
        LocalDateTime now = LocalDateTime.now();
        Map<Long, GradeCategory> cats = ctx.courses.categories(c.getId()).stream()
                .collect(Collectors.toMap(GradeCategory::getId, Function.identity()));
        List<Assignment> shown = all.stream().filter(a -> switch (view) {
            case UPCOMING -> a.getStatus() == AssignmentStatus.NOT_COMPLETED && !a.isOverdue(now);
            case MISSING -> a.isOverdue(now);
            case UNGRADED -> a.getStatus() == AssignmentStatus.COMPLETED;
            case GRADED -> a.getStatus() == AssignmentStatus.GRADED;
            case ALL -> true;
        }).toList();
        if (view == View.GRADED) shown = shown.stream().sorted((x, y) -> {
            if (x.getDueDate() == null || y.getDueDate() == null) return 0;
            return y.getDueDate().compareTo(x.getDueDate());
        }).toList();

        HBox seg = Ui.segmented(List.of(View.values()), view, v -> {
            long n = all.stream().filter(a -> switch (v) {
                case UPCOMING -> a.getStatus() == AssignmentStatus.NOT_COMPLETED && !a.isOverdue(now);
                case MISSING -> a.isOverdue(now);
                case UNGRADED -> a.getStatus() == AssignmentStatus.COMPLETED;
                case GRADED -> a.getStatus() == AssignmentStatus.GRADED;
                case ALL -> true;
            }).count();
            return v.label + (n > 0 ? " " + n : "");
        }, v -> {
            view = v;
            refresh();
        });
        VBox list = new VBox(2);
        if (all.isEmpty()) {
            list.getChildren().add(Ui.emptyState("file", "No assignments yet",
                    "Add homework, quizzes, tests and projects. They appear on your calendar and dashboard automatically.",
                    Ui.primary("Add assignment", "plus", () -> actions.newAssignment(courseId, false))));
        } else if (shown.isEmpty()) {
            list.getChildren().add(Ui.label(switch (view) {
                case UPCOMING -> "No upcoming work. Nice!";
                case MISSING -> "Nothing missing.";
                case UNGRADED -> "No completed work waiting for a grade.";
                case GRADED -> "No graded work yet.";
                case ALL -> "";
            }, "text-faint"));
        }
        for (Assignment a : shown) list.getChildren().add(assignmentRow(a, cats, now));
        return Ui.panel("Assignments & tests", null, seg, list);
    }

    private Node assignmentRow(Assignment a, Map<Long, GradeCategory> cats, LocalDateTime now) {
        HBox row = new HBox(10);
        row.getStyleClass().add("item-row");
        if (a.isDone()) row.getStyleClass().add("done");
        if (a.isOverdue(now)) row.getStyleClass().add("overdue");
        row.setAlignment(Pos.CENTER_LEFT);
        Region bar = new Region();
        bar.getStyleClass().addAll("kind-bar", a.getEntryKind().getStyleClass());
        bar.setMinHeight(32);
        CheckBox cb = new CheckBox();
        cb.setSelected(a.isDone());
        cb.setTooltip(new Tooltip(a.isDone() ? "Mark not completed" + (a.getStatus() == AssignmentStatus.GRADED ? " (removes grade)" : "") : "Mark completed"));
        cb.setOnAction(e -> {
            if (a.getStatus() == AssignmentStatus.GRADED && !cb.isSelected()
                    && !com.studyhub.view.dialogs.Dialogs.confirm(actions.owner(), "Remove grade?",
                    "Marking “" + a.getTitle() + "” as not completed removes its score.", "Remove grade", true)) {
                cb.setSelected(true);
                return;
            }
            actions.attempt(() -> ctx.assignments.setCompleted(a.getId(), cb.isSelected()));
        });
        Label title = Ui.label(a.getTitle(), "item-title");
        HBox meta = Ui.hbox(6, Ui.badge(a.getType().getLabel(), "kind-badge", a.getEntryKind().getStyleClass()));
        if (a.getCategoryId() != null && cats.containsKey(a.getCategoryId())) meta.getChildren().add(Ui.label(cats.get(a.getCategoryId()).getName(), "item-sub"));
        String due = a.getDueDate() == null ? "No due date" : (a.isOverdue(now) ? "Missing · " : "") + DateUtil.relativeWithTime(a.getDueDate(), a.getDueTime());
        meta.getChildren().add(Ui.label(due, "item-meta", "due"));
        VBox text = new VBox(3, title, meta);
        Ui.grow(text);
        text.setMinWidth(0);

        Label score;
        if (a.getStatus() == AssignmentStatus.GRADED) {
            score = Ui.label(NumberUtil.trim(a.getPointsEarned()) + "/" + NumberUtil.trim(a.getPointsPossible())
                    + (a.getPercent() != null ? "  " + NumberUtil.percent(a.getPercent()) : ""), "text-bold");
        } else if (a.getStatus() == AssignmentStatus.COMPLETED) {
            score = Ui.badge("Ungraded", "warning");
        } else {
            score = Ui.label(a.getPointsPossible() == null ? "" : "— / " + NumberUtil.trim(a.getPointsPossible()), "text-faint");
        }
        score.setMinWidth(Region.USE_PREF_SIZE);
        HBox act = Ui.hbox(0,
                Ui.iconButton("check-circle", "Enter grade", () -> actions.gradeAssignment(a.getId())),
                Ui.iconButton("edit", "Edit", () -> actions.editAssignment(a.getId())),
                Ui.iconButton("trash", "Delete", () -> actions.deleteAssignment(a.getId())));
        act.getStyleClass().add("row-actions");
        row.getChildren().addAll(bar, cb, text, score, act);
        row.setOnMouseClicked(e -> {
            if (e.getButton() == MouseButton.PRIMARY && !Ui.fromControl(e, row))
                actions.openEntry(new CalendarEntry(a.getEntryKind(), a.getId()));
        });
        return row;
    }

    // ------------------------------------------------------------------ grades

    private Node gradeCard(Course c, GradeSummary s) {
        Label pct = Ui.label(s.getPercent() == null ? "—" : NumberUtil.percent(s.getPercent()), "big-number");
        Label letter = Ui.gradePill(s.getPercent());
        letter.setText(s.getLetter());
        letter.setStyle("-fx-font-size: 16px;");
        ProgressBar bar = new ProgressBar(s.getPercent() == null ? 0 : Math.min(1, s.getPercent() / 100));
        bar.setMaxWidth(Double.MAX_VALUE);
        bar.setStyle("-fx-accent: " + c.getColor() + ";");
        Label pts = Ui.label(s.getPercent() == null ? "No graded work yet — ungraded items never count as zero."
                : NumberUtil.trim(s.getPointsEarned()) + " / " + NumberUtil.trim(s.getPointsPossible()) + " points", "text-muted");
        pts.setWrapText(true);

        GridPane counts = new GridPane();
        counts.setHgap(18);
        counts.setVgap(4);
        addCount(counts, 0, "Graded", s.getGradedCount(), null);
        addCount(counts, 1, "Ungraded", s.getUngradedCount(), s.getUngradedCount() > 0 ? "text-warning" : null);
        addCount(counts, 2, "Missing", s.getMissingCount(), s.getMissingCount() > 0 ? "text-danger" : null);
        addCount(counts, 3, "To do", s.getNotCompletedCount() - s.getMissingCount(), null);

        VBox box = new VBox(10, Ui.hbox(12, pct, letter), bar, pts, counts);
        for (String w : s.getWarnings()) {
            Label l = Ui.label("⚠ " + w, "text-warning", "text-small");
            l.setWrapText(true);
            box.getChildren().add(l);
        }
        String modeText = s.getMode().getLabel() + (ctx.settings.isMissingAsZero() ? " · missing = 0" : "");
        box.getChildren().add(Ui.hbox(6, Ui.label(modeText, "text-faint"), Ui.spacer(),
                Ui.linkButton("Grading settings…", () -> {
                    new CategoriesDialog(actions, c).showAndWait();
                })));
        return Ui.panel("Current grade", null, box);
    }

    private static void addCount(GridPane g, int col, String label, int value, String cls) {
        Label v = Ui.label(String.valueOf(value), "section-title");
        if (cls != null) v.getStyleClass().add(cls);
        g.add(v, col, 0);
        g.add(Ui.label(label, "text-faint", "text-small"), col, 1);
    }

    private Node categoryCard(GradeSummary s) {
        VBox box = new VBox(8);
        for (GradeSummary.CategoryGrade cg : s.getCategories()) {
            ProgressBar b = new ProgressBar(cg.percent() == null ? 0 : Math.min(1, cg.percent() / 100));
            b.setMaxWidth(Double.MAX_VALUE);
            b.getStyleClass().add("thin");
            box.getChildren().add(new VBox(4,
                    Ui.hbox(6, Ui.label(cg.name(), "item-title"), Ui.label(NumberUtil.trim(cg.weight()) + "%", "text-faint"), Ui.spacer(),
                            Ui.label(cg.percent() == null ? "—" : NumberUtil.percent(cg.percent()), "text-bold")),
                    b,
                    Ui.label(cg.count() + " graded · " + NumberUtil.trim(cg.earned()) + "/" + NumberUtil.trim(cg.possible()) + " pts", "text-faint", "text-small")));
        }
        return Ui.panel("Categories", null, box);
    }

    private Node trendCard(Course c) {
        List<GradePoint> points = ctx.grades.trend(c);
        if (points.size() < 2) {
            return Ui.panel("Grade trend", null, Ui.label(points.isEmpty() ? "Grade a few assignments to see your trend."
                    : "One more grade is needed to draw a trend.", "text-faint"));
        }
        CategoryAxis x = new CategoryAxis();
        NumberAxis y = new NumberAxis();
        double min = points.stream().mapToDouble(p -> Math.min(p.runningPercent(), p.assignmentPercent())).min().orElse(0);
        double max = points.stream().mapToDouble(p -> Math.max(p.runningPercent(), p.assignmentPercent())).max().orElse(100);
        y.setAutoRanging(false);
        y.setLowerBound(Math.max(0, Math.floor((min - 5) / 10) * 10));
        y.setUpperBound(Math.max(100, Math.ceil((max + 1) / 10) * 10));
        y.setTickUnit(10);
        XYChart.Series<String, Number> running = new XYChart.Series<>();
        running.setName("Course grade");
        XYChart.Series<String, Number> each = new XYChart.Series<>();
        each.setName("Assignment score");
        int i = 1;
        for (GradePoint p : points) {
            String label = (p.date() == null || p.date().getYear() < 1900 ? "#" + i : DateUtil.SHORT.format(p.date())) + "​".repeat(i);
            running.getData().add(new XYChart.Data<>(label, p.runningPercent()));
            each.getData().add(new XYChart.Data<>(label, p.assignmentPercent()));
            i++;
        }
        LineChart<String, Number> chart = new LineChart<>(x, y);
        chart.getData().add(running);
        chart.getData().add(each);
        chart.setAnimated(false);
        chart.setPrefHeight(220);
        chart.setMinHeight(200);
        chart.setLegendVisible(true);
        chart.setCreateSymbols(true);
        for (int k = 0; k < points.size(); k++) {
            GradePoint p = points.get(k);
            Tooltip.install(running.getData().get(k).getNode(), new Tooltip(p.assignmentTitle() + "\nCourse grade: " + NumberUtil.percent(p.runningPercent())));
            Tooltip.install(each.getData().get(k).getNode(), new Tooltip(p.assignmentTitle() + ": " + NumberUtil.percent(p.assignmentPercent())));
        }
        GradePoint last = points.get(points.size() - 1), prev = points.get(points.size() - 2);
        double delta = last.runningPercent() - prev.runningPercent();
        Label change = Ui.label((delta >= 0 ? "▲ " : "▼ ") + NumberUtil.trim(Math.abs(Math.round(delta * 10) / 10.0)) + " pts since last grade",
                delta >= 0 ? "text-success" : "text-danger");
        return Ui.panel("Grade trend", change, chart);
    }

    // ------------------------------------------------------------------ tasks

    private Node tasksCard(Course c) {
        List<Task> tasks = ctx.tasks.list().stream()
                .filter(t -> c.getId().equals(t.getCourseId()) && t.getAssignmentId() == null).toList();
        List<Task> roots = com.studyhub.service.TaskService.buildTree(tasks).stream().filter(t -> !t.isCompleted() || t.getChildren().stream().anyMatch(x -> !x.isCompleted())).toList();
        taskTree.setRoots(roots);
        Node content = roots.isEmpty() ? Ui.label("Study sessions, reminders or projects linked to this class appear here.", "text-faint") : taskTree;
        return Ui.panel("Tasks for this class", Ui.secondary("Add task", "plus", () -> {
            ItemFormDialog.Preset p = new ItemFormDialog.Preset();
            p.category = ItemCategory.PERSONAL_TASK;
            p.courseId = c.getId();
            p.detailed = true;
            actions.quickAdd(p);
        }), content);
    }
}
