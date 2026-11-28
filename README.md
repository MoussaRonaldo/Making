# StudyHub: Academic Manager

StudyHub is a personal academic management desktop app built with **Java 21 + JavaFX**. It keeps your classes, grades, assignments, tests, extracurricular activities, events, tasks and projects in one place. Everything is saved automatically to a local **SQLite** database.

## Quick start

**Requirements:** JDK 21 or newer and Maven 3.8 or newer. You don't need to install JavaFX separately, because Maven downloads it for your platform.

```bash
# Run directly
mvn javafx:run

# Or build a self-contained runnable jar and launch it
mvn package
java -jar target/studyhub-1.0.0-all.jar
```

`mvn package` also runs the automated tests.

* **Data location:** `~/.studyhub/studyhub.db`. Daily automatic backups go to `~/.studyhub/backups/`.
  You can use a different folder with `-Dstudyhub.home=/path/to/dir`, for example `java -Dstudyhub.home=/tmp/demo -jar target/studyhub-1.0.0-all.jar`.
* On first launch the app starts empty and shows guided empty states ("Create your first class", and so on). It contains no mock data.
* The fat jar includes JavaFX native libraries for the OS it was built on. Build it on the platform where you'll run it.
* JavaFX may print `Unsupported JavaFX configuration: classes were loaded from 'unnamed module'` when launched from the classpath. This warning is harmless.

### Keyboard shortcuts
| Shortcut | Action |
|---|---|
| `Ctrl+N` (`Cmd+N` on macOS) | Quick Add from any page |
| `Ctrl+F` | Focus global search |
| `Ctrl+1` … `Ctrl+6` | Dashboard, Classes, Calendar, Extracurriculars, Tasks, Settings |
| `Enter` in a subtask field | Add another subtask |

## Features

### Navigation and UI
* A sidebar with **Dashboard** (the default page), **Classes**, **Calendar**, **Extracurriculars**, **Tasks** and **Settings**.
* A top bar that is always visible, with **global search**, a **reminders bell** (count of overdue and due-today items) and a **Quick add** button.
* A modern card-based design with rounded cards, consistent spacing and colour-coded item types:
  * blue: assignment
  * red: test
  * purple: event
  * orange: competition
  * green: task
  * teal: project
* **Light and dark themes**. You can switch from the sidebar or from Settings, and the choice is remembered.
* Responsive two-column layouts that stack on narrow windows.
* Toast notifications with **Undo** when you complete something.

### Adding items: Quick Add and Detailed Add
One form handles every item type and can be opened from any page:
* **Quick** mode asks only for the essentials: title, category, class or activity, date and priority.
* **Detailed** mode adds the description, due time, estimated time, notes, subtasks, repeat rules, project flag, related class, points, status and grade category.
* **Categories:** School assignment, Test / exam, Extracurricular task, Event, Personal task. The fields change to match the category you pick.
* Dates accept `MM/DD/YYYY`, `YYYY-MM-DD`, `today` and `tomorrow`. One-click shortcuts set Today, Tomorrow or +1 week. Times accept `3:30 PM`, `15:30` or `3pm`. Durations accept `45`, `1h 30m` or `1.5h`.
* **Validation:** errors appear in a banner pinned above the buttons and the dialog stays open, so you don't lose what you typed.

### Classes and grades
* Create, edit and delete classes, each with a name, teacher, room, colour, grading mode and description.
* Each class has its own page:
  * Assignments and tests, filtered by **Upcoming / Missing / Ungraded / Graded / All**.
  * One-click complete, grade, edit and delete.
  * Tasks linked to the class.
* **Assignment states:** *Not completed*, *Completed (ungraded)* and *Graded*.
* **Points-based grading** comes first. **Weighted categories** are fully supported per class: choose "Grading settings…" to define categories and weights, then assign items to categories.
* **Grade calculation rules:**
  * Extra credit is supported.
  * Ungraded work never counts as zero.
  * Missing work (overdue and not completed) counts as zero only if you turn that on in Settings.
* The grade card shows the percentage, letter grade, points, and graded/ungraded/missing/to-do counts, plus warnings (for example, when weights don't add up to 100%).
* A **grade trend chart** shows your running course grade against each assignment's score.

### Assignments
Each assignment has a title, description, class, type (homework, quiz, test, exam, project, lab, essay, …), due date and time, points possible and earned, status, priority, estimated time, actual time spent, notes and subtasks. Quizzes, tests and exams are loaded as the `Test` subclass and appear separately as "Upcoming tests".

### Extracurriculars
* Activities are independent of classes. Each has a name, role, colour, description and **notes** (edited inline and saved automatically).
* An activity's page shows:
  * Events and competitions (Upcoming / Past / All), including locations.
  * Tasks and projects as a hierarchy.
  * Upcoming deadlines.
  * A **Competitions & locations** list.
* Deleting an activity asks for confirmation and lists how many events and tasks will be removed with it.

### Tasks, subtasks and projects
* Tasks can be standalone, belong to an activity, link to a class, or be a subtask of another task or of an assignment.
* **Hierarchical subtasks** can be nested to any depth, with expand and collapse. A **project** shows a progress bar based on its completed subtasks.
* **Recurring tasks:** daily, weekly, monthly, or every N days. Completing one schedules the next occurrence (once only, even if you uncheck and re-check it), and the subtasks are copied with their date offsets.
* Also supported: priority (Low, Medium, High, Urgent), estimated and actual time, a completion timestamp and overdue indicators.
* The Tasks page can filter by status (active, today, this week, overdue, no date, completed, all), category (personal, school, extracurricular, projects only), priority and text. It can sort by due date, priority, title, newest or status. There's also an inline quick-task field and a right-click menu (open, edit, add subtask, due today, due tomorrow, delete).

### Calendar
* **Month, week and day** views with previous/next/today navigation.
* Every assignment, test, event, competition and dated task appears automatically, colour-coded. The calendar is a *computed view* with no copied records, so editing an item can never leave a duplicate or stale calendar entry.
* **How to use it:**
  * Click a day to list its items in the side panel.
  * Click an item to open its details (complete, grade, reschedule, edit, delete, open its class or activity).
  * Double-click a day to create something on that date, or use **New ▾**.
* **Drag and drop rescheduling:** drag an item onto another day in month or week view.
* An "Upcoming deadlines" panel and a legend.

### Dashboard and weekly overview
* **Stat cards** for due today, overdue, left this week (with estimated hours) and completed. Click a card to filter the list.
* **Today's checklist:** today's items plus overdue items. Check them off in place, or add a task for today inline.
* **Filters:** Today, Upcoming, This week, Overdue, Completed, All.
* A Tomorrow card, current grades (with missing badges), a **weekly workload** bar chart (estimated time per day, colour-coded by load; click a bar to open that day), upcoming tests, upcoming events and recently completed items.
* The **Weekly overview** tab shows a 7-day strip, what's due this week, completed this week, tests and important events, with week navigation.

### Search
Global search covers classes, assignments, tests, events, activities and tasks, including descriptions, notes and locations. It searches as you type, and `%` and `_` are matched literally. Clicking a result opens it directly.

### Reminders
* A reminder toast at startup summarizes overdue and due-today items. You can turn this off in Settings.
* A toast appears when a timed item is due or starting within the next hour.
* The bell popup lists overdue items and items due today or tomorrow.

### Data integrity and backups
* **Automatic saving:** every change is written to SQLite immediately.
* **Schema migrations:** the database schema is versioned and upgrades in transactions. A database from a newer app version is refused safely.
* **Foreign keys and deletion rules:**
  * Deleting a class removes its assignments, grades and assignment subtasks, but keeps general tasks linked to it (they're unlinked).
  * Deleting a task removes its subtasks.
  * Deleting an activity removes its events and tasks.
* Every delete asks for confirmation and states what else will be removed.
* **Duplicate prevention:**
  * Class and activity names are unique, ignoring case.
  * The same assignment title and due date can't appear twice in one class.
  * Identical events are rejected.
  * Repeated completion can't create duplicate recurring tasks.
* **Validation:** required fields, non-negative points and durations, real dates (for example, 2/30 is rejected), end time after start time, no cycles in the subtask hierarchy, and grade categories that belong to the right class.
* **Backups (Settings → Data & backups):**
  * Export or restore a full **JSON backup**. Restores are atomic, so a bad file changes nothing.
  * Restore from automatic daily backups (the latest 10 are kept).
  * Make a backup on demand.
  * Export a consistent **SQLite database copy**.
  * Export grades as **CSV**.
  * Restoring or deleting all data first writes a safety backup.

## Architecture

The app uses a layered MVC-style design. Views never talk to JDBC directly, and services hold all business rules.

```
com.studyhub
├── App / Launcher / AppContext      JavaFX entry point, plain-main launcher, composition root
├── model        Course, Assignment, Test (extends Assignment), Extracurricular, Event, Task,
│                CalendarEntry (computed projection), GradeCategory, GradeSummary, GradePoint, enums
├── repository   Database (JDBC wrapper, re-entrant transactions), Migrations (versioned schema),
│                one repository per table, SettingsRepository
├── service      CourseService, AssignmentService, GradeService, ExtracurricularService, EventService,
│                TaskService (hierarchy, recurrence, filtering), CalendarService (aggregation & dispatch),
│                DashboardService, SearchService, BackupService, SettingsService,
│                DataBus (change notifications that keep all views in sync), ValidationException
├── view         MainView (shell + Navigator), Actions (controller layer shared by all pages), Theme
│   ├── pages        Dashboard, Classes, ClassDetail, Calendar, Activities, ActivityDetail, Tasks, Settings, Search
│   ├── dialogs      ItemFormDialog (Quick/Detailed add & edit), EntryDetailDialog, Course/Activity/Grade/Categories dialogs
│   └── components   EntryRow, TaskTree, TwoColumn (responsive), Toast, Icons (SVG), Fields, Ui helpers
└── util         DateUtil, DurationUtil, NumberUtil, AppPaths
resources/com/studyhub/css/app.css   design tokens + light/dark themes
```

**How the parts fit together:**
* **Single source of truth.** The calendar, dashboard, weekly overview and search all build `CalendarEntry` projections from the source tables, so nothing is ever entered twice.
* **View synchronisation.** Every service mutation publishes on the `DataBus`. `MainView` combines bursts of changes into one refresh of the visible page and the reminder badge.
* **Extensibility.**
  * Grading modes are an enum with a per-course setting (POINTS or WEIGHTED).
  * Adding a column only needs a new migration step plus the repository mapping. JSON backups dump tables generically, so they pick up new columns automatically.
  * New item types plug into `EntryKind` and `CalendarService`.

## Testing

```bash
mvn test                 # 17 JUnit tests against real SQLite files
scripts/ui-smoke.sh      # drives the real GUI under Xvfb (Linux) and writes screenshots to target/screens
```

**JUnit tests (`WorkflowTest`, `ParsingTest`)** cover the acceptance workflows end to end:
* Create a class, then add an assignment and check it appears on the calendar.
* Change the deadline: the calendar moves the item without duplicating it.
* Complete the item (ungraded work doesn't affect the grade), then grade it: the grade recalculates and the trend updates.
* Weighted categories, and missing work counted as zero only when enabled.
* Activity, then event, then calendar, then cascade delete.
* Projects with nested subtasks, progress and cycle prevention.
* Recurring tasks that don't duplicate.
* Persistence after closing and reopening the database, plus search.
* Class deletion rules, validation and duplicate prevention, dashboard filters, and rescheduling and completing from calendar entries.
* JSON backup round trip, rejected garbage input, database copy, CSV export, and the once-a-day auto-backup.
* Literal wildcard search, empty-database behaviour, and date/time/duration parsing edge cases (`2/30/2026`, `25:00`, and so on).

**`UiSmoke`** launches the real application window and works through it like a user:
* Visits every page.
* Uses Quick Add to create a task.
* Uses Detailed Add to create an assignment with a subtask, typing an invalid date first and checking that the error banner appears and the dialog stays open.
* Opens the item from the calendar and completes it.
* Grades it.
* Creates a class and an activity and event through their dialogs, and checks the event appears on the calendar.
* Deletes a class through the confirmation dialog, and cancels another delete.
* Switches to dark mode, resizes to a narrow window and checks the empty states.

It finishes with 22 assertions passing.

## Remaining limitations

* There are no OS-level (system tray) notifications. Reminders appear inside the app while it's running.
* Drag and drop rescheduling changes the **date**. To change the time, use the edit form.
* Events are single-day, with optional start and end times. Multi-day events aren't modelled.
* Weighted categories are configured per class, with no templates shared across classes.
* Single-user and local only, with no cloud sync. Use the JSON export/restore to move data between computers.
* The UI text is English only, and dates use US format (`MM/DD/YYYY`).
