package com.studyhub.view.pages;

import com.studyhub.repository.Migrations;
import com.studyhub.service.SettingsService;
import com.studyhub.util.AppPaths;
import com.studyhub.view.Actions;
import com.studyhub.view.Theme;
import com.studyhub.view.components.Fields;
import com.studyhub.view.components.Ui;
import com.studyhub.view.dialogs.Dialogs;
import javafx.collections.FXCollections;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.io.File;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

/** Preferences, backup/restore/export and data management. */
public class SettingsPage extends Page {
    public SettingsPage(Actions actions) { super(actions); }

    @Override
    public void refresh() {
        SettingsService s = ctx.settings;
        root.getChildren().setAll(header("Settings", "Preferences, backups and data."));

        // profile
        TextField name = Fields.text("Your first name");
        name.setText(s.getStudentName());
        name.setPrefWidth(260);
        Runnable saveName = () -> {
            if (!name.getText().trim().equals(s.getStudentName())) s.setStudentName(name.getText());
        };
        name.setOnAction(e -> saveName.run());
        name.focusedProperty().addListener((o, a, b) -> { if (!b) saveName.run(); });
        Node profile = Ui.panel("Profile", null, Fields.field("Name (used in the dashboard greeting)", name));

        // appearance
        HBox theme = Ui.segmented(List.of(SettingsService.Theme.LIGHT, SettingsService.Theme.DARK), s.getTheme(),
                t -> t == SettingsService.Theme.LIGHT ? "☀  Light" : "☾  Dark", t -> {
                    s.setTheme(t);
                    Theme.setDark(t == SettingsService.Theme.DARK);
                });
        Node appearance = Ui.panel("Appearance", null, Fields.field("Theme", theme));

        // grades
        CheckBox zero = new CheckBox("Count missing work (past due and not completed) as zero");
        zero.getStyleClass().add("square");
        zero.setSelected(s.isMissingAsZero());
        zero.setWrapText(true);
        zero.setOnAction(e -> s.setMissingAsZero(zero.isSelected()));
        Label zeroHint = Ui.label("Completed-but-ungraded work is never counted as zero.", "field-hint");
        zeroHint.setWrapText(true);
        Node grades = Ui.panel("Grades", null, zero, zeroHint);

        // calendar & dashboard
        ComboBox<DayOfWeek> week = new ComboBox<>(FXCollections.observableArrayList(DayOfWeek.SUNDAY, DayOfWeek.MONDAY));
        Fields.cells(week, d -> d == DayOfWeek.SUNDAY ? "Sunday" : "Monday");
        week.setValue(s.getWeekStart());
        week.valueProperty().addListener((o, a, b) -> { if (b != null) s.setWeekStart(b); });
        week.setMaxWidth(200);
        Spinner<Integer> days = new Spinner<>(1, 60, s.getUpcomingDays());
        days.setEditable(true);
        days.setMaxWidth(120);
        days.valueProperty().addListener((o, a, b) -> { if (b != null) s.setUpcomingDays(b); });
        Node calendar = Ui.panel("Calendar & dashboard", null,
                Fields.row(Fields.field("Week starts on", week), Fields.field("\"Upcoming\" window (days)", days)));

        // reminders
        CheckBox remind = new CheckBox("Show a reminder of overdue and due-today items when StudyHub opens");
        remind.getStyleClass().add("square");
        remind.setSelected(s.isStartupReminders());
        remind.setWrapText(true);
        remind.setOnAction(e -> s.setStartupReminders(remind.isSelected()));
        Label remindHint = Ui.label("While the app is open, items due within the next hour also trigger a notification.", "field-hint");
        remindHint.setWrapText(true);
        Node reminders = Ui.panel("Notifications", null, remind, remindHint);

        root.getChildren().add(new FlowPane(18, 18, profile, appearance, grades, calendar, reminders));
        ((FlowPane) root.getChildren().get(1)).getChildren().forEach(n -> ((VBox) n).setPrefWidth(420));

        root.getChildren().add(dataCard());
        root.getChildren().add(dangerCard());
        root.getChildren().add(aboutCard());
    }

    private Node dataCard() {
        Path backups = AppPaths.backups();
        CheckBox auto = new CheckBox("Create an automatic backup once a day (keeps the latest 10)");
        auto.getStyleClass().add("square");
        auto.setSelected(ctx.settings.isAutoBackup());
        auto.setOnAction(e -> ctx.settings.setAutoBackup(auto.isSelected()));

        FlowPane buttons = new FlowPane(10, 10,
                Ui.secondary("Export backup (JSON)…", "download", this::exportJson),
                Ui.secondary("Restore from file…", "upload", this::importJson),
                Ui.secondary("Backup now", "database", () -> {
                    Path p = backups.resolve(ctx.backup.timestampedName("manual", "json"));
                    if (actions.attempt(() -> ctx.backup.exportJson(p))) {
                        actions.nav().toast().show("Backup saved to " + p.getFileName());
                        refresh();
                    }
                }),
                Ui.secondary("Export database file…", "database", this::exportDb),
                Ui.secondary("Export grades (CSV)…", "file", this::exportCsv));

        VBox list = new VBox(2);
        List<Path> files = ctx.backup.listBackups(backups);
        if (files.isEmpty()) list.getChildren().add(Ui.label("No backups yet.", "text-faint"));
        for (Path p : files.stream().limit(6).toList()) {
            LocalDateTime when = LocalDateTime.ofInstant(Instant.ofEpochMilli(p.toFile().lastModified()), ZoneId.systemDefault());
            HBox row = Ui.hbox(10, Ui.label(p.getFileName().toString(), "item-title"),
                    Ui.label(com.studyhub.util.DateUtil.MEDIUM.format(when) + " · " + com.studyhub.util.DateUtil.formatTime(when.toLocalTime())
                            + " · " + Math.max(1, p.toFile().length() / 1024) + " KB", "item-sub"),
                    Ui.spacer(), Ui.linkButton("Restore", () -> restore(p)));
            row.getStyleClass().add("item-row");
            list.getChildren().add(row);
        }
        Label folder = Ui.label("Backup folder: " + backups.toAbsolutePath(), "field-hint");
        folder.setWrapText(true);
        return Ui.panel("Data & backups", null,
                Ui.label("Everything is saved automatically to a local SQLite database as you work.", "text-muted"),
                buttons, auto, Ui.label("Recent backups", "field-label"), list, folder);
    }

    private Node dangerCard() {
        return Ui.panel("Danger zone", null,
                Ui.label("Permanently delete every class, assignment, grade, activity, event and task. Settings are kept.", "text-muted"),
                Ui.hbox(10, deleteAllButton()));
    }

    private Node deleteAllButton() {
        javafx.scene.control.Button b = Ui.button("Delete all data…", "trash", "danger");
        b.setOnAction(e -> deleteAll());
        return b;
    }

    private Node aboutCard() {
        Label l = Ui.label("StudyHub 1.0 · database schema v" + Migrations.currentVersion(ctx.db) + "\n" + AppPaths.database().toAbsolutePath(), "text-muted");
        l.setWrapText(true);
        Node card = Ui.panel("About", null, l, Ui.label("Shortcuts: Ctrl+N quick add · Ctrl+F search · Ctrl+1…6 switch pages", "field-hint"));
        return card;
    }

    private void deleteAll() {
        if (!Dialogs.confirm(actions.owner(), "Delete all data?",
                "This permanently removes all classes, assignments, grades, activities, events and tasks. "
                        + "A safety backup will be written to the backup folder first.", "Delete everything", true)) return;
        Path safety = AppPaths.backups().resolve(ctx.backup.timestampedName("before-delete", "json"));
        if (actions.attempt(() -> {
            ctx.backup.exportJson(safety);
            ctx.backup.deleteAllData();
        })) actions.nav().toast().show("All data deleted. A safety backup was saved as " + safety.getFileName());
    }

    private FileChooser chooser(String title, String desc, String ext, String initialName) {
        FileChooser fc = new FileChooser();
        fc.setTitle(title);
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter(desc, "*." + ext));
        if (initialName != null) fc.setInitialFileName(initialName);
        File home = new File(System.getProperty("user.home"));
        if (home.isDirectory()) fc.setInitialDirectory(home);
        return fc;
    }

    private void exportJson() {
        File f = chooser("Export backup", "StudyHub backup", "json", ctx.backup.timestampedName("studyhub-backup", "json")).showSaveDialog(actions.owner());
        if (f != null && actions.attempt(() -> ctx.backup.exportJson(f.toPath()))) actions.nav().toast().show("Backup exported to " + f.getName());
    }

    private void exportDb() {
        File f = chooser("Export database", "SQLite database", "db", ctx.backup.timestampedName("studyhub", "db")).showSaveDialog(actions.owner());
        if (f != null && actions.attempt(() -> ctx.backup.exportDatabaseCopy(f.toPath()))) actions.nav().toast().show("Database copied to " + f.getName());
    }

    private void exportCsv() {
        File f = chooser("Export grades", "CSV spreadsheet", "csv", "studyhub-grades.csv").showSaveDialog(actions.owner());
        if (f != null && actions.attempt(() -> ctx.backup.exportAssignmentsCsv(f.toPath()))) actions.nav().toast().show("Grades exported to " + f.getName());
    }

    private void importJson() {
        File f = chooser("Restore backup", "StudyHub backup", "json", null).showOpenDialog(actions.owner());
        if (f != null) restore(f.toPath());
    }

    private void restore(Path p) {
        if (!Dialogs.confirm(actions.owner(), "Restore backup?",
                "All current data will be replaced with the contents of “" + p.getFileName() + "”. "
                        + "A safety backup of your current data is saved first.", "Restore", true)) return;
        Path safety = AppPaths.backups().resolve(ctx.backup.timestampedName("before-restore", "json"));
        if (actions.attempt(() -> {
            ctx.backup.exportJson(safety);
            ctx.backup.importJson(p);
        })) {
            Theme.setDark(ctx.settings.getTheme() == SettingsService.Theme.DARK);
            actions.nav().toast().show("Backup restored");
        }
    }
}
