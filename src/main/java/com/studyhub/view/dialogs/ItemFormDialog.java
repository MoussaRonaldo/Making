package com.studyhub.view.dialogs;

import com.studyhub.AppContext;
import com.studyhub.model.Assignment;
import com.studyhub.model.AssignmentStatus;
import com.studyhub.model.AssignmentType;
import com.studyhub.model.Course;
import com.studyhub.model.Event;
import com.studyhub.model.EventType;
import com.studyhub.model.Extracurricular;
import com.studyhub.model.GradeCategory;
import com.studyhub.model.GradingMode;
import com.studyhub.model.ItemCategory;
import com.studyhub.model.Priority;
import com.studyhub.model.Recurrence;
import com.studyhub.model.Task;
import com.studyhub.model.TaskCategory;
import com.studyhub.service.ValidationException;
import com.studyhub.util.DateUtil;
import com.studyhub.util.DurationUtil;
import com.studyhub.util.NumberUtil;
import com.studyhub.view.Actions;
import com.studyhub.view.components.Fields;
import com.studyhub.view.components.Ui;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Unified create/edit form for every schedulable item: school assignments, tests, events,
 * extracurricular tasks and personal tasks. In create mode it offers "Quick" (minimal) and
 * "Detailed" (all attributes) entry; fields adapt to the selected category.
 */
public class ItemFormDialog extends FormDialog<Object> {

    /** Pre-filled values when opening the form from a specific context (calendar day, class page...). */
    public static class Preset {
        public ItemCategory category = ItemCategory.PERSONAL_TASK;
        public LocalDate date;
        public Long courseId;
        public Long activityId;
        public boolean project;
        public boolean detailed;
        public String title;
    }

    private static final Extracurricular NO_ACTIVITY = new Extracurricular("None");
    private static final Course NO_COURSE = new Course("None", null);

    private final Actions actions;
    private final AppContext ctx;
    private final boolean editing;
    private final Assignment editAssignment;
    private final Task editTask;
    private final Event editEvent;
    private boolean detailed;

    // controls
    private final TextField title = Fields.text("What needs to be done?");
    private final ComboBox<ItemCategory> category = new ComboBox<>(FXCollections.observableArrayList(ItemCategory.values()));
    private final ComboBox<Course> course = new ComboBox<>();
    private final ComboBox<Extracurricular> activity = new ComboBox<>();
    private final ComboBox<AssignmentType> type = new ComboBox<>();
    private final ComboBox<EventType> eventType = new ComboBox<>(FXCollections.observableArrayList(EventType.values()));
    private final TextField points = Fields.text("e.g. 100");
    private final DatePicker date = Fields.datePicker(null);
    private final TextField time = Fields.text("e.g. 11:59 PM");
    private final TextField endTime = Fields.text("e.g. 5:00 PM");
    private final ComboBox<Priority> priority = new ComboBox<>(FXCollections.observableArrayList(Priority.values()));
    private final TextField estimate = Fields.text("e.g. 45, 1h 30m");
    private final TextField actual = Fields.text("optional");
    private final TextField location = Fields.text("Where is it?");
    private final ComboBox<AssignmentStatus> status = new ComboBox<>(FXCollections.observableArrayList(AssignmentStatus.values()));
    private final TextField earned = Fields.text("Points earned");
    private final ComboBox<GradeCategory> gradeCategory = new ComboBox<>();
    private final ComboBox<Recurrence> recurrence = new ComboBox<>(FXCollections.observableArrayList(Recurrence.values()));
    private final Spinner<Integer> interval = new Spinner<>(1, 365, 1);
    private final CheckBox project = new CheckBox("This is a project (track progress through subtasks)");
    private final CheckBox completed = new CheckBox("Completed");
    private final ComboBox<Course> relatedCourse = new ComboBox<>();
    private final TextArea description = new TextArea();
    private final TextArea notes = new TextArea();
    private final VBox subtaskList = new VBox(6);

    // field wrappers
    private final VBox fTitle = Fields.field("Title *", title);
    private final VBox fCategory = Fields.field("Category", category);
    private final VBox fCourse;
    private final VBox fActivity = Fields.field("Activity", activity);
    private final VBox fType = Fields.field("Type", type);
    private final VBox fEventType = Fields.field("Event type", eventType);
    private final VBox fPoints = Fields.field("Points possible", points);
    private final VBox fDate;
    private final VBox fTime = Fields.field("Due time", time);
    private final VBox fEnd = Fields.field("End time", endTime);
    private final VBox fPriority = Fields.field("Priority", priority);
    private final VBox fEstimate = Fields.field("Estimated time", estimate);
    private final VBox fActual = Fields.field("Time spent", actual);
    private final VBox fLocation = Fields.field("Location", location);
    private final VBox fStatus = Fields.field("Status", status);
    private final VBox fEarned = Fields.field("Points earned", earned);
    private final VBox fGradeCategory = Fields.field("Grade category", gradeCategory);
    private final VBox fRecurrence = Fields.field("Repeat", recurrence);
    private final VBox fInterval = Fields.field("Every", interval);
    private final VBox fRelated = Fields.field("Related class", relatedCourse);
    private final VBox fDescription = Fields.field("Description", description);
    private final VBox fNotes = Fields.field("Notes", notes);
    private final VBox fSubtasks;
    private final List<HBox> rows = new ArrayList<>();
    private final Label noCourseHint = Ui.label("", "field-hint");
    private HBox modeToggle;
    private VBox form;
    private ScrollPane scroll;

    // ------------------------------------------------------------------ factories

    public static Optional<Object> create(Actions actions, Preset p) {
        return new ItemFormDialog(actions, p, null, null, null).showAndWait();
    }

    public static Optional<Object> editAssignment(Actions actions, Assignment a) {
        Preset p = new Preset();
        p.category = a.getType().isAssessment() ? ItemCategory.TEST : ItemCategory.SCHOOL_ASSIGNMENT;
        return new ItemFormDialog(actions, p, a, null, null).showAndWait();
    }

    public static Optional<Object> editTask(Actions actions, Task t) {
        Preset p = new Preset();
        p.category = t.getActivityId() != null || t.getCategory() == TaskCategory.EXTRACURRICULAR
                ? ItemCategory.EXTRACURRICULAR_TASK : ItemCategory.PERSONAL_TASK;
        return new ItemFormDialog(actions, p, null, t, null).showAndWait();
    }

    public static Optional<Object> editEvent(Actions actions, Event e) {
        Preset p = new Preset();
        p.category = ItemCategory.EVENT;
        return new ItemFormDialog(actions, p, null, null, e).showAndWait();
    }

    // ------------------------------------------------------------------ construction

    private ItemFormDialog(Actions actions, Preset p, Assignment a, Task t, Event e) {
        super(actions.owner(), a != null ? "Edit " + a.getType().getLabel().toLowerCase()
                        : t != null ? (t.isProject() ? "Edit project" : "Edit task")
                        : e != null ? "Edit event" : "Add item",
                a != null || t != null || e != null ? "Save changes" : "Add");
        this.actions = actions;
        this.ctx = actions.ctx();
        this.editAssignment = a;
        this.editTask = t;
        this.editEvent = e;
        this.editing = a != null || t != null || e != null;
        this.detailed = editing || p.detailed;

        VBox courseBox = new VBox(4, course, noCourseHint);
        fCourse = Fields.field("Class *", courseBox);
        fDate = Fields.field("Due date", dateWithShortcuts());
        fSubtasks = Fields.field("Subtasks", new VBox(6, subtaskList,
                Ui.linkButton("+ Add subtask", () -> addSubtaskField(""))));

        configureControls();
        loadChoices();
        category.setValue(p.category);
        applyPreset(p);
        if (a != null) loadAssignment(a);
        if (t != null) loadTask(t);
        if (e != null) loadEvent(e);
        category.setDisable(editing);

        form = buildForm();
        scroll = new ScrollPane(form);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setPrefViewportWidth(560);
        VBox content = new VBox(10, scroll, error);
        getDialogPane().setContent(content);
        category.valueProperty().addListener((o, x, y) -> updateVisibility());
        status.valueProperty().addListener((o, x, y) -> updateVisibility());
        recurrence.valueProperty().addListener((o, x, y) -> updateVisibility());
        course.valueProperty().addListener((o, x, y) -> {
            loadGradeCategories();
            updateVisibility();
        });
        updateVisibility();
        setOnShown(ev -> Platform.runLater(() -> {
            fitToContent();
            title.requestFocus();
            title.end();
        }));
    }

    private HBox dateWithShortcuts() {
        HBox shortcuts = new HBox(2,
                Ui.linkButton("Today", () -> date.setValue(LocalDate.now())),
                Ui.linkButton("Tomorrow", () -> date.setValue(LocalDate.now().plusDays(1))),
                Ui.linkButton("+1 week", () -> date.setValue((date.getValue() == null ? LocalDate.now() : date.getValue()).plusWeeks(1))));
        shortcuts.setAlignment(Pos.CENTER_LEFT);
        HBox box = new HBox(8, Ui.grow(date), shortcuts);
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    private void configureControls() {
        Fields.cells(category, ItemCategory::getLabel);
        Fields.cells(course, c -> c.getId() == null ? c.getName() : c.getName() + (c.getTeacher() == null ? "" : " · " + c.getTeacher()));
        Fields.cells(relatedCourse, Course::getName);
        Fields.cells(activity, Extracurricular::getName);
        Fields.cells(type, AssignmentType::getLabel);
        Fields.cells(eventType, EventType::getLabel);
        Fields.cells(priority, Priority::getLabel);
        Fields.cells(status, AssignmentStatus::getLabel);
        Fields.cells(recurrence, Recurrence::getLabel);
        Fields.cells(gradeCategory, g -> g.getId() == null ? "None" : g.toString());
        priority.setValue(Priority.MEDIUM);
        eventType.setValue(EventType.EVENT);
        status.setValue(AssignmentStatus.NOT_COMPLETED);
        recurrence.setValue(Recurrence.NONE);
        interval.setEditable(true);
        interval.setMaxWidth(Double.MAX_VALUE);
        description.setPrefRowCount(3);
        description.setWrapText(true);
        description.setPromptText("Details, instructions, links…");
        notes.setPrefRowCount(2);
        notes.setWrapText(true);
        notes.setPromptText("Private notes");
        project.getStyleClass().add("square");
        completed.getStyleClass().add("square");
    }

    private void loadChoices() {
        List<Course> cs = ctx.courses.list();
        course.setItems(FXCollections.observableArrayList(cs));
        List<Course> related = new ArrayList<>();
        related.add(NO_COURSE);
        related.addAll(cs);
        relatedCourse.setItems(FXCollections.observableArrayList(related));
        relatedCourse.setValue(NO_COURSE);
        List<Extracurricular> acts = new ArrayList<>();
        acts.add(NO_ACTIVITY);
        acts.addAll(ctx.activities.list());
        activity.setItems(FXCollections.observableArrayList(acts));
        activity.setValue(NO_ACTIVITY);
        if (!cs.isEmpty()) course.setValue(cs.get(0));
        noCourseHint.setText(cs.isEmpty() ? "You don't have any classes yet." : "");
        Fields.show(noCourseHint, cs.isEmpty());
        if (cs.isEmpty()) {
            HBox hint = new HBox(4, Ui.label("No classes yet.", "field-hint"), Ui.linkButton("Create a class…", () ->
                    actions.newCourse().ifPresent(c -> {
                        Long keep = c.getId();
                        loadChoices();
                        course.getItems().stream().filter(x -> keep.equals(x.getId())).findFirst().ifPresent(course::setValue);
                    })));
            hint.setAlignment(Pos.CENTER_LEFT);
            ((VBox) course.getParent()).getChildren().setAll(course, hint);
        } else if (course.getParent() instanceof VBox box) {
            box.getChildren().setAll(course);
        }
    }

    private void loadGradeCategories() {
        Course c = course.getValue();
        List<GradeCategory> list = new ArrayList<>();
        GradeCategory none = new GradeCategory(null, "None", 0);
        list.add(none);
        if (c != null && c.getId() != null) list.addAll(ctx.courses.categories(c.getId()));
        GradeCategory previous = gradeCategory.getValue();
        gradeCategory.setItems(FXCollections.observableArrayList(list));
        gradeCategory.setValue(list.stream().filter(g -> previous != null && Objects.equals(g.getId(), previous.getId()))
                .findFirst().orElse(none));
    }

    private void applyPreset(Preset p) {
        if (p.title != null) title.setText(p.title);
        if (p.date != null) date.setValue(p.date);
        if (p.courseId != null) {
            course.getItems().stream().filter(c -> p.courseId.equals(c.getId())).findFirst().ifPresent(course::setValue);
            relatedCourse.getItems().stream().filter(c -> p.courseId.equals(c.getId())).findFirst().ifPresent(relatedCourse::setValue);
        }
        if (p.activityId != null)
            activity.getItems().stream().filter(x -> p.activityId.equals(x.getId())).findFirst().ifPresent(activity::setValue);
        project.setSelected(p.project);
        updateTypeChoices();
        loadGradeCategories();
        if (!editing) addSubtaskField("");
    }

    private void updateTypeChoices() {
        ItemCategory c = category.getValue();
        AssignmentType current = type.getValue();
        List<AssignmentType> types;
        if (editing) types = Arrays.asList(AssignmentType.values());
        else if (c == ItemCategory.TEST) types = Arrays.stream(AssignmentType.values()).filter(AssignmentType::isAssessment).toList();
        else types = Arrays.stream(AssignmentType.values()).filter(t -> !t.isAssessment()).toList();
        type.setItems(FXCollections.observableArrayList(types));
        type.setValue(current != null && types.contains(current) ? current : types.contains(AssignmentType.TEST) && c == ItemCategory.TEST
                ? AssignmentType.TEST : types.get(0));
    }

    private void loadAssignment(Assignment a) {
        updateTypeChoices();
        title.setText(a.getTitle());
        course.getItems().stream().filter(c -> c.getId().equals(a.getCourseId())).findFirst().ifPresent(course::setValue);
        type.setValue(a.getType());
        points.setText(a.getPointsPossible() == null ? "" : NumberUtil.trim(a.getPointsPossible()));
        date.setValue(a.getDueDate());
        time.setText(DateUtil.formatTime(a.getDueTime()));
        priority.setValue(a.getPriority());
        estimate.setText(DurationUtil.format(a.getEstimatedMinutes()));
        actual.setText(DurationUtil.format(a.getActualMinutes()));
        status.setValue(a.getStatus());
        earned.setText(a.getPointsEarned() == null ? "" : NumberUtil.trim(a.getPointsEarned()));
        description.setText(a.getDescription());
        notes.setText(a.getNotes());
        loadGradeCategories();
        gradeCategory.getItems().stream().filter(g -> Objects.equals(g.getId(), a.getCategoryId())).findFirst().ifPresent(gradeCategory::setValue);
    }

    private void loadTask(Task t) {
        title.setText(t.getTitle());
        if (t.getActivityId() != null)
            activity.getItems().stream().filter(x -> t.getActivityId().equals(x.getId())).findFirst().ifPresent(activity::setValue);
        if (t.getCourseId() != null)
            relatedCourse.getItems().stream().filter(c -> t.getCourseId().equals(c.getId())).findFirst().ifPresent(relatedCourse::setValue);
        date.setValue(t.getDueDate());
        time.setText(DateUtil.formatTime(t.getDueTime()));
        priority.setValue(t.getPriority());
        estimate.setText(DurationUtil.format(t.getEstimatedMinutes()));
        actual.setText(DurationUtil.format(t.getActualMinutes()));
        recurrence.setValue(t.getRecurrence());
        interval.getValueFactory().setValue(t.getRecurrenceInterval());
        project.setSelected(t.isProject());
        completed.setSelected(t.isCompleted());
        description.setText(t.getDescription());
        notes.setText(t.getNotes());
    }

    private void loadEvent(Event e) {
        title.setText(e.getTitle());
        if (e.getActivityId() != null)
            activity.getItems().stream().filter(x -> e.getActivityId().equals(x.getId())).findFirst().ifPresent(activity::setValue);
        eventType.setValue(e.getType());
        date.setValue(e.getDate());
        time.setText(DateUtil.formatTime(e.getStartTime()));
        endTime.setText(DateUtil.formatTime(e.getEndTime()));
        location.setText(e.getLocation());
        description.setText(e.getDescription());
        notes.setText(e.getNotes());
    }

    private VBox buildForm() {
        VBox form = new VBox(14);
        if (!editing) {
            modeToggle = Ui.segmented(List.of(false, true), detailed, d -> d ? "Detailed" : "Quick", d -> {
                detailed = d;
                updateVisibility();
            });
            Label hint = Ui.label("Ctrl+N opens this from anywhere", "field-hint");
            form.getChildren().add(Ui.hbox(10, modeToggle, Ui.spacer(), hint));
        }
        HBox r1 = Fields.row(fCategory, fCourse, fActivity);
        HBox r2 = Fields.row(fType, fEventType, fPoints);
        HBox r3 = Fields.row(fDate);
        HBox r4 = Fields.row(fTime, fEnd, fPriority, fEstimate);
        HBox r5 = Fields.row(fLocation);
        HBox r6 = Fields.row(fStatus, fEarned, fGradeCategory, fActual);
        HBox r7 = Fields.row(fRecurrence, fInterval, fRelated);
        rows.addAll(List.of(r1, r2, r3, r4, r5, r6, r7));
        fInterval.setMaxWidth(110);
        HBox.setHgrow(fInterval, javafx.scene.layout.Priority.NEVER);
        form.getChildren().addAll(fTitle, r1, r2, r3, r4, r5, r6, r7, project, completed, fDescription, fNotes, fSubtasks);
        form.setPrefWidth(540);
        form.setStyle("-fx-padding: 0 8 0 0;");
        return form;
    }

    private void addSubtaskField(String text) {
        TextField f = Fields.text("Subtask");
        f.setText(text);
        HBox row = new HBox(6);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getChildren().addAll(Ui.label("•", "text-faint"), Ui.grow(f), Ui.iconButton("x", "Remove", () -> subtaskList.getChildren().remove(row)));
        f.setOnAction(e -> {
            e.consume(); // Enter adds another subtask instead of submitting the dialog
            addSubtaskField("");
            Platform.runLater(() -> ((HBox) subtaskList.getChildren().get(subtaskList.getChildren().size() - 1)).getChildren().get(1).requestFocus());
        });
        subtaskList.getChildren().add(row);
    }

    private void updateVisibility() {
        ItemCategory c = category.getValue();
        if (c == null) return;
        boolean school = c.isSchool(), event = c == ItemCategory.EVENT, task = c.isTask(), d = detailed;
        if (!editing) updateTypeChoices();

        Fields.show(fCourse, school);
        Fields.show(fActivity, c == ItemCategory.EXTRACURRICULAR_TASK || event);
        Fields.fieldLabel(fActivity).setText(event ? "Activity (optional)" : "Activity *");
        Fields.show(fType, school);
        Fields.show(fEventType, event && d);
        Fields.show(fPoints, school);
        Fields.fieldLabel(fDate).setText(event ? "Date *" : "Due date");
        Fields.show(fTime, event || d);
        Fields.fieldLabel(fTime).setText(event ? "Start time" : "Due time");
        Fields.show(fEnd, event && d);
        Fields.show(fPriority, !event);
        Fields.show(fEstimate, !event && d);
        Fields.show(fLocation, event && d);
        Fields.show(fStatus, school && d);
        Fields.show(fEarned, school && d && status.getValue() == AssignmentStatus.GRADED);
        Course sel = course.getValue();
        boolean hasCats = gradeCategory.getItems().size() > 1;
        Fields.show(fGradeCategory, school && d && hasCats && sel != null && sel.getGradingMode() == GradingMode.WEIGHTED);
        Fields.show(fActual, !event && d && editing);
        Fields.show(fRecurrence, task && d);
        Fields.show(fInterval, task && d && recurrence.getValue() != Recurrence.NONE);
        Fields.show(fRelated, c == ItemCategory.PERSONAL_TASK && d);
        Fields.show(project, task && d);
        Fields.show(completed, task && editing);
        Fields.show(fDescription, d);
        Fields.show(fNotes, d);
        Fields.show(fSubtasks, d && !editing && !event);
        rows.forEach(Fields::syncRow);
        title.setPromptText(event ? "Event name" : school ? (c == ItemCategory.TEST ? "e.g. Unit 4 test" : "e.g. Problem set 3")
                : "What needs to be done?");
        fitToContent();
    }

    /** Sizes the scroll viewport to the visible fields (capped) and resizes the dialog window to match. */
    private void fitToContent() {
        if (form == null || scroll == null) return;
        form.applyCss();
        form.layout();
        double h = form.prefHeight(Math.max(540, scroll.getViewportBounds().getWidth()));
        scroll.setPrefViewportHeight(Math.min(560, Math.max(120, h)));
        if (getDialogPane().getScene() != null && getDialogPane().getScene().getWindow() != null) {
            getDialogPane().getScene().getWindow().sizeToScene();
        }
    }

    // ------------------------------------------------------------------ submit

    @Override
    protected Object submit() {
        ItemCategory c = category.getValue();
        if (title.getText() == null || title.getText().isBlank()) throw new ValidationException("Please enter a title.");
        Object[] saved = new Object[1];
        ctx.bus.batch(() -> saved[0] = switch (c) {
            case SCHOOL_ASSIGNMENT, TEST -> saveAssignment();
            case EVENT -> saveEvent();
            case EXTRACURRICULAR_TASK, PERSONAL_TASK -> saveTask(c);
        });
        return saved[0];
    }

    private List<String> subtaskTitles() {
        List<String> out = new ArrayList<>();
        if (!detailed || editing) return out;
        for (var n : subtaskList.getChildren()) {
            TextField f = (TextField) ((HBox) n).getChildren().get(1);
            if (!f.getText().isBlank()) out.add(f.getText().trim());
        }
        return out;
    }

    private Assignment saveAssignment() {
        Course sel = course.getValue();
        if (sel == null || sel.getId() == null) throw new ValidationException("Choose a class (or create one first).");
        AssignmentType t = type.getValue();
        Assignment a = editing ? editAssignment : Assignment.create(t);
        a.setType(t);
        a.setTitle(title.getText());
        a.setCourseId(sel.getId());
        a.setDueDate(Fields.readDate(date, "Due date", false));
        a.setDueTime(Fields.readTime(time, "Due time"));
        a.setPointsPossible(Fields.readNumber(points, "Points possible"));
        a.setPriority(priority.getValue());
        if (detailed) {
            a.setEstimatedMinutes(Fields.readMinutes(estimate, "Estimated time"));
            if (editing) a.setActualMinutes(Fields.readMinutes(actual, "Time spent"));
            a.setStatus(status.getValue());
            a.setPointsEarned(status.getValue() == AssignmentStatus.GRADED ? Fields.readNumber(earned, "Points earned") : null);
            GradeCategory g = gradeCategory.getValue();
            a.setCategoryId(fGradeCategory.isVisible() && g != null ? g.getId() : (editing ? a.getCategoryId() : null));
            if (a.getCategoryId() != null && sel.getId() != null && !ctx.courses.categories(sel.getId()).stream()
                    .anyMatch(x -> x.getId().equals(a.getCategoryId()))) a.setCategoryId(null);
            a.setDescription(Fields.trimToNull(description.getText()));
            a.setNotes(Fields.trimToNull(notes.getText()));
        }
        Assignment result = ctx.assignments.save(a);
        for (String s : subtaskTitles()) ctx.tasks.addAssignmentSubtask(result.getId(), s, null);
        return result;
    }

    private Event saveEvent() {
        Event e = editing ? editEvent : new Event();
        e.setTitle(title.getText());
        Extracurricular act = activity.getValue();
        e.setActivityId(act == null || act.getId() == null ? null : act.getId());
        e.setDate(Fields.readDate(date, "Date", true));
        e.setStartTime(Fields.readTime(time, "Start time"));
        if (detailed) {
            e.setType(eventType.getValue());
            e.setEndTime(Fields.readTime(endTime, "End time"));
            e.setLocation(Fields.trimToNull(location.getText()));
            e.setDescription(Fields.trimToNull(description.getText()));
            e.setNotes(Fields.trimToNull(notes.getText()));
        }
        return ctx.events.save(e);
    }

    private Task saveTask(ItemCategory c) {
        Task t = editing ? editTask : new Task();
        t.setTitle(title.getText());
        if (c == ItemCategory.EXTRACURRICULAR_TASK) {
            Extracurricular act = activity.getValue();
            if (act == null || act.getId() == null) throw new ValidationException("Choose the activity this task belongs to.");
            t.setActivityId(act.getId());
            t.setCategory(TaskCategory.EXTRACURRICULAR);
        } else {
            t.setActivityId(null);
            if (t.getCategory() == TaskCategory.EXTRACURRICULAR || !editing) t.setCategory(TaskCategory.PERSONAL);
        }
        t.setDueDate(Fields.readDate(date, "Due date", false));
        t.setDueTime(Fields.readTime(time, "Due time"));
        t.setPriority(priority.getValue());
        if (detailed) {
            if (c == ItemCategory.PERSONAL_TASK) {
                Course rc = relatedCourse.getValue();
                t.setCourseId(rc == null || rc.getId() == null ? null : rc.getId());
                if (t.getCourseId() != null && t.getAssignmentId() == null) t.setCategory(TaskCategory.SCHOOL);
            }
            t.setEstimatedMinutes(Fields.readMinutes(estimate, "Estimated time"));
            if (editing) t.setActualMinutes(Fields.readMinutes(actual, "Time spent"));
            Integer n = interval.getValue();
            t.setRecurrence(recurrence.getValue());
            t.setRecurrenceInterval(n == null ? 1 : n);
            if (t.isRecurring() && t.getDueDate() == null)
                throw new ValidationException("Repeating tasks need a due date to repeat from.");
            t.setProject(project.isSelected());
            t.setDescription(Fields.trimToNull(description.getText()));
            t.setNotes(Fields.trimToNull(notes.getText()));
        }
        if (editing && completed.isSelected() != t.isCompleted()) {
            ctx.tasks.save(t);
            ctx.tasks.setCompleted(t.getId(), completed.isSelected());
            return ctx.tasks.get(t.getId()).orElse(t);
        }
        Task result = ctx.tasks.save(t);
        for (String s : subtaskTitles()) ctx.tasks.addSubtask(result.getId(), s, null);
        return result;
    }
}
