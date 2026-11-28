package com.studyhub.view;

import com.studyhub.view.components.Toast;
import javafx.stage.Window;

import java.time.LocalDate;

/** Navigation contract implemented by the main window; lets any view jump to any other. */
public interface Navigator {
    enum Page { DASHBOARD, CLASSES, CALENDAR, ACTIVITIES, TASKS, SETTINGS, SEARCH }

    void show(Page page);
    void openCourse(long courseId);
    void openActivity(long activityId);
    void openSearch(String query);
    void openCalendarAt(LocalDate date);
    Window window();
    Toast toast();
}
