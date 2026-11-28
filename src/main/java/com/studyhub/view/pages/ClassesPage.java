package com.studyhub.view.pages;

import com.studyhub.model.Assignment;
import com.studyhub.model.AssignmentStatus;
import com.studyhub.model.Course;
import com.studyhub.model.GradeSummary;
import com.studyhub.util.NumberUtil;
import com.studyhub.view.Actions;
import com.studyhub.view.components.Icons;
import com.studyhub.view.components.Ui;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Grid of class cards with current grade and upcoming work. */
public class ClassesPage extends Page {
    public ClassesPage(Actions actions) { super(actions); }

    @Override
    public void refresh() {
        List<Course> courses = ctx.courses.list();
        double sum = 0;
        int graded = 0;
        FlowPane grid = new FlowPane(16, 16);
        for (Course c : courses) {
            GradeSummary s = ctx.grades.summarize(c);
            if (s.getPercent() != null) {
                sum += s.getPercent();
                graded++;
            }
            grid.getChildren().add(card(c, s));
        }
        String sub = courses.isEmpty() ? "Add your classes to track assignments, tests and grades."
                : courses.size() + " class" + (courses.size() == 1 ? "" : "es")
                + (graded > 0 ? " · average " + NumberUtil.percent(sum / graded) : "");
        root.getChildren().setAll(header("Classes", sub, Ui.primary("New class", "plus", actions::newCourse)));
        if (courses.isEmpty()) {
            VBox empty = Ui.card(null, Ui.emptyState("book", "No classes yet",
                    "Create a class, then add assignments, quizzes, tests and projects. Grades are calculated automatically.",
                    Ui.primary("Create your first class", "plus", actions::newCourse)));
            root.getChildren().add(empty);
        } else {
            root.getChildren().add(grid);
        }
    }

    private Node card(Course c, GradeSummary s) {
        List<Assignment> list = ctx.assignments.byCourse(c.getId());
        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();
        long upcoming = list.stream().filter(a -> a.getStatus() == AssignmentStatus.NOT_COMPLETED && a.getDueDate() != null
                && !a.isOverdue(now) && !a.getDueDate().isAfter(today.plusDays(14))).count();
        Assignment next = list.stream().filter(a -> a.getStatus() == AssignmentStatus.NOT_COMPLETED && a.getDueDate() != null && !a.isOverdue(now))
                .findFirst().orElse(null);

        Region strip = new Region();
        strip.getStyleClass().add("color-strip");
        strip.setStyle("-fx-background-color: " + c.getColor() + ";");

        Label name = Ui.label(c.getName(), "section-title");
        name.setStyle("-fx-font-size: 16px;");
        name.setWrapText(true);
        VBox body = new VBox(10);
        body.setStyle("-fx-padding: 16 18 18 18;");
        body.getChildren().add(name);
        if (c.getTeacher() != null || c.getRoom() != null) {
            body.getChildren().add(Ui.hbox(6, Icons.get("user", 13, "faint"),
                    Ui.label((c.getTeacher() == null ? "" : c.getTeacher()) + (c.getRoom() == null ? "" : (c.getTeacher() == null ? "" : " · ") + c.getRoom()), "text-muted")));
        }
        Label pct = Ui.label(s.getPercent() == null ? "—" : NumberUtil.percent(s.getPercent()), "big-number");
        pct.setStyle("-fx-font-size: 28px;");
        Label letter = Ui.gradePill(s.getPercent());
        letter.setText(s.getLetter().equals("—") ? "No grades yet" : s.getLetter());
        body.getChildren().add(Ui.hbox(10, pct, letter));
        ProgressBar bar = new ProgressBar(s.getPercent() == null ? 0 : Math.min(1, s.getPercent() / 100));
        bar.setMaxWidth(Double.MAX_VALUE);
        bar.getStyleClass().add("thin");
        bar.setStyle("-fx-accent: " + c.getColor() + ";");
        body.getChildren().add(bar);

        StringBuilder sb = new StringBuilder();
        sb.append(upcoming).append(" upcoming");
        if (s.getMissingCount() > 0) sb.append(" · ").append(s.getMissingCount()).append(" missing");
        if (s.getUngradedCount() > 0) sb.append(" · ").append(s.getUngradedCount()).append(" ungraded");
        Label meta = Ui.label(sb.toString(), s.getMissingCount() > 0 ? "text-danger" : "text-muted");
        body.getChildren().add(meta);
        if (next != null) {
            Label n = Ui.label("Next: " + next.getTitle() + " · " + com.studyhub.util.DateUtil.relative(next.getDueDate()), "text-faint");
            n.setWrapText(true);
            body.getChildren().add(n);
        }

        VBox card = new VBox(strip, body);
        card.getStyleClass().addAll("card", "flush", "clickable");
        card.setPrefWidth(290);
        card.setMinWidth(260);
        card.setOnMouseClicked(e -> actions.nav().openCourse(c.getId()));
        return card;
    }
}
