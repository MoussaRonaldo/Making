package com.studyhub.service;

import com.studyhub.model.Assignment;
import com.studyhub.model.CalendarEntry;
import com.studyhub.model.Course;
import com.studyhub.model.Extracurricular;
import com.studyhub.repository.AssignmentRepository;
import com.studyhub.repository.CourseRepository;
import com.studyhub.repository.EventRepository;
import com.studyhub.repository.ExtracurricularRepository;
import com.studyhub.repository.TaskRepository;

import java.util.ArrayList;
import java.util.List;

/** Global search across classes, assignments, tests, events, activities and tasks. */
public class SearchService {
    public record Results(String query, List<Course> courses, List<CalendarEntry> assignments, List<CalendarEntry> tests,
                          List<CalendarEntry> events, List<Extracurricular> activities, List<CalendarEntry> tasks) {
        public int total() {
            return courses.size() + assignments.size() + tests.size() + events.size() + activities.size() + tasks.size();
        }
    }

    private final CourseRepository courses;
    private final AssignmentRepository assignments;
    private final EventRepository events;
    private final ExtracurricularRepository activities;
    private final TaskRepository tasks;
    private final CalendarService calendar;

    public SearchService(CourseRepository courses, AssignmentRepository assignments, EventRepository events,
                         ExtracurricularRepository activities, TaskRepository tasks, CalendarService calendar) {
        this.courses = courses;
        this.assignments = assignments;
        this.events = events;
        this.activities = activities;
        this.tasks = tasks;
        this.calendar = calendar;
    }

    public Results search(String raw) {
        String q = raw == null ? "" : raw.trim().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        if (q.isEmpty()) return new Results("", List.of(), List.of(), List.of(), List.of(), List.of(), List.of());
        CalendarService.Context ctx = calendar.context();
        List<CalendarEntry> as = new ArrayList<>(), ts = new ArrayList<>();
        for (Assignment a : assignments.search(q)) {
            CalendarEntry e = calendar.of(a, ctx);
            (a.getType().isAssessment() ? ts : as).add(e);
        }
        List<CalendarEntry> evs = events.search(q).stream().map(e -> calendar.of(e, ctx)).toList();
        List<CalendarEntry> tks = tasks.search(q).stream().map(t -> calendar.of(t, ctx)).toList();
        return new Results(raw.trim(), courses.search(q), as, ts, evs, activities.search(q), tks);
    }
}
