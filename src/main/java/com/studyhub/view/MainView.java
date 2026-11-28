package com.studyhub.view;

import com.studyhub.AppContext;
import com.studyhub.model.CalendarEntry;
import com.studyhub.service.DashboardService;
import com.studyhub.util.DateUtil;
import com.studyhub.view.components.EntryRow;
import com.studyhub.view.components.Icons;
import com.studyhub.view.components.Toast;
import com.studyhub.view.components.Ui;
import com.studyhub.view.pages.ActivitiesPage;
import com.studyhub.view.pages.ActivityDetailPage;
import com.studyhub.view.pages.CalendarPage;
import com.studyhub.view.pages.ClassDetailPage;
import com.studyhub.view.pages.ClassesPage;
import com.studyhub.view.pages.DashboardPage;
import com.studyhub.view.pages.Page;
import com.studyhub.view.pages.SearchPage;
import com.studyhub.view.pages.SettingsPage;
import com.studyhub.view.pages.TasksPage;
import javafx.animation.KeyFrame;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Popup;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.Duration;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Application shell: sidebar navigation, top bar (search, notifications, Quick Add) and page host. */
public class MainView implements Navigator {
    private final AppContext ctx;
    private final Stage stage;
    private final Actions actions;
    private final BorderPane root = new BorderPane();
    private final StackPane contentHost = new StackPane();
    private final StackPane overlay = new StackPane();
    private final Toast toast;
    private final TextField search = new TextField();
    private final Label notifCount = new Label();
    private final Map<Page, ToggleButton> navButtons = new EnumMap<>(Page.class);
    private final ToggleGroup navGroup = new ToggleGroup();
    private final Set<String> notified = new HashSet<>();
    private Popup notifPopup;

    private final DashboardPage dashboard;
    private final ClassesPage classes;
    private final ClassDetailPage classDetail;
    private final CalendarPage calendar;
    private final ActivitiesPage activities;
    private final ActivityDetailPage activityDetail;
    private final TasksPage tasks;
    private final SettingsPage settings;
    private final SearchPage searchPage;

    private com.studyhub.view.pages.Page current;
    private boolean refreshQueued;
    private LocalDate lastDay = LocalDate.now();

    public MainView(AppContext ctx, Stage stage) {
        this.ctx = ctx;
        this.stage = stage;
        this.actions = new Actions(ctx, this);
        dashboard = new DashboardPage(actions);
        classes = new ClassesPage(actions);
        classDetail = new ClassDetailPage(actions);
        calendar = new CalendarPage(actions);
        activities = new ActivitiesPage(actions);
        activityDetail = new ActivityDetailPage(actions);
        tasks = new TasksPage(actions);
        settings = new SettingsPage(actions);
        searchPage = new SearchPage(actions);

        root.setLeft(sidebar());
        contentHost.getStyleClass().add("content-area");
        overlay.getChildren().add(contentHost);
        toast = new Toast(overlay);
        VBox center = new VBox(topbar(), overlay);
        VBox.setVgrow(overlay, javafx.scene.layout.Priority.ALWAYS);
        root.setCenter(center);

        ctx.bus.subscribe(topic -> scheduleRefresh());
        show(Page.DASHBOARD);
    }

    public Parent root() { return root; }
    public Actions actions() { return actions; }

    // ------------------------------------------------------------------ chrome

    private Node sidebar() {
        StackPane mark = new StackPane(new Label("S"));
        mark.getStyleClass().add("logo-mark");
        HBox logo = Ui.hbox(10, mark, Ui.label("StudyHub", "logo-text"));
        logo.setPadding(new Insets(0, 6, 18, 6));

        VBox nav = new VBox(3);
        nav.getChildren().add(navButton(Page.DASHBOARD, "Dashboard", "dashboard"));
        nav.getChildren().add(navButton(Page.CLASSES, "Classes", "book"));
        nav.getChildren().add(navButton(Page.CALENDAR, "Calendar", "calendar"));
        nav.getChildren().add(navButton(Page.ACTIVITIES, "Extracurriculars", "award"));
        nav.getChildren().add(navButton(Page.TASKS, "Tasks", "tasks"));
        nav.getChildren().add(navButton(Page.SETTINGS, "Settings", "settings"));

        Button quick = Ui.primary("Quick add", "plus", actions::quickAdd);
        quick.setMaxWidth(Double.MAX_VALUE);
        quick.setTooltip(new Tooltip("Add anything (Ctrl+N)"));

        Button themeToggle = new Button();
        themeToggle.getStyleClass().add("nav-button");
        updateThemeButton(themeToggle);
        themeToggle.setOnAction(e -> {
            boolean dark = !Theme.isDark();
            ctx.settings.setTheme(dark ? com.studyhub.service.SettingsService.Theme.DARK : com.studyhub.service.SettingsService.Theme.LIGHT);
            Theme.setDark(dark);
            updateThemeButton(themeToggle);
        });
        ctx.bus.subscribe(t -> Platform.runLater(() -> updateThemeButton(themeToggle)));

        VBox side = new VBox(logo, Ui.label("MENU", "nav-caption"), nav, Ui.spacer(), quick, new VBox(4), themeToggle);
        side.getStyleClass().add("sidebar");
        VBox.setMargin(quick, new Insets(0, 0, 8, 0));
        return side;
    }

    private void updateThemeButton(Button b) {
        boolean dark = Theme.isDark();
        b.setText(dark ? "Light mode" : "Dark mode");
        b.setGraphic(Icons.get(dark ? "sun" : "moon", 17));
    }

    private ToggleButton navButton(Page p, String text, String icon) {
        ToggleButton b = new ToggleButton(text);
        b.setGraphic(Icons.get(icon, 18));
        b.getStyleClass().add("nav-button");
        b.setToggleGroup(navGroup);
        b.setMaxWidth(Double.MAX_VALUE);
        b.setOnAction(e -> show(p));
        navButtons.put(p, b);
        return b;
    }

    private Node topbar() {
        search.setPromptText("Search classes, assignments, events, tasks…   Ctrl+F");
        search.getStyleClass().add("search-field");
        StackPane searchBox = new StackPane(search);
        Node icon = Icons.get("search", 15, "faint");
        searchBox.getChildren().add(icon);
        StackPane.setAlignment(icon, Pos.CENTER_LEFT);
        StackPane.setMargin(icon, new Insets(0, 0, 0, 12));
        searchBox.setMaxWidth(460);
        HBox.setHgrow(searchBox, javafx.scene.layout.Priority.ALWAYS);
        PauseTransition debounce = new PauseTransition(Duration.millis(280));
        debounce.setOnFinished(e -> {
            String q = search.getText().trim();
            if (q.length() >= 2) openSearch(q);
            else if (q.isEmpty() && current == searchPage) show(Page.DASHBOARD);
        });
        search.textProperty().addListener((o, a, b) -> debounce.playFromStart());
        search.setOnAction(e -> openSearch(search.getText()));
        search.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                search.clear();
                contentHost.requestFocus();
            }
        });

        Button bell = new Button();
        bell.getStyleClass().addAll("icon-button", "bordered");
        bell.setGraphic(Icons.get("bell", 17));
        bell.setTooltip(new Tooltip("Reminders"));
        notifCount.getStyleClass().add("notif-count");
        notifCount.setMouseTransparent(true);
        StackPane bellBox = new StackPane(bell, notifCount);
        StackPane.setAlignment(notifCount, Pos.TOP_RIGHT);
        StackPane.setMargin(notifCount, new Insets(-4, -4, 0, 0));
        bell.setOnAction(e -> toggleNotifications(bell));

        Button quick = Ui.primary("Quick add", "plus", actions::quickAdd);
        HBox bar = new HBox(12, searchBox, Ui.spacer(), Ui.label(DateUtil.MEDIUM.format(LocalDate.now()), "text-muted"), bellBox, quick);
        bar.getStyleClass().add("topbar");
        return bar;
    }

    // ------------------------------------------------------------------ navigation

    @Override
    public void show(Page page) {
        switch (page) {
            case DASHBOARD -> setCurrent(dashboard, Page.DASHBOARD);
            case CLASSES -> setCurrent(classes, Page.CLASSES);
            case CALENDAR -> setCurrent(calendar, Page.CALENDAR);
            case ACTIVITIES -> setCurrent(activities, Page.ACTIVITIES);
            case TASKS -> setCurrent(tasks, Page.TASKS);
            case SETTINGS -> setCurrent(settings, Page.SETTINGS);
            case SEARCH -> setCurrent(searchPage, null);
        }
        if (page != Page.SEARCH && !search.getText().isEmpty()) {
            search.setText("");
        }
    }

    @Override
    public void openCourse(long id) {
        classDetail.setCourse(id);
        setCurrent(classDetail, Page.CLASSES);
    }

    @Override
    public void openActivity(long id) {
        activityDetail.setActivity(id);
        setCurrent(activityDetail, Page.ACTIVITIES);
    }

    @Override
    public void openSearch(String q) {
        if (q == null || q.isBlank()) return;
        if (!search.getText().equals(q)) search.setText(q);
        searchPage.setQuery(q);
        setCurrent(searchPage, null);
    }

    @Override
    public void openCalendarAt(LocalDate date) {
        calendar.goTo(date, CalendarPage.Mode.DAY);
        setCurrent(calendar, Page.CALENDAR);
    }

    private void setCurrent(com.studyhub.view.pages.Page page, Page navItem) {
        current = page;
        if (navItem != null) navButtons.get(navItem).setSelected(true);
        else if (navGroup.getSelectedToggle() != null) navGroup.getSelectedToggle().setSelected(false);
        refreshCurrent();
        contentHost.getChildren().setAll(page.view());
    }

    private void refreshCurrent() {
        try {
            current.refresh();
        } catch (RuntimeException e) {
            e.printStackTrace();
            toast.error("Could not load this page: " + e.getMessage());
        }
        updateNotifications();
    }

    /** Coalesces bursts of data-change notifications into one refresh on the FX thread. */
    private void scheduleRefresh() {
        if (refreshQueued) return;
        refreshQueued = true;
        Platform.runLater(() -> {
            refreshQueued = false;
            refreshCurrent();
            if (notifPopup != null && notifPopup.isShowing()) notifPopup.hide();
        });
    }

    @Override public Window window() { return stage; }
    @Override public Toast toast() { return toast; }

    // ------------------------------------------------------------------ notifications & reminders

    private void updateNotifications() {
        int overdue = ctx.dashboard.overdue().size();
        long today = ctx.calendar.entriesOn(LocalDate.now()).stream().filter(e -> e.isCompletable() && !e.isCompleted() && !e.isOverdue()).count();
        int n = overdue + (int) today;
        notifCount.setText(n > 99 ? "99+" : String.valueOf(n));
        notifCount.setVisible(n > 0);
    }

    private void toggleNotifications(Node anchor) {
        if (notifPopup != null && notifPopup.isShowing()) {
            notifPopup.hide();
            return;
        }
        VBox panel = new VBox(6);
        panel.getStyleClass().addAll("root", "popup-panel");
        Theme.apply(panel);
        panel.setPrefWidth(400);
        panel.getChildren().add(Ui.label("Reminders", "card-title"));
        List<CalendarEntry> overdue = ctx.dashboard.overdue();
        List<CalendarEntry> soon = ctx.calendar.entries(LocalDate.now(), LocalDate.now().plusDays(1)).stream()
                .filter(e -> !e.isCompleted() && !e.isOverdue()).toList();
        if (overdue.isEmpty() && soon.isEmpty()) {
            panel.getChildren().add(Ui.label("You're all caught up — nothing overdue or due in the next day.", "text-muted"));
        }
        if (!overdue.isEmpty()) {
            Label h = Ui.groupHeader("Overdue · " + overdue.size());
            h.getStyleClass().add("danger");
            panel.getChildren().add(h);
            overdue.stream().limit(6).forEach(e -> panel.getChildren().add(new EntryRow(actions, e, EntryRow.Style.COMPACT)));
        }
        if (!soon.isEmpty()) {
            panel.getChildren().add(Ui.groupHeader("Today & tomorrow · " + soon.size()));
            soon.stream().limit(8).forEach(e -> panel.getChildren().add(new EntryRow(actions, e, EntryRow.Style.COMPACT)));
        }
        panel.getChildren().add(Ui.linkButton("Open dashboard →", () -> {
            notifPopup.hide();
            show(Page.DASHBOARD);
        }));
        notifPopup = new Popup();
        notifPopup.setAutoHide(true);
        notifPopup.getContent().add(panel);
        Bounds b = anchor.localToScreen(anchor.getBoundsInLocal());
        notifPopup.show(stage, b.getMaxX() - 400, b.getMaxY() + 8);
    }

    /** Called once the window is visible: startup reminder, periodic "due soon" checks, shortcuts. */
    public void onShown() {
        Scene scene = stage.getScene();
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.N, KeyCombination.SHORTCUT_DOWN), actions::quickAdd);
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.F, KeyCombination.SHORTCUT_DOWN), () -> {
            search.requestFocus();
            search.selectAll();
        });
        Page[] order = {Page.DASHBOARD, Page.CLASSES, Page.CALENDAR, Page.ACTIVITIES, Page.TASKS, Page.SETTINGS};
        KeyCode[] keys = {KeyCode.DIGIT1, KeyCode.DIGIT2, KeyCode.DIGIT3, KeyCode.DIGIT4, KeyCode.DIGIT5, KeyCode.DIGIT6};
        for (int i = 0; i < order.length; i++) {
            Page p = order[i];
            scene.getAccelerators().put(new KeyCodeCombination(keys[i], KeyCombination.SHORTCUT_DOWN), () -> show(p));
        }

        if (ctx.settings.isStartupReminders()) {
            int overdue = ctx.dashboard.overdue().size();
            long today = ctx.dashboard.filtered(DashboardService.Filter.TODAY).stream().filter(e -> e.isCompletable() && !e.isCompleted() && !e.isOverdue()).count();
            if (overdue + today > 0) {
                String msg = (today > 0 ? today + " item" + (today == 1 ? "" : "s") + " due today" : "")
                        + (today > 0 && overdue > 0 ? " and " : "")
                        + (overdue > 0 ? overdue + " overdue" : "") + ".";
                PauseTransition delay = new PauseTransition(Duration.millis(700));
                delay.setOnFinished(e -> toast.show("Heads up: " + msg, "View", () -> show(Page.DASHBOARD), false));
                delay.play();
            }
        }
        Timeline tick = new Timeline(new KeyFrame(Duration.seconds(60), e -> checkReminders()));
        tick.setCycleCount(Timeline.INDEFINITE);
        tick.play();
        checkReminders();
    }

    private void checkReminders() {
        LocalDateTime now = LocalDateTime.now();
        if (!now.toLocalDate().equals(lastDay)) {
            lastDay = now.toLocalDate();
            notified.clear();
            scheduleRefresh();
        }
        for (CalendarEntry e : ctx.calendar.entriesOn(now.toLocalDate())) {
            if (e.getTime() == null || e.isCompleted() || notified.contains(e.key())) continue;
            LocalDateTime at = e.getDate().atTime(e.getTime());
            if (!at.isBefore(now) && at.isBefore(now.plusMinutes(60))) {
                notified.add(e.key());
                String what = e.getKind().isEvent() ? "Starting soon" : "Due soon";
                toast.show(what + ": " + e.getTitle() + " at " + DateUtil.formatTime(e.getTime()), "Open", () -> actions.openEntry(e), false);
            }
        }
    }
}
