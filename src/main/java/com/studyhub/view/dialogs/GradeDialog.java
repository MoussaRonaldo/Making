package com.studyhub.view.dialogs;

import com.studyhub.model.Assignment;
import com.studyhub.model.AssignmentStatus;
import com.studyhub.model.GradeSummary;
import com.studyhub.service.ValidationException;
import com.studyhub.util.NumberUtil;
import com.studyhub.view.Actions;
import com.studyhub.view.components.Fields;
import com.studyhub.view.components.Ui;
import javafx.event.ActionEvent;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

/** Enter or clear the score for an assignment/test. */
public class GradeDialog extends FormDialog<Assignment> {
    private final Actions actions;
    private final Assignment assignment;
    private final TextField earned = Fields.text("Points earned");
    private final TextField possible = Fields.text("Points possible");
    private final Label preview = Ui.label("", "section-title");

    public GradeDialog(Actions actions, Assignment a) {
        super(actions.owner(), "Grade “" + a.getTitle() + "”", "Save grade");
        this.actions = actions;
        this.assignment = a;
        earned.setText(a.getPointsEarned() == null ? "" : NumberUtil.trim(a.getPointsEarned()));
        possible.setText(a.getPointsPossible() == null ? "" : NumberUtil.trim(a.getPointsPossible()));
        earned.textProperty().addListener((o, x, y) -> updatePreview());
        possible.textProperty().addListener((o, x, y) -> updatePreview());
        updatePreview();

        if (a.getStatus() == AssignmentStatus.GRADED) {
            ButtonType clear = new ButtonType("Remove grade", ButtonBar.ButtonData.LEFT);
            getDialogPane().getButtonTypes().add(0, clear);
            Button b = (Button) getDialogPane().lookupButton(clear);
            b.getStyleClass().add("danger");
            b.addEventFilter(ActionEvent.ACTION, e -> actions.attempt(() -> actions.ctx().assignments.clearGrade(a.getId())));
        }
        Label hint = Ui.label("Scores above the points possible count as extra credit. A grade marks the item as completed.", "field-hint");
        hint.setWrapText(true);
        VBox form = new VBox(14,
                Fields.row(Fields.field("Points earned *", earned), Fields.field("Points possible", possible)),
                preview, hint, error);
        form.setPrefWidth(420);
        getDialogPane().setContent(form);
        setOnShown(e -> earned.requestFocus());
    }

    private void updatePreview() {
        try {
            Double e = NumberUtil.parseOptional(earned.getText(), "Earned");
            Double p = NumberUtil.parseOptional(possible.getText(), "Possible");
            if (e != null && p != null && p > 0) {
                double pct = e / p * 100;
                preview.setText(NumberUtil.percent(pct) + "  ·  " + GradeSummary.letterFor(pct));
            } else preview.setText("—");
        } catch (IllegalArgumentException ex) {
            preview.setText("—");
        }
    }

    @Override
    protected Assignment submit() {
        Double e = Fields.readNumber(earned, "Points earned");
        Double p = Fields.readNumber(possible, "Points possible");
        if (e == null) throw new ValidationException("Enter the points earned.");
        return actions.ctx().assignments.grade(assignment.getId(), e, p);
    }
}
