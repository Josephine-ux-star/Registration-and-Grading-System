package rgs.ui;

import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import rgs.dao.AuditDao;
import rgs.dao.ResultsDao;
import rgs.dao.ResultsDao.CourseOption;
import rgs.dao.ResultsDao.RosterEntry;
import rgs.service.GradingService;
import rgs.service.ResultsService;
import rgs.service.Session;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/** Where lecturers and the administrator enter the marks of a course. */
public class MarksEntryPane extends VBox {

    private static final String[] STATUS_LABELS = {
            "No status (marks only)",
            "I: Incomplete (ill-health, medical report accepted)",
            "I*: Incomplete (other reason accepted by the Academic Board)",
            "I#: Incomplete (course lecturer not assessed)"};
    private static final String[] STATUS_VALUES = {null, "I", "I*", "I#"};

    private record Scores(Double ca, Double attendance, Double exam, String status) {}

    private final ResultsDao dao = new ResultsDao();
    private final AuditDao audit = new AuditDao();

    private final ComboBox<String> yearBox = new ComboBox<>();
    private final ComboBox<Integer> semesterBox = new ComboBox<>(FXCollections.observableArrayList(1, 2));
    private final ComboBox<CourseOption> courseBox = new ComboBox<>();
    private final TableView<RosterEntry> table = new TableView<>();
    private final Label summaryLabel = new Label();
    private boolean loading;

    public MarksEntryPane() {
        setSpacing(14);
        setPadding(new Insets(20, 0, 0, 0));

        // academic year and semester are guessed from today's date; they can be changed
        LocalDate today = LocalDate.now();
        int startYear = today.getMonthValue() >= 8 ? today.getYear() : today.getYear() - 1;
        for (int y = startYear - 1; y <= startYear + 1; y++) {
            yearBox.getItems().add(y + "/" + (y + 1));
        }
        yearBox.setValue(startYear + "/" + (startYear + 1));
        semesterBox.setValue(today.getMonthValue() >= 2 && today.getMonthValue() <= 7 ? 2 : 1);
        yearBox.valueProperty().addListener((obs, oldValue, newValue) -> loadCourses());
        semesterBox.valueProperty().addListener((obs, oldValue, newValue) -> loadCourses());

        courseBox.setPrefWidth(440);
        courseBox.setPromptText("No course has registrations in this semester");
        courseBox.valueProperty().addListener((obs, oldValue, newValue) -> {
            if (!loading) {
                loadRoster();
            }
        });

        HBox selectors = new HBox(14,
                field("Academic year", yearBox), field("Semester", semesterBox), field("Course", courseBox));
        selectors.setAlignment(Pos.BOTTOM_LEFT);

        buildTable();
        VBox.setVgrow(table, Priority.ALWAYS);

        summaryLabel.getStyleClass().add("page-subtitle");

        Button enterButton = new Button("Enter / edit marks");
        enterButton.getStyleClass().add("primary-button");
        enterButton.setMinWidth(Region.USE_PREF_SIZE);
        enterButton.setOnAction(e -> enterMarks());
        enterButton.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox bottom = new HBox(10, summaryLabel, spacer, enterButton);
        bottom.setAlignment(Pos.CENTER_LEFT);

        getChildren().addAll(selectors, table, bottom);
        loadCourses();
    }

    // ---------- Table ----------

    private void buildTable() {
        table.getColumns().add(column("Index Number", RosterEntry::studentId));
        table.getColumns().add(column("Name", RosterEntry::name));
        table.getColumns().add(column("CA (/30)", e -> ResultsService.mark(e.ca())));
        table.getColumns().add(column("Attendance (/10)", e -> ResultsService.mark(e.attendance())));
        table.getColumns().add(column("Exam (/60)", e -> ResultsService.mark(e.exam())));
        table.getColumns().add(column("Total", e -> e.graded() ? ResultsService.mark(e.total()) : "-"));
        table.getColumns().add(column("Grade", this::gradeOf));

        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        double[][] widths = {{150, 180}, {180, 260}, {90, 100}, {130, 140}, {90, 100}, {70, 80}, {70, 80}};
        for (int i = 0; i < widths.length; i++) {
            table.getColumns().get(i).setMinWidth(widths[i][0]);
            table.getColumns().get(i).setPrefWidth(widths[i][1]);
        }
        table.setPlaceholder(new Label("Choose a semester and a course. Students appear here once they "
                + "have registered for it."));

        table.setRowFactory(tv -> {
            TableRow<RosterEntry> row = new TableRow<>();
            row.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !row.isEmpty()) {
                    enterMarks();
                }
            });
            return row;
        });
    }

    private String gradeOf(RosterEntry e) {
        if (e.status() != null) {
            return e.status();
        }
        return e.graded() ? GradingService.letter(e.total()) : "-";
    }

    private TableColumn<RosterEntry, String> column(String title, Function<RosterEntry, String> getter) {
        TableColumn<RosterEntry, String> col = new TableColumn<>(title);
        col.setCellValueFactory(cell -> new SimpleStringProperty(getter.apply(cell.getValue())));
        return col;
    }

    private VBox field(String label, Node control) {
        Label caption = new Label(label);
        caption.getStyleClass().add("form-label");
        return new VBox(4, caption, control);
    }

    // ---------- Loading ----------

    private String semesterLabel() {
        return yearBox.getValue() + " S" + semesterBox.getValue();
    }

    private void loadCourses() {
        if (yearBox.getValue() == null || semesterBox.getValue() == null) {
            return;
        }
        try {
            CourseOption previous = courseBox.getValue();
            List<CourseOption> options = dao.coursesRegistered(semesterLabel());

            CourseOption toSelect = null;
            for (CourseOption option : options) {
                if (previous != null && option.code().equals(previous.code())) {
                    toSelect = option;
                }
            }
            if (toSelect == null && !options.isEmpty()) {
                toSelect = options.get(0);
            }

            loading = true;
            courseBox.setItems(FXCollections.observableArrayList(options));
            courseBox.setValue(toSelect);
            loading = false;
            loadRoster();
        } catch (SQLException e) {
            loading = false;
            showError("Could not load the courses", e.getMessage());
        }
    }

    private void loadRoster() {
        CourseOption course = courseBox.getValue();
        if (course == null) {
            table.setItems(FXCollections.observableArrayList());
            summaryLabel.setText("No students are registered for any course in this semester.");
            return;
        }
        try {
            List<RosterEntry> roster = dao.roster(course.code(), semesterLabel());
            table.setItems(FXCollections.observableArrayList(roster));

            int graded = 0;
            double sum = 0;
            for (RosterEntry entry : roster) {
                if (entry.graded()) {
                    graded++;
                    sum += entry.total();
                }
            }
            String text = roster.size() + " registered   |   " + graded + " fully graded";
            if (graded > 0) {
                text += "   |   class average " + ResultsService.mark(GradingService.round2(sum / graded));
            }
            summaryLabel.setText(text);
        } catch (SQLException e) {
            showError("Could not load the students", e.getMessage());
        }
    }

    // ---------- Entering marks ----------

    private void enterMarks() {
        RosterEntry entry = table.getSelectionModel().getSelectedItem();
        CourseOption course = courseBox.getValue();
        if (entry == null || course == null) {
            return;
        }
        showScoresDialog(entry, course).ifPresent(scores -> {
            try {
                String changes = describeChanges(entry, scores);
                dao.saveScores(entry.id(), scores.ca(), scores.attendance(), scores.exam(), scores.status());
                if (!changes.isEmpty()) {
                    audit.log(Session.username(), "ENTER_MARKS",
                            entry.studentId() + " " + course.code() + " " + semesterLabel() + " | " + changes);
                }
                loadRoster();
            } catch (SQLException e) {
                showError("Could not save the marks", e.getMessage());
            }
        });
    }

    private Optional<Scores> showScoresDialog(RosterEntry entry, CourseOption course) {
        Dialog<Scores> dialog = new Dialog<>();
        dialog.setTitle("Enter Marks");
        dialog.setHeaderText(course.code() + "  " + course.title() + "\n"
                + entry.name() + "  (" + entry.studentId() + ")");
        applyStyle(dialog);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        Button okButton = (Button) dialog.getDialogPane().lookupButton(ButtonType.OK);
        okButton.setText("Save");

        TextField caField = new TextField(entry.ca() == null ? "" : ResultsService.mark(entry.ca()));
        caField.setPromptText("0 to 30");
        TextField attendanceField = new TextField(
                entry.attendance() == null ? "" : ResultsService.mark(entry.attendance()));
        attendanceField.setPromptText("0 to 10");
        TextField examField = new TextField(entry.exam() == null ? "" : ResultsService.mark(entry.exam()));
        examField.setPromptText("0 to 60");

        ComboBox<String> statusBox = new ComboBox<>(FXCollections.observableArrayList(STATUS_LABELS));
        int selected = 0;
        for (int i = 0; i < STATUS_VALUES.length; i++) {
            if (Objects.equals(STATUS_VALUES[i], entry.status())) {
                selected = i;
            }
        }
        statusBox.getSelectionModel().select(selected);

        for (Region control : new Region[]{caField, attendanceField, examField, statusBox}) {
            control.setPrefWidth(380);
        }

        Label previewLabel = new Label();
        previewLabel.getStyleClass().add("section-title");
        Label errorLabel = new Label();
        errorLabel.setStyle("-fx-text-fill: #c8102e;");
        errorLabel.setWrapText(true);

        // the total and grade update while typing
        Runnable preview = () -> {
            Double ca = tryMark(caField.getText(), GradingService.MAX_CA);
            Double attendance = tryMark(attendanceField.getText(), GradingService.MAX_ATTENDANCE);
            Double exam = tryMark(examField.getText(), GradingService.MAX_EXAM);
            if (ca == null || attendance == null || exam == null) {
                previewLabel.setText("Total: -   (enter all three marks)");
            } else {
                double total = GradingService.round2(ca + attendance + exam);
                previewLabel.setText("Total: " + ResultsService.mark(total)
                        + "     Grade: " + GradingService.letter(total));
            }
        };
        caField.textProperty().addListener((obs, oldText, newText) -> preview.run());
        attendanceField.textProperty().addListener((obs, oldText, newText) -> preview.run());
        examField.textProperty().addListener((obs, oldText, newText) -> preview.run());
        preview.run();

        GridPane grid = new GridPane();
        grid.setHgap(14);
        grid.setVgap(12);
        grid.setPadding(new Insets(20, 20, 10, 20));
        grid.add(new Label("Continuous assessment (out of 30)"), 0, 0);
        grid.add(caField, 1, 0);
        grid.add(new Label("Class attendance (out of 10)"), 0, 1);
        grid.add(attendanceField, 1, 1);
        grid.add(new Label("End-of-semester exam (out of 60)"), 0, 2);
        grid.add(examField, 1, 2);
        grid.add(new Label("Status"), 0, 3);
        grid.add(statusBox, 1, 3);
        grid.add(previewLabel, 0, 4, 2, 1);
        grid.add(errorLabel, 0, 5, 2, 1);
        dialog.getDialogPane().setContent(grid);

        okButton.addEventFilter(ActionEvent.ACTION, event -> {
            String error = markError("Continuous assessment", caField.getText(), GradingService.MAX_CA);
            if (error == null) {
                error = markError("Attendance", attendanceField.getText(), GradingService.MAX_ATTENDANCE);
            }
            if (error == null) {
                error = markError("The exam mark", examField.getText(), GradingService.MAX_EXAM);
            }
            if (error != null) {
                errorLabel.setText(error);
                event.consume();
            }
        });

        dialog.setResultConverter(button -> {
            if (button != ButtonType.OK) {
                return null;
            }
            return new Scores(
                    rounded(markOf(caField.getText())),
                    rounded(markOf(attendanceField.getText())),
                    rounded(markOf(examField.getText())),
                    STATUS_VALUES[statusBox.getSelectionModel().getSelectedIndex()]);
        });

        return dialog.showAndWait();
    }

    // ---------- Helpers ----------

    /** Returns a message if the text is not a valid mark between 0 and max, or null if it is fine or empty. */
    private static String markError(String label, String text, double max) {
        String trimmed = text.trim().replace(',', '.');
        if (trimmed.isEmpty()) {
            return null;
        }
        try {
            double value = Double.parseDouble(trimmed);
            if (Double.isNaN(value) || value < 0 || value > max) {
                return label + " must be between 0 and " + ResultsService.mark(max) + ".";
            }
            return null;
        } catch (NumberFormatException e) {
            return label + " must be a number.";
        }
    }

    private static Double markOf(String text) {
        String trimmed = text.trim().replace(',', '.');
        return trimmed.isEmpty() ? null : Double.valueOf(trimmed);
    }

    private static Double tryMark(String text, double max) {
        return markError("", text, max) != null ? null : markOf(text);
    }

    private static Double rounded(Double value) {
        return value == null ? null : GradingService.round2(value);
    }

    /** Describes what changed, for the activity log, for example "Exam - -> 48". */
    private static String describeChanges(RosterEntry before, Scores after) {
        List<String> parts = new ArrayList<>();
        addChange(parts, "CA", before.ca(), after.ca());
        addChange(parts, "Attendance", before.attendance(), after.attendance());
        addChange(parts, "Exam", before.exam(), after.exam());
        if (!Objects.equals(before.status(), after.status())) {
            parts.add("Status " + (before.status() == null ? "-" : before.status())
                    + " -> " + (after.status() == null ? "-" : after.status()));
        }
        return String.join("; ", parts);
    }

    private static void addChange(List<String> parts, String label, Double before, Double after) {
        if (!Objects.equals(before, after)) {
            parts.add(label + " " + ResultsService.mark(before) + " -> " + ResultsService.mark(after));
        }
    }

    private void showError(String header, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Error");
        alert.setHeaderText(header);
        alert.setContentText(message);
        applyStyle(alert);
        alert.showAndWait();
    }

    private void applyStyle(Dialog<?> dialog) {
        dialog.getDialogPane().getStylesheets().add(getClass().getResource("/styles.css").toExternalForm());
    }
}