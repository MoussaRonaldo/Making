package com.studyhub.view.dialogs;

import com.studyhub.repository.DataAccessException;
import com.studyhub.service.ValidationException;
import com.studyhub.view.components.Fields;
import javafx.event.ActionEvent;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.stage.Window;

/**
 * Base dialog with a primary "Save" button that runs {@link #submit()}; on validation errors the
 * message is shown inline and the dialog stays open, so no input is lost.
 */
abstract class FormDialog<R> extends Dialog<R> {
    protected final Label error = new Label();
    protected final ButtonType saveType;
    private R result;

    FormDialog(Window owner, String title, String saveText) {
        setTitle(title);
        setHeaderText(title);
        saveType = new ButtonType(saveText, ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().setAll(ButtonType.CANCEL, saveType);
        Dialogs.style(this, owner);
        Button save = (Button) getDialogPane().lookupButton(saveType);
        save.getStyleClass().add("primary");
        save.addEventFilter(ActionEvent.ACTION, e -> {
            error.setText("");
            Fields.show(error, false);
            try {
                result = submit();
            } catch (ValidationException | IllegalArgumentException | DataAccessException ex) {
                error.setText(ex.getMessage());
                Fields.show(error, true);
                e.consume();
            }
        });
        error.getStyleClass().add("form-error");
        error.setMaxWidth(Double.MAX_VALUE);
        Fields.show(error, false);
        setResultConverter(b -> b == saveType ? result : null);
    }

    /** Validates and persists; throw ValidationException/IllegalArgumentException to keep the dialog open. */
    protected abstract R submit();
}
