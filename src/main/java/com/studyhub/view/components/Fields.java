package com.studyhub.view.components;

import com.studyhub.util.DateUtil;
import com.studyhub.util.DurationUtil;
import com.studyhub.util.NumberUtil;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.function.Function;

/** Form-building and lenient-parsing helpers shared by all dialogs. */
public final class Fields {
    private Fields() {}

    public static VBox field(String label, Node control) {
        Label l = new Label(label);
        l.getStyleClass().add("field-label");
        VBox box = new VBox(5, l, control);
        HBox.setHgrow(box, javafx.scene.layout.Priority.ALWAYS);
        if (control instanceof javafx.scene.layout.Region r) r.setMaxWidth(Double.MAX_VALUE);
        box.setMaxWidth(Double.MAX_VALUE);
        return box;
    }

    public static Label fieldLabel(VBox field) { return (Label) field.getChildren().get(0); }

    public static HBox row(Node... fields) {
        HBox h = new HBox(12, fields);
        for (Node n : fields) HBox.setHgrow(n, javafx.scene.layout.Priority.ALWAYS);
        return h;
    }

    public static void show(Node n, boolean visible) {
        n.setVisible(visible);
        n.setManaged(visible);
    }

    /** Hides a row when none of its children are visible. */
    public static void syncRow(HBox row) {
        boolean any = row.getChildren().stream().anyMatch(Node::isVisible);
        row.setVisible(any);
        row.setManaged(any);
    }

    public static TextField text(String prompt) {
        TextField t = new TextField();
        t.setPromptText(prompt);
        return t;
    }

    /** DatePicker accepting MM/DD/YYYY, YYYY-MM-DD, "today", "tomorrow". Invalid input keeps the old value. */
    public static DatePicker datePicker(LocalDate initial) {
        DatePicker dp = new DatePicker(initial);
        dp.setPromptText("MM/DD/YYYY");
        dp.setConverter(new StringConverter<>() {
            @Override public String toString(LocalDate d) { return DateUtil.formatInputDate(d); }
            @Override public LocalDate fromString(String s) {
                try {
                    return DateUtil.parseDate(s);
                } catch (IllegalArgumentException e) {
                    return dp.getValue();
                }
            }
        });
        dp.setMaxWidth(Double.MAX_VALUE);
        return dp;
    }

    /** Reads a date from the picker's editor text so that invalid typing is reported, not ignored. */
    public static LocalDate readDate(DatePicker dp, String fieldName, boolean required) {
        String text = dp.getEditor().getText();
        LocalDate d;
        if (text != null && !text.isBlank()) {
            try {
                d = DateUtil.parseDate(text);
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException(fieldName + ": " + e.getMessage());
            }
        } else {
            d = null;
        }
        if (d != null && (d.getYear() < 1900 || d.getYear() > 2200))
            throw new IllegalArgumentException(fieldName + ": please enter a realistic year.");
        if (required && d == null) throw new IllegalArgumentException(fieldName + " is required.");
        return d;
    }

    public static LocalTime readTime(TextField f, String fieldName) {
        try {
            return DateUtil.parseTime(f.getText());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(fieldName + ": " + e.getMessage());
        }
    }

    public static Integer readMinutes(TextField f, String fieldName) {
        try {
            return DurationUtil.parseMinutes(f.getText());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(fieldName + ": " + e.getMessage());
        }
    }

    public static Double readNumber(TextField f, String fieldName) {
        return NumberUtil.parseOptional(f.getText(), fieldName);
    }

    public static String trimToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    public static <T> void cells(ComboBox<T> combo, Function<T, String> fn) {
        combo.setCellFactory(lv -> new ListCell<>() {
            @Override protected void updateItem(T item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty ? null : fn.apply(item));
            }
        });
        combo.setButtonCell(combo.getCellFactory().call(null));
        combo.setMaxWidth(Double.MAX_VALUE);
    }
}
