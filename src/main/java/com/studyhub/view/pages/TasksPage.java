package com.studyhub.view.pages;

import com.studyhub.model.Priority;
import com.studyhub.model.Task;
import com.studyhub.service.TaskFilter;
import com.studyhub.view.Actions;
import com.studyhub.view.components.Fields;
import com.studyhub.view.components.Icons;
import com.studyhub.view.components.TaskTree;
import com.studyhub.view.components.Ui;
import javafx.collections.FXCollections;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** All general tasks and projects with filtering, sorting and hierarchical subtasks. */
public class TasksPage extends Page {
    private final TaskFilter filter = new TaskFilter();
    private final TaskTree tree;
    private final VBox listHolder = new VBox();
    private final TextField search = new TextField();
    private final ComboBox<TaskFilter.Status> status = new ComboBox<>(FXCollections.observableArrayList(TaskFilter.Status.values()));
    private final ComboBox<TaskFilter.Category> category = new ComboBox<>(FXCollections.observableArrayList(TaskFilter.Category.values()));
    private final ComboBox<Priority> priority = new ComboBox<>();
    private final ComboBox<TaskFilter.Sort> sort = new ComboBox<>(FXCollections.observableArrayList(TaskFilter.Sort.values()));
    private final javafx.scene.control.Label countLabel = Ui.label("", "text-muted");
    private final Node toolbar;

    public TasksPage(Actions actions) {
        super(actions);
        tree = new TaskTree(actions);
        search.setPromptText("Filter tasks…");
        search.setPrefWidth(240);
        search.setStyle("-fx-padding: 7 10 7 30;");
        StackPane searchBox = new StackPane(search, Icons.get("search", 14, "faint"));
        StackPane.setAlignment(searchBox.getChildren().get(1), javafx.geometry.Pos.CENTER_LEFT);
        StackPane.setMargin(searchBox.getChildren().get(1), new javafx.geometry.Insets(0, 0, 0, 10));
        search.textProperty().addListener((o, a, b) -> {
            filter.text = b;
            renderList();
        });
        Fields.cells(status, s -> switch (s) {
            case ALL -> "All statuses";
            case ACTIVE -> "Active";
            case COMPLETED -> "Completed";
            case OVERDUE -> "Overdue";
            case TODAY -> "Due today / overdue";
            case THIS_WEEK -> "Due this week";
            case NO_DATE -> "No due date";
        });
        Fields.cells(category, c -> switch (c) {
            case ALL -> "All categories";
            case PERSONAL -> "Personal";
            case SCHOOL -> "School";
            case EXTRACURRICULAR -> "Extracurricular";
            case PROJECTS -> "Projects only";
        });
        List<Priority> ps = new ArrayList<>();
        ps.add(null);
        ps.addAll(List.of(Priority.values()));
        priority.setItems(FXCollections.observableArrayList(ps));
        Fields.cells(priority, p -> p == null ? "Any priority" : p.getLabel() + " priority");
        Fields.cells(sort, s -> switch (s) {
            case DUE_DATE -> "Sort: due date";
            case PRIORITY -> "Sort: priority";
            case TITLE -> "Sort: title";
            case CREATED -> "Sort: newest";
            case STATUS -> "Sort: status";
        });
        status.setValue(filter.status);
        category.setValue(filter.category);
        priority.setValue(null);
        sort.setValue(filter.sort);
        for (ComboBox<?> c : List.of(status, category, priority, sort)) {
            c.setMaxWidth(190);
            c.valueProperty().addListener((o, a, b) -> {
                filter.status = status.getValue() == null ? TaskFilter.Status.ACTIVE : status.getValue();
                filter.category = category.getValue() == null ? TaskFilter.Category.ALL : category.getValue();
                filter.priority = priority.getValue();
                filter.sort = sort.getValue() == null ? TaskFilter.Sort.DUE_DATE : sort.getValue();
                renderList();
            });
        }
        HBox bar = Ui.hbox(10, searchBox, status, category, priority, sort, Ui.spacer(),
                Ui.linkButton("Reset", () -> {
                    search.clear();
                    status.setValue(TaskFilter.Status.ACTIVE);
                    category.setValue(TaskFilter.Category.ALL);
                    priority.setValue(null);
                    sort.setValue(TaskFilter.Sort.DUE_DATE);
                }));
        toolbar = bar;
    }

    @Override
    public void refresh() {
        long open = ctx.tasks.list().stream().filter(t -> !t.isCompleted()).count();
        long projects = ctx.tasks.list().stream().filter(t -> t.isProject() && !t.isCompleted()).count();
        root.getChildren().setAll(
                header("Tasks", open + " open task" + (open == 1 ? "" : "s") + (projects > 0 ? " · " + projects + " active project" + (projects == 1 ? "" : "s") : ""),
                        Ui.secondary("New project", "folder", () -> actions.newTask(null, true)),
                        Ui.primary("New task", "plus", () -> actions.newTask(null, false))),
                toolbar);
        TextField add = new TextField();
        add.setPromptText("+  Quick task — type a title and press Enter");
        add.getStyleClass().add("inline-add");
        add.setOnAction(e -> {
            if (add.getText().isBlank()) return;
            Task t = new Task(add.getText().trim());
            if (filter.status == TaskFilter.Status.TODAY) t.setDueDate(LocalDate.now());
            if (actions.attempt(() -> ctx.tasks.save(t))) actions.nav().toast().show("Added “" + t.getTitle() + "”");
        });
        VBox card = Ui.panel("Your tasks", countLabel, add, listHolder);
        root.getChildren().add(card);
        renderList();
    }

    private void renderList() {
        List<Task> roots = ctx.tasks.query(filter);
        countLabel.setText(roots.size() + " shown");
        if (roots.isEmpty()) {
            boolean filtered = (filter.text != null && !filter.text.isBlank()) || filter.priority != null
                    || filter.category != TaskFilter.Category.ALL || filter.status != TaskFilter.Status.ACTIVE;
            listHolder.getChildren().setAll(filtered
                    ? Ui.emptyState("search", "No matching tasks", "Try a different filter or reset the filters.", null)
                    : Ui.emptyState("tasks", "No open tasks", "Add personal to-dos, recurring habits or projects with subtasks.",
                    Ui.primary("New task", "plus", () -> actions.newTask(null, false))));
        } else {
            tree.setRoots(roots);
            listHolder.getChildren().setAll(tree);
        }
    }
}
