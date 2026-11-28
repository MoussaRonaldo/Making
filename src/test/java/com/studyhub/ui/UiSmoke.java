package com.studyhub.ui;

import com.studyhub.AppContext;
import com.studyhub.model.*;
import com.studyhub.repository.Database;
import com.studyhub.view.MainView;
import com.studyhub.view.Navigator;
import com.studyhub.view.Theme;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Labeled;
import javafx.scene.control.TextField;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.stage.Stage;
import javafx.stage.Window;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;

/**
 * Headless GUI smoke test (run under Xvfb). Drives the real UI: navigates every page, opens dialogs,
 * submits Quick Add through the form, and writes screenshots to the directory given as arg 0.
 * Not a JUnit test because it needs a display.
 */
public class UiSmoke extends Application {
    static Path out;
    static final List<String> failures = new ArrayList<>();
    static final CountDownLatch done = new CountDownLatch(1);

    public static void main(String[] args) throws Exception {
        out = Path.of(args.length > 0 ? args[0] : "target/screens");
        Files.createDirectories(out);
        Path home = Files.createTempDirectory("studyhub-ui");
        System.setProperty("studyhub.home", home.toString());
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            e.printStackTrace();
            failures.add("Uncaught: " + e);
        });
        new Thread(() -> Application.launch(UiSmoke.class)).start();
        done.await();
        System.out.println(failures.isEmpty() ? "UI SMOKE OK" : "UI SMOKE FAILURES:\n" + String.join("\n", failures));
        System.exit(failures.isEmpty() ? 0 : 1);
    }

    AppContext ctx;
    MainView main;
    Stage stage;
    final List<Runnable> steps = new ArrayList<>();

    @Override
    public void start(Stage stage) {
        this.stage = stage;
        ctx = new AppContext(new Database(com.studyhub.util.AppPaths.database()));
        seed();
        main = new MainView(ctx, stage);
        Scene scene = new Scene(main.root(), 1400, 900);
        Theme.apply(scene.getRoot());
        stage.setScene(scene);
        stage.show();
        main.onShown();
        script();
        next();
    }

    void step(Runnable r) { steps.add(r); }

    void next() {
        if (steps.isEmpty()) {
            done.countDown();
            return;
        }
        Runnable r = steps.remove(0);
        javafx.animation.PauseTransition p = new javafx.animation.PauseTransition(javafx.util.Duration.millis(350));
        p.setOnFinished(e -> Platform.runLater(() -> {
            try {
                r.run();
            } catch (Throwable t) {
                t.printStackTrace();
                failures.add(t.toString());
            }
            next();
        }));
        p.play();
    }

    void check(boolean cond, String msg) {
        if (!cond) failures.add("CHECK FAILED: " + msg);
        else System.out.println("  ok: " + msg);
    }

    void shot(String name) { shot(name, stage.getScene()); }

    void shot(String name, Scene scene) {
        scene.getRoot().applyCss();
        scene.getRoot().layout();
        WritableImage img = scene.snapshot(null);
        PixelReader pr = img.getPixelReader();
        BufferedImage bi = new BufferedImage((int) img.getWidth(), (int) img.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < bi.getHeight(); y++) for (int x = 0; x < bi.getWidth(); x++) bi.setRGB(x, y, pr.getArgb(x, y));
        try {
            ImageIO.write(bi, "png", new File(out.toFile(), name + ".png"));
        } catch (Exception e) {
            failures.add("screenshot " + name + ": " + e);
        }
    }

    Window dialogWindow() {
        for (Window w : Window.getWindows()) if (w != stage && w.isShowing() && w.getScene() != null && w.getScene().getRoot() instanceof DialogPane) return w;
        return null;
    }

    /** Schedules work to happen while a modal dialog's nested event loop is running. */
    void whileDialog(Runnable inDialog) {
        javafx.animation.PauseTransition p = new javafx.animation.PauseTransition(javafx.util.Duration.millis(450));
        p.setOnFinished(e -> {
            try {
                inDialog.run();
            } catch (Throwable t) {
                t.printStackTrace();
                failures.add("dialog: " + t);
                Window w = dialogWindow();
                if (w != null) w.hide();
            }
        });
        p.play();
    }

    static <T extends Node> T find(Node root, Class<T> type, java.util.function.Predicate<T> pred) {
        if (type.isInstance(root) && pred.test(type.cast(root))) return type.cast(root);
        if (root instanceof javafx.scene.Parent p) {
            for (Node c : p.getChildrenUnmodifiable()) {
                T r = find(c, type, pred);
                if (r != null) return r;
            }
            if (root instanceof javafx.scene.control.ScrollPane sp && sp.getContent() != null) return find(sp.getContent(), type, pred);
        }
        return null;
    }

    static ButtonBase buttonWithText(Node root, String text) {
        return find(root, ButtonBase.class, b -> text.equals(b.getText()));
    }

    // ------------------------------------------------------------------ script

    void script() {
        step(() -> shot("01-dashboard"));
        step(() -> {
            ButtonBase week = buttonWithText(stage.getScene().getRoot(), "Weekly overview");
            check(week != null, "weekly overview tab exists");
            week.fire();
        });
        step(() -> shot("02-weekly-overview"));
        step(() -> main.show(Navigator.Page.CLASSES));
        step(() -> shot("03-classes"));
        step(() -> main.openCourse(ctx.courses.list().get(0).getId()));
        step(() -> shot("04-class-detail"));
        step(() -> {
            ButtonBase all = find(stage.getScene().getRoot(), ButtonBase.class, b -> b.getText() != null && b.getText().startsWith("All"));
            check(all != null, "class 'All' filter exists");
            if (all != null) all.fire();
        });
        step(() -> shot("05-class-detail-all"));
        step(() -> main.show(Navigator.Page.CALENDAR));
        step(() -> shot("06-calendar-month"));
        step(() -> buttonWithText(stage.getScene().getRoot(), "Week").fire());
        step(() -> shot("07-calendar-week"));
        step(() -> buttonWithText(stage.getScene().getRoot(), "Day").fire());
        step(() -> shot("08-calendar-day"));
        step(() -> buttonWithText(stage.getScene().getRoot(), "Month").fire());
        step(() -> main.show(Navigator.Page.ACTIVITIES));
        step(() -> shot("09-activities"));
        step(() -> main.openActivity(ctx.activities.list().stream().filter(a -> a.getName().equals("Science Olympiad")).findFirst().orElseThrow().getId()));
        step(() -> shot("10-activity-detail"));
        step(() -> main.show(Navigator.Page.TASKS));
        step(() -> shot("11-tasks"));
        step(() -> main.show(Navigator.Page.SETTINGS));
        step(() -> shot("12-settings"));
        step(() -> main.openSearch("lab"));
        step(() -> shot("13-search"));

        // Quick Add through the real form
        step(() -> {
            whileDialog(() -> {
                Window w = dialogWindow();
                check(w != null, "quick add dialog opened");
                shot("14-quick-add", w.getScene());
                TextField title = find(w.getScene().getRoot(), TextField.class, t -> "What needs to be done?".equals(t.getPromptText()));
                title.setText("Buy graph paper");
                ((Button) ((DialogPane) w.getScene().getRoot()).lookupButton(
                        ((DialogPane) w.getScene().getRoot()).getButtonTypes().get(1))).fire();
            });
            main.actions().quickAdd();
        });
        step(() -> check(ctx.tasks.list().stream().anyMatch(t -> t.getTitle().equals("Buy graph paper")), "quick add created the task"));

        // Detailed add: school assignment with subtasks
        step(() -> {
            whileDialog(() -> {
                Window w = dialogWindow();
                ButtonBase detailed = buttonWithText(w.getScene().getRoot(), "Detailed");
                detailed.fire();
                @SuppressWarnings("unchecked")
                javafx.scene.control.ComboBox<ItemCategory> cat = find(w.getScene().getRoot(), javafx.scene.control.ComboBox.class,
                        c -> !c.getItems().isEmpty() && c.getItems().get(0) instanceof ItemCategory);
                cat.setValue(ItemCategory.SCHOOL_ASSIGNMENT);
                javafx.application.Platform.runLater(() -> {
                    try {
                        TextField title = find(w.getScene().getRoot(), TextField.class, t -> t.getPromptText() != null && t.getPromptText().startsWith("e.g. Problem set"));
                        title.setText("Problem set 7");
                        TextField pts = find(w.getScene().getRoot(), TextField.class, t -> "e.g. 100".equals(t.getPromptText()));
                        pts.setText("40");
                        javafx.scene.control.DatePicker dp = find(w.getScene().getRoot(), javafx.scene.control.DatePicker.class, d -> true);
                        dp.getEditor().setText("13/45/2026"); // invalid date first
                        DialogPane pane = (DialogPane) w.getScene().getRoot();
                        Button save = (Button) pane.lookupButton(pane.getButtonTypes().get(1));
                        save.fire();
                        check(w.isShowing(), "invalid date keeps dialog open");
                        javafx.scene.control.Label err = find(pane, javafx.scene.control.Label.class, l -> l.getStyleClass().contains("form-error") && l.isVisible());
                        check(err != null && err.getText().contains("Invalid date"), "invalid date error shown: " + (err == null ? null : err.getText()));
                        shot("15-detailed-add-error", w.getScene());
                        dp.getEditor().setText(com.studyhub.util.DateUtil.formatInputDate(LocalDate.now().plusDays(3)));
                        TextField sub = find(pane, TextField.class, t -> "Subtask".equals(t.getPromptText()));
                        sub.setText("Read section 4.2");
                        save.fire();
                    } catch (Throwable t) {
                        t.printStackTrace();
                        failures.add("detailed add: " + t);
                        w.hide();
                    }
                });
            });
            main.actions().quickAdd();
        });
        step(() -> {
            var ps = ctx.assignments.list().stream().filter(a -> a.getTitle().equals("Problem set 7")).findFirst();
            check(ps.isPresent(), "detailed add created assignment");
            ps.ifPresent(a -> {
                check(ctx.assignments.subtasks(a.getId()).size() == 1, "assignment subtask created");
                check(ctx.calendar.entriesOn(LocalDate.now().plusDays(3)).stream().anyMatch(e -> e.getTitle().equals("Problem set 7")), "assignment on calendar");
            });
        });

        // entry detail dialog from calendar
        step(() -> {
            main.show(Navigator.Page.CALENDAR);
        });
        step(() -> {
            CalendarEntry e = ctx.calendar.entriesOn(LocalDate.now().plusDays(3)).stream().filter(x -> x.getTitle().equals("Problem set 7")).findFirst().orElseThrow();
            main.actions().openEntry(e);
        });
        step(() -> {
            Window w = dialogWindow();
            check(w != null, "detail dialog opened");
            if (w != null) {
                shot("16-entry-detail", w.getScene());
                ButtonBase complete = buttonWithText(w.getScene().getRoot(), "Mark complete");
                complete.fire();
            }
        });
        step(() -> {
            check(ctx.assignments.list().stream().filter(a -> a.getTitle().equals("Problem set 7")).findFirst().orElseThrow().getStatus()
                    == AssignmentStatus.COMPLETED, "completed from detail dialog");
            Window w = dialogWindow();
            if (w != null) w.hide();
        });

        // grade dialog
        step(() -> {
            long id = ctx.assignments.list().stream().filter(a -> a.getTitle().equals("Problem set 7")).findFirst().orElseThrow().getId();
            whileDialog(() -> {
                Window w = dialogWindow();
                TextField earned = find(w.getScene().getRoot(), TextField.class, t -> "Points earned".equals(t.getPromptText()));
                earned.setText("36");
                shot("17-grade-dialog", w.getScene());
                DialogPane pane = (DialogPane) w.getScene().getRoot();
                ((Button) pane.lookupButton(pane.getButtonTypes().stream().filter(b -> b.getText().equals("Save grade")).findFirst().orElseThrow())).fire();
            });
            main.actions().gradeAssignment(id);
        });
        step(() -> check(ctx.assignments.list().stream().filter(a -> a.getTitle().equals("Problem set 7")).findFirst().orElseThrow().getPercent() == 90.0,
                "grade saved = 90%"));

        // Acceptance 1: create a class through the form and open its page
        step(() -> {
            whileDialog(() -> {
                Window w = dialogWindow();
                find(w.getScene().getRoot(), TextField.class, t -> "e.g. AP Chemistry".equals(t.getPromptText())).setText("Physics C");
                find(w.getScene().getRoot(), TextField.class, t -> "e.g. Ms. Rivera".equals(t.getPromptText())).setText("Mr. Gauss");
                shot("28-new-class-dialog", w.getScene());
                DialogPane pane = (DialogPane) w.getScene().getRoot();
                ((Button) pane.lookupButton(pane.getButtonTypes().get(1))).fire();
            });
            main.actions().newCourse();
        });
        step(() -> {
            var c = ctx.courses.list().stream().filter(x -> x.getName().equals("Physics C")).findFirst();
            check(c.isPresent() && "Mr. Gauss".equals(c.get().getTeacher()), "class created via dialog");
            main.openCourse(c.get().getId());
        });
        step(() -> {
            check(find(stage.getScene().getRoot(), javafx.scene.control.Label.class, l -> "Physics C".equals(l.getText())) != null, "class page shows class name");
            check(find(stage.getScene().getRoot(), javafx.scene.control.Label.class, l -> "No assignments yet".equals(l.getText())) != null, "class page empty state");
        });
        // Acceptance 7-9: activity + event through forms, appears on calendar
        step(() -> {
            whileDialog(() -> {
                Window w = dialogWindow();
                find(w.getScene().getRoot(), TextField.class, t -> "e.g. Science Olympiad".equals(t.getPromptText())).setText("Debate Club");
                DialogPane pane = (DialogPane) w.getScene().getRoot();
                ((Button) pane.lookupButton(pane.getButtonTypes().get(1))).fire();
            });
            main.actions().newActivity();
        });
        step(() -> {
            var a = ctx.activities.list().stream().filter(x -> x.getName().equals("Debate Club")).findFirst();
            check(a.isPresent(), "activity created via dialog");
            main.openActivity(a.get().getId());
            whileDialog(() -> {
                Window w = dialogWindow();
                find(w.getScene().getRoot(), TextField.class, t -> "Event name".equals(t.getPromptText())).setText("State tournament");
                find(w.getScene().getRoot(), TextField.class, t -> "Where is it?".equals(t.getPromptText())).setText("Capitol HS");
                javafx.scene.control.DatePicker dp = find(w.getScene().getRoot(), javafx.scene.control.DatePicker.class, d -> true);
                dp.getEditor().setText(com.studyhub.util.DateUtil.formatInputDate(LocalDate.now().plusDays(12)));
                find(w.getScene().getRoot(), TextField.class, t -> "e.g. 11:59 PM".equals(t.getPromptText())).setText("9am");
                shot("29-new-event-dialog", w.getScene());
                DialogPane pane = (DialogPane) w.getScene().getRoot();
                ((Button) pane.lookupButton(pane.getButtonTypes().get(1))).fire();
            });
            main.actions().newEvent(a.get().getId(), null);
        });
        step(() -> {
            var e = ctx.calendar.entriesOn(LocalDate.now().plusDays(12)).stream().filter(x -> x.getTitle().equals("State tournament")).findFirst();
            check(e.isPresent(), "event appears on calendar");
            e.ifPresent(x -> check("Capitol HS".equals(x.getLocation()) && LocalTime.of(9, 0).equals(x.getTime()), "event location/time saved"));
            shot("30-activity-with-event");
        });
        // Acceptance 15: delete a class through the confirmation dialog -> assignments go with it
        step(() -> {
            var chem = ctx.courses.list().stream().filter(x -> x.getName().equals("AP Chemistry")).findFirst().orElseThrow();
            whileDialog(() -> {
                Window w = dialogWindow();
                shot("31-delete-confirm", w.getScene());
                DialogPane pane = (DialogPane) w.getScene().getRoot();
                Button del = (Button) pane.lookupButton(pane.getButtonTypes().stream().filter(b -> b.getText().equals("Delete class")).findFirst().orElseThrow());
                del.fire();
            });
            main.actions().deleteCourse(chem);
        });
        step(() -> {
            check(ctx.courses.list().stream().noneMatch(x -> x.getName().equals("AP Chemistry")), "class deleted after confirmation");
            check(ctx.assignments.list().stream().noneMatch(x -> x.getTitle().equals("Titration lab report")), "its assignments were removed");
            check(ctx.search.search("Titration").total() == 0, "deleted items no longer searchable");
        });
        // cancelling a delete keeps the data
        step(() -> {
            var calc = ctx.courses.list().stream().filter(x -> x.getName().equals("Calculus BC")).findFirst().orElseThrow();
            whileDialog(() -> {
                DialogPane pane = (DialogPane) dialogWindow().getScene().getRoot();
                ((Button) pane.lookupButton(pane.getButtonTypes().stream().filter(b -> b.getText().equals("Cancel")).findFirst().orElseThrow())).fire();
            });
            main.actions().deleteCourse(calc);
        });
        step(() -> check(ctx.courses.list().stream().anyMatch(x -> x.getName().equals("Calculus BC")), "cancelled delete keeps class"));

        // dark mode
        step(() -> {
            Theme.setDark(true);
            main.show(Navigator.Page.DASHBOARD);
        });
        step(() -> shot("18-dashboard-dark"));
        step(() -> main.show(Navigator.Page.CALENDAR));
        step(() -> shot("19-calendar-dark"));
        step(() -> main.openCourse(ctx.courses.list().get(0).getId()));
        step(() -> shot("20-class-dark"));
        step(() -> {
            whileDialog(() -> {
                Window w = dialogWindow();
                ButtonBase detailed = buttonWithText(w.getScene().getRoot(), "Detailed");
                detailed.fire();
                Platform.runLater(() -> {
                    shot("21-quick-add-dark-detailed", w.getScene());
                    w.hide();
                });
            });
            main.actions().quickAdd();
        });
        step(() -> {
            Theme.setDark(false);
            stage.setWidth(1000);
            stage.setHeight(760);
            main.show(Navigator.Page.DASHBOARD);
        });
        step(() -> shot("22-dashboard-narrow"));

        // empty database states
        step(() -> {
            ctx.backup.deleteAllData();
            main.show(Navigator.Page.DASHBOARD);
            buttonWithText(stage.getScene().getRoot(), "Today").fire();
        });
        step(() -> shot("23-empty-dashboard"));
        step(() -> main.show(Navigator.Page.CLASSES));
        step(() -> shot("24-empty-classes"));
        step(() -> main.show(Navigator.Page.TASKS));
        step(() -> shot("25-empty-tasks"));
        step(() -> main.show(Navigator.Page.CALENDAR));
        step(() -> shot("26-empty-calendar"));
        step(() -> main.show(Navigator.Page.ACTIVITIES));
        step(() -> shot("27-empty-activities"));
        step(() -> main.show(Navigator.Page.SETTINGS));
        step(() -> Platform.exit());
    }

    // ------------------------------------------------------------------ seed data (test only)

    void seed() {
        LocalDate t = LocalDate.now();
        Course chem = course("AP Chemistry", "Ms. Rivera", "Room 204");
        Course calc = course("Calculus BC", "Mr. Okafor", "Period 3");
        Course eng = course("English Literature", "Dr. Patel", null);
        Course hist = course("US History", "Mrs. Chen", null);
        a(chem, "Titration lab report", AssignmentType.LAB, t.plusDays(2), 50, null, Priority.HIGH, 90);
        a(chem, "Unit 4 test: Equilibrium", AssignmentType.TEST, t.plusDays(5), 100, null, Priority.URGENT, 120);
        a(chem, "Stoichiometry worksheet", AssignmentType.HOMEWORK, t.minusDays(9), 20, 18.0, Priority.MEDIUM, 40);
        a(chem, "Unit 3 quiz", AssignmentType.QUIZ, t.minusDays(6), 25, 21.0, Priority.MEDIUM, 30);
        a(chem, "Gas laws lab", AssignmentType.LAB, t.minusDays(3), 50, 46.0, Priority.MEDIUM, 60);
        a(chem, "Reading notes ch. 13", AssignmentType.HOMEWORK, t.minusDays(1), 10, null, Priority.LOW, 30);
        a(calc, "Problem set 6", AssignmentType.HOMEWORK, t, 30, null, Priority.HIGH, 75);
        a(calc, "Series quiz", AssignmentType.QUIZ, t.plusDays(1), 40, null, Priority.HIGH, 45);
        a(calc, "Integration test", AssignmentType.TEST, t.minusDays(8), 100, 88.0, Priority.HIGH, 120);
        a(eng, "Gatsby essay draft", AssignmentType.ESSAY, t.plusDays(4), 100, null, Priority.MEDIUM, 180);
        a(eng, "Poetry presentation", AssignmentType.PRESENTATION, t.minusDays(4), 50, 47.0, Priority.MEDIUM, 90);
        a(hist, "Chapter 9 outline", AssignmentType.HOMEWORK, t.plusDays(3), 15, null, Priority.LOW, 40);
        Assignment done = a(hist, "DBQ practice", AssignmentType.ESSAY, t.minusDays(2), 25, null, Priority.MEDIUM, 60);
        ctx.assignments.setCompleted(done.getId(), true);

        Extracurricular so = act("Science Olympiad", "Captain", "Regional and state competitions in chemistry & anatomy events.");
        Extracurricular hosa = act("HOSA", "Member", "Future health professionals club.");
        Extracurricular research = act("Research", "Student researcher", "Summer research on protein folding with Dr. Lin.");
        act("Track & Field", "Sprinter", null);
        ev(so, "Regional competition", EventType.COMPETITION, t.plusDays(9), LocalTime.of(8, 0), "State University, Hall B");
        ev(so, "Team practice", EventType.PRACTICE, t.plusDays(1), LocalTime.of(15, 30), "Lab 3");
        ev(hosa, "Chapter meeting", EventType.MEETING, t, LocalTime.of(12, 15), "Library");
        ev(null, "College info session", EventType.EVENT, t.plusDays(6), LocalTime.of(18, 0), "Auditorium");
        Task prep = new Task("Anatomy event prep");
        prep.setActivityId(so.getId());
        prep.setProject(true);
        prep.setDueDate(t.plusDays(8));
        ctx.tasks.save(prep);
        Task s1 = ctx.tasks.addSubtask(prep.getId(), "Make skeletal system flashcards", t.plusDays(2));
        ctx.tasks.addSubtask(prep.getId(), "Take practice test", t.plusDays(5));
        ctx.tasks.addSubtask(prep.getId(), "Build cheat sheet binder", null);
        ctx.tasks.setCompleted(s1.getId(), true);
        Task paper = new Task("Literature review");
        paper.setActivityId(research.getId());
        paper.setProject(true);
        paper.setDueDate(t.plusDays(20));
        ctx.tasks.save(paper);
        Task reading = ctx.tasks.addSubtask(paper.getId(), "Reading tasks", null);
        ctx.tasks.addSubtask(reading.getId(), "Read AlphaFold paper", t.plusDays(3));
        ctx.tasks.addSubtask(reading.getId(), "Read Anfinsen 1973", null);
        ctx.tasks.addSubtask(paper.getId(), "Derive energy model", null);
        ctx.tasks.addSubtask(paper.getId(), "Write simulation script", null);
        Task run = new Task("Morning run");
        run.setDueDate(t);
        run.setRecurrence(Recurrence.DAILY);
        run.setEstimatedMinutes(30);
        ctx.tasks.save(run);
        Task email = new Task("Email counselor about recommendation");
        email.setDueDate(t.minusDays(1));
        email.setPriority(Priority.HIGH);
        ctx.tasks.save(email);
        Task laundry = new Task("Renew library books");
        ctx.tasks.save(laundry);
    }

    Course course(String n, String teacher, String room) {
        Course c = new Course(n, teacher);
        c.setRoom(room);
        return ctx.courses.save(c);
    }

    Assignment a(Course c, String title, AssignmentType type, LocalDate due, double pts, Double earned, Priority p, int est) {
        Assignment a = Assignment.create(type);
        a.setCourseId(c.getId());
        a.setTitle(title);
        a.setDueDate(due);
        a.setPointsPossible(pts);
        a.setPriority(p);
        a.setEstimatedMinutes(est);
        a = ctx.assignments.save(a);
        if (earned != null) a = ctx.assignments.grade(a.getId(), earned, null);
        return a;
    }

    Extracurricular act(String name, String role, String desc) {
        Extracurricular e = new Extracurricular(name);
        e.setRole(role);
        e.setDescription(desc);
        return ctx.activities.save(e);
    }

    void ev(Extracurricular a, String title, EventType type, LocalDate d, LocalTime time, String loc) {
        Event e = new Event();
        e.setActivityId(a == null ? null : a.getId());
        e.setTitle(title);
        e.setType(type);
        e.setDate(d);
        e.setStartTime(time);
        e.setLocation(loc);
        ctx.events.save(e);
    }
}
