package com.studyhub.view.pages;

import com.studyhub.model.CalendarEntry;
import com.studyhub.model.Course;
import com.studyhub.model.Extracurricular;
import com.studyhub.service.SearchService;
import com.studyhub.view.Actions;
import com.studyhub.view.components.EntryRow;
import com.studyhub.view.components.Ui;
import javafx.scene.Node;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.List;

/** Global search results across all record types. */
public class SearchPage extends Page {
    private String query = "";

    public SearchPage(Actions actions) { super(actions); }

    public void setQuery(String q) {
        query = q == null ? "" : q.trim();
        scrollToTop();
    }

    @Override
    public void refresh() {
        SearchService.Results r = ctx.search.search(query);
        root.getChildren().setAll(header(query.isEmpty() ? "Search" : "Results for “" + query + "”",
                query.isEmpty() ? "Type in the search box above to search everything." : r.total() + " match" + (r.total() == 1 ? "" : "es")));
        if (query.isEmpty()) return;
        if (r.total() == 0) {
            root.getChildren().add(Ui.card(null, Ui.emptyState("search", "Nothing found",
                    "No classes, assignments, tests, events, activities or tasks match “" + query + "”.", null)));
            return;
        }
        if (!r.courses().isEmpty()) {
            VBox box = new VBox(2);
            for (Course c : r.courses()) {
                HBox row = Ui.hbox(10, Ui.colorDot(c.getColor()), Ui.label(c.getName(), "item-title"),
                        Ui.label(c.getTeacher() == null ? "" : c.getTeacher(), "item-sub"));
                row.getStyleClass().add("item-row");
                row.setOnMouseClicked(e -> actions.nav().openCourse(c.getId()));
                box.getChildren().add(row);
            }
            root.getChildren().add(Ui.panel("Classes · " + r.courses().size(), null, box));
        }
        if (!r.activities().isEmpty()) {
            VBox box = new VBox(2);
            for (Extracurricular a : r.activities()) {
                HBox row = Ui.hbox(10, Ui.colorDot(a.getColor()), Ui.label(a.getName(), "item-title"),
                        Ui.label(a.getRole() == null ? "" : a.getRole(), "item-sub"));
                row.getStyleClass().add("item-row");
                row.setOnMouseClicked(e -> actions.nav().openActivity(a.getId()));
                box.getChildren().add(row);
            }
            root.getChildren().add(Ui.panel("Extracurriculars · " + r.activities().size(), null, box));
        }
        group("Assignments", r.assignments());
        group("Tests", r.tests());
        group("Events", r.events());
        group("Tasks", r.tasks());
    }

    private void group(String title, List<CalendarEntry> list) {
        if (list.isEmpty()) return;
        VBox box = new VBox(2);
        for (CalendarEntry e : list) box.getChildren().add(new EntryRow(actions, e, EntryRow.Style.FULL));
        Node card = Ui.panel(title + " · " + list.size(), null, box);
        root.getChildren().add(card);
    }
}
