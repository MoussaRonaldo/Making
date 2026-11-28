package com.studyhub.view.pages;

import com.studyhub.model.Event;
import com.studyhub.model.Extracurricular;
import com.studyhub.model.Task;
import com.studyhub.util.DateUtil;
import com.studyhub.view.Actions;
import com.studyhub.view.components.Icons;
import com.studyhub.view.components.Ui;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.util.List;

/** Overview of extracurricular activities. */
public class ActivitiesPage extends Page {
    public ActivitiesPage(Actions actions) { super(actions); }

    @Override
    public void refresh() {
        List<Extracurricular> list = ctx.activities.list();
        root.getChildren().setAll(header("Extracurriculars",
                list.isEmpty() ? "Clubs, teams, research, competitions — kept separate from your classes."
                        : list.size() + " activit" + (list.size() == 1 ? "y" : "ies"),
                Ui.primary("New activity", "plus", actions::newActivity)));
        if (list.isEmpty()) {
            root.getChildren().add(Ui.card(null, Ui.emptyState("award", "No activities yet",
                    "Add Science Olympiad, HOSA, research, track & field, clubs… then track their events, competitions, tasks and notes.",
                    Ui.primary("Add an activity", "plus", actions::newActivity))));
            return;
        }
        FlowPane grid = new FlowPane(16, 16);
        for (Extracurricular e : list) grid.getChildren().add(card(e));
        root.getChildren().add(grid);
    }

    private Node card(Extracurricular a) {
        LocalDate today = LocalDate.now();
        List<Event> events = ctx.events.byActivity(a.getId());
        List<Event> upcoming = events.stream().filter(e -> !e.getDate().isBefore(today)).toList();
        List<Task> tasks = ctx.tasks.query(new com.studyhub.service.TaskFilter().activity(a.getId()));
        long open = ctx.tasks.list().stream().filter(t -> a.getId().equals(t.getActivityId()) && !t.isCompleted()).count();

        Region strip = new Region();
        strip.getStyleClass().add("color-strip");
        strip.setStyle("-fx-background-color: " + a.getColor() + ";");
        VBox body = new VBox(8);
        body.setStyle("-fx-padding: 16 18 18 18;");
        Label name = Ui.label(a.getName(), "section-title");
        name.setStyle("-fx-font-size: 16px;");
        name.setWrapText(true);
        body.getChildren().add(name);
        if (a.getRole() != null) body.getChildren().add(Ui.hbox(6, Icons.get("user", 13, "faint"), Ui.label(a.getRole(), "text-muted")));
        if (a.getDescription() != null) {
            Label d = Ui.label(a.getDescription(), "text-muted");
            d.setWrapText(true);
            d.setMaxHeight(38);
            body.getChildren().add(d);
        }
        body.getChildren().add(Ui.hbox(8,
                Ui.badge(upcoming.size() + " upcoming event" + (upcoming.size() == 1 ? "" : "s"), "kind-badge", "kind-event"),
                Ui.badge(open + " open task" + (open == 1 ? "" : "s"), "kind-badge", "kind-task")));
        if (!upcoming.isEmpty()) {
            Event n = upcoming.get(0);
            Label next = Ui.label("Next: " + n.getTitle() + " · " + DateUtil.relative(n.getDate())
                    + (n.getLocation() != null ? " · " + n.getLocation() : ""), "text-faint");
            next.setWrapText(true);
            body.getChildren().add(next);
        } else if (!tasks.isEmpty()) {
            body.getChildren().add(Ui.label("Next task: " + tasks.get(0).getTitle(), "text-faint"));
        }
        VBox card = new VBox(strip, body);
        card.getStyleClass().addAll("card", "flush", "clickable");
        card.setPrefWidth(300);
        card.setMinWidth(260);
        card.setOnMouseClicked(e -> actions.nav().openActivity(a.getId()));
        return card;
    }
}
