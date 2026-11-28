package com.studyhub.view.dialogs;

import com.studyhub.model.Course;
import com.studyhub.model.GradeCategory;
import com.studyhub.model.GradingMode;
import com.studyhub.util.NumberUtil;
import com.studyhub.view.Actions;
import com.studyhub.view.components.Fields;
import com.studyhub.view.components.Ui;
import javafx.collections.FXCollections;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;

/** Edit a course's grading mode and weighted categories. */
public class CategoriesDialog extends FormDialog<Boolean> {
    private final Actions actions;
    private final Course course;
    private final ComboBox<GradingMode> mode = new ComboBox<>(FXCollections.observableArrayList(GradingMode.values()));
    private final VBox rows = new VBox(8);
    private final Label total = Ui.label("", "text-muted");
    private final List<Row> rowList = new ArrayList<>();

    private record Row(GradeCategory category, TextField name, TextField weight, HBox node) {}

    public CategoriesDialog(Actions actions, Course course) {
        super(actions.owner(), "Grading for " + course.getName(), "Save");
        this.actions = actions;
        this.course = course;
        mode.setValue(course.getGradingMode());
        Fields.cells(mode, GradingMode::getLabel);
        for (GradeCategory g : actions.ctx().courses.categories(course.getId())) addRow(g);
        if (rowList.isEmpty()) {
            addRow(new GradeCategory(course.getId(), "Homework", 30));
            addRow(new GradeCategory(course.getId(), "Quizzes", 20));
            addRow(new GradeCategory(course.getId(), "Tests", 50));
        }
        Label hint = Ui.label("With weighted grading, each category's average is multiplied by its weight. "
                + "Assign assignments to categories when editing them.", "field-hint");
        hint.setWrapText(true);
        VBox form = new VBox(14, Fields.field("Grading mode", mode), Ui.label("Categories", "field-label"), rows,
                Ui.hbox(10, Ui.secondary("Add category", "plus", () -> addRow(new GradeCategory(course.getId(), "", 0))), Ui.spacer(), total),
                hint, error);
        form.setPrefWidth(480);
        getDialogPane().setContent(form);
        updateTotal();
    }

    private void addRow(GradeCategory g) {
        TextField n = Fields.text("Category name");
        n.setText(g.getName());
        TextField w = Fields.text("%");
        w.setText(g.getId() == null && g.getWeight() == 0 ? "" : NumberUtil.trim(g.getWeight()));
        w.setPrefWidth(80);
        w.textProperty().addListener((o, a, b) -> updateTotal());
        HBox node = new HBox(8);
        Row row = new Row(g, n, w, node);
        node.getChildren().addAll(Ui.grow(n), w, Ui.label("%", "text-muted"), Ui.iconButton("trash", "Remove", () -> {
            rowList.remove(row);
            rows.getChildren().remove(node);
            updateTotal();
        }));
        node.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        rowList.add(row);
        rows.getChildren().add(node);
    }

    private void updateTotal() {
        double sum = 0;
        for (Row r : rowList) {
            try {
                Double d = NumberUtil.parseOptional(r.weight().getText(), "Weight");
                if (d != null) sum += d;
            } catch (IllegalArgumentException ignored) { }
        }
        total.setText("Total: " + NumberUtil.trim(sum) + "%");
        total.getStyleClass().removeAll("text-success", "text-warning");
        total.getStyleClass().add(Math.abs(sum - 100) < 0.01 ? "text-success" : "text-warning");
    }

    @Override
    protected Boolean submit() {
        List<GradeCategory> list = new ArrayList<>();
        for (Row r : rowList) {
            if (r.name().getText().isBlank() && r.weight().getText().isBlank()) continue;
            Double w = Fields.readNumber(r.weight(), "Weight for " + r.name().getText());
            r.category().setName(r.name().getText());
            r.category().setWeight(w == null ? 0 : w);
            list.add(r.category());
        }
        actions.ctx().courses.saveCategories(course.getId(), mode.getValue(), list);
        return true;
    }
}
