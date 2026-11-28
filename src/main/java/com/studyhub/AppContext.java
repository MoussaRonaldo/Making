package com.studyhub;

import com.studyhub.repository.AssignmentRepository;
import com.studyhub.repository.CourseRepository;
import com.studyhub.repository.Database;
import com.studyhub.repository.EventRepository;
import com.studyhub.repository.ExtracurricularRepository;
import com.studyhub.repository.GradeCategoryRepository;
import com.studyhub.repository.SettingsRepository;
import com.studyhub.repository.TaskRepository;
import com.studyhub.service.AssignmentService;
import com.studyhub.service.BackupService;
import com.studyhub.service.CalendarService;
import com.studyhub.service.CourseService;
import com.studyhub.service.DashboardService;
import com.studyhub.service.DataBus;
import com.studyhub.service.EventService;
import com.studyhub.service.ExtracurricularService;
import com.studyhub.service.GradeService;
import com.studyhub.service.SearchService;
import com.studyhub.service.SettingsService;
import com.studyhub.service.TaskService;

import java.time.Clock;

/** Composition root: wires repositories and services around one database connection. */
public class AppContext implements AutoCloseable {
    public final Database db;
    public final DataBus bus = new DataBus();
    public final Clock clock;

    public final SettingsService settings;
    public final CourseService courses;
    public final AssignmentService assignments;
    public final GradeService grades;
    public final ExtracurricularService activities;
    public final EventService events;
    public final TaskService tasks;
    public final CalendarService calendar;
    public final DashboardService dashboard;
    public final SearchService search;
    public final BackupService backup;

    public AppContext(Database db) { this(db, Clock.systemDefaultZone()); }

    public AppContext(Database db, Clock clock) {
        this.db = db;
        this.clock = clock;
        var courseRepo = new CourseRepository(db);
        var categoryRepo = new GradeCategoryRepository(db);
        var assignmentRepo = new AssignmentRepository(db);
        var activityRepo = new ExtracurricularRepository(db);
        var eventRepo = new EventRepository(db);
        var taskRepo = new TaskRepository(db);
        var settingsRepo = new SettingsRepository(db);

        settings = new SettingsService(settingsRepo, bus);
        courses = new CourseService(db, courseRepo, categoryRepo, assignmentRepo, bus);
        assignments = new AssignmentService(assignmentRepo, courseRepo, categoryRepo, taskRepo, bus, clock);
        grades = new GradeService(assignmentRepo, categoryRepo, settings, clock);
        activities = new ExtracurricularService(activityRepo, eventRepo, taskRepo, bus);
        events = new EventService(eventRepo, activityRepo, bus);
        tasks = new TaskService(db, taskRepo, activityRepo, courseRepo, assignmentRepo, settings, bus, clock);
        calendar = new CalendarService(assignmentRepo, eventRepo, taskRepo, courseRepo, activityRepo,
                assignments, events, tasks, clock);
        dashboard = new DashboardService(calendar, courses, grades, settings, clock);
        search = new SearchService(courseRepo, assignmentRepo, eventRepo, activityRepo, taskRepo, calendar);
        backup = new BackupService(db, settings, courses, assignments, bus, clock);
    }

    @Override
    public void close() { db.close(); }
}
