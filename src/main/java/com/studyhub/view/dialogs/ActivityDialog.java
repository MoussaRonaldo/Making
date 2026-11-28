package com.studyhub.view.dialogs;

import com.studyhub.model.Extracurricular;
import com.studyhub.service.ExtracurricularService;
import com.studyhub.view.Actions;
import com.studyhub.view.components.Fields;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

/** Create or edit an extracurricular activity. */
public class ActivityDialog extends FormDialog<Extracurricular> {
    private final Actions actions;
    private final Extracurricular activity;
    private final TextField name = Fields.text("e.g. Science Olympiad");
    private final TextField role = Fields.text("e.g. Captain, Member, Researcher");
    private final TextArea description = new TextArea();
    private final TextArea notes = new TextArea();
    private final ColorSwatches colors;

    public ActivityDialog(Actions actions, Extracurricular existing) {
        super(actions.owner(), existing == null ? "New activity" : "Edit activity", existing == null ? "Create activity" : "Save");
        this.actions = actions;
        this.activity = existing == null ? new Extracurricular() : existing;
        colors = new ColorSwatches(ExtracurricularService.PALETTE,
                existing == null ? actions.ctx().activities.nextColor() : existing.getColor());
        name.setText(activity.getName());
        role.setText(activity.getRole());
        description.setText(activity.getDescription());
        description.setPromptText("What is this activity about?");
        description.setPrefRowCount(3);
        description.setWrapText(true);
        notes.setText(activity.getNotes());
        notes.setPromptText("Notes, contacts, links, meeting schedule…");
        notes.setPrefRowCount(3);
        notes.setWrapText(true);
        VBox form = new VBox(14,
                Fields.field("Name *", name),
                Fields.field("Your role", role),
                Fields.field("Colour", colors),
                Fields.field("Description", description),
                Fields.field("Notes", notes),
                error);
        form.setPrefWidth(480);
        getDialogPane().setContent(form);
        setOnShown(e -> name.requestFocus());
    }

    @Override
    protected Extracurricular submit() {
        activity.setName(name.getText());
        activity.setRole(Fields.trimToNull(role.getText()));
        activity.setDescription(Fields.trimToNull(description.getText()));
        activity.setNotes(Fields.trimToNull(notes.getText()));
        activity.setColor(colors.getSelected());
        return actions.ctx().activities.save(activity);
    }
}
