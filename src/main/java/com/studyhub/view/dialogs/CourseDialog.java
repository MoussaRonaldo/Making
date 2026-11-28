package com.studyhub.view.dialogs;

import com.studyhub.model.Course;
import com.studyhub.model.GradingMode;
import com.studyhub.service.CourseService;
import com.studyhub.view.Actions;
import com.studyhub.view.components.Fields;
import javafx.collections.FXCollections;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

/** Create or edit a class. */
public class CourseDialog extends FormDialog<Course> {
    private final Actions actions;
    private final Course course;
    private final TextField name = Fields.text("e.g. AP Chemistry");
    private final TextField teacher = Fields.text("e.g. Ms. Rivera");
    private final TextField room = Fields.text("Room / period (optional)");
    private final TextArea description = new TextArea();
    private final ComboBox<GradingMode> mode = new ComboBox<>(FXCollections.observableArrayList(GradingMode.values()));
    private final ColorSwatches colors;

    public CourseDialog(Actions actions, Course existing) {
        super(actions.owner(), existing == null ? "New class" : "Edit class", existing == null ? "Create class" : "Save");
        this.actions = actions;
        this.course = existing == null ? new Course() : existing;
        colors = new ColorSwatches(CourseService.PALETTE, existing == null ? actions.ctx().courses.nextColor() : existing.getColor());
        name.setText(course.getName());
        teacher.setText(course.getTeacher());
        room.setText(course.getRoom());
        description.setText(course.getDescription());
        description.setPromptText("Optional notes about the class, grading policy, office hours…");
        description.setPrefRowCount(3);
        description.setWrapText(true);
        mode.setValue(course.getGradingMode());
        Fields.cells(mode, GradingMode::getLabel);

        VBox form = new VBox(14,
                Fields.field("Class name *", name),
                Fields.row(Fields.field("Teacher", teacher), Fields.field("Room / period", room)),
                Fields.field("Grading", mode),
                Fields.field("Colour", colors),
                Fields.field("Description", description),
                error);
        form.setPrefWidth(480);
        getDialogPane().setContent(form);
        setOnShown(e -> name.requestFocus());
    }

    @Override
    protected Course submit() {
        course.setName(name.getText());
        course.setTeacher(Fields.trimToNull(teacher.getText()));
        course.setRoom(Fields.trimToNull(room.getText()));
        course.setDescription(Fields.trimToNull(description.getText()));
        course.setColor(colors.getSelected());
        course.setGradingMode(mode.getValue());
        return actions.ctx().courses.save(course);
    }
}
