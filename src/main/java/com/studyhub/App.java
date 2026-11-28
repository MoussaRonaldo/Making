package com.studyhub;

import com.studyhub.repository.Database;
import com.studyhub.service.SettingsService;
import com.studyhub.util.AppPaths;
import com.studyhub.view.MainView;
import com.studyhub.view.Theme;
import com.studyhub.view.dialogs.Dialogs;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.control.Label;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.stage.Stage;

/** JavaFX entry point. */
public class App extends Application {
    private AppContext ctx;

    @Override
    public void start(Stage stage) {
        try {
            ctx = new AppContext(new Database(AppPaths.database()));
        } catch (RuntimeException e) {
            e.printStackTrace();
            Dialogs.error(null, "StudyHub could not start",
                    "The database at " + AppPaths.database() + " could not be opened:\n\n" + e.getMessage());
            Platform.exit();
            return;
        }
        try {
            ctx.backup.autoBackup(AppPaths.backups());
        } catch (RuntimeException e) {
            System.err.println("Automatic backup failed: " + e.getMessage());
        }
        Theme.setDark(ctx.settings.getTheme() == SettingsService.Theme.DARK);

        MainView main = new MainView(ctx, stage);
        Scene scene = new Scene(main.root(), 1360, 880);
        Theme.apply(scene.getRoot());
        stage.setScene(scene);
        stage.setTitle("StudyHub — Academic Manager");
        stage.setMinWidth(980);
        stage.setMinHeight(660);
        stage.getIcons().add(icon());
        Thread.setDefaultUncaughtExceptionHandler((t, ex) -> {
            ex.printStackTrace();
            Platform.runLater(() -> Dialogs.error(stage, "Unexpected error", String.valueOf(ex.getMessage())));
        });
        stage.show();
        main.onShown();
    }

    private static WritableImage icon() {
        Label s = new Label("S");
        s.setStyle("-fx-text-fill: white; -fx-font-size: 40px; -fx-font-weight: bold;");
        StackPane p = new StackPane(s);
        p.setStyle("-fx-background-color: #5b5bd6; -fx-background-radius: 14;");
        p.setPrefSize(64, 64);
        new Scene(p);
        p.applyCss();
        p.layout();
        SnapshotParameters sp = new SnapshotParameters();
        sp.setFill(Color.TRANSPARENT);
        return p.snapshot(sp, null);
    }

    @Override
    public void stop() {
        if (ctx != null) ctx.close();
    }
}
