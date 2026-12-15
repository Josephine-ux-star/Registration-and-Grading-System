package rgs.ui;

import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;
import rgs.dao.RegistrationDao.Registration;
import rgs.dao.StudentDao;
import rgs.model.ProgrammeCatalog;
import rgs.model.Student;
import rgs.service.GradingService;
import rgs.service.ResultsService;
import rgs.service.ResultsService.SemesterAverage;
import rgs.service.ResultsService.Transcript;
import rgs.service.Session;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/** A student's results, CWA and grade predictor. The administrator picks a student; a student sees their own. */
public class TranscriptPane extends VBox {

    private final StudentDao studentDao = new StudentDao();
    private final ResultsService service = new ResultsService();

    private final TextField studentSearch = new TextField();
    private final ComboBox<Student> studentBox = new ComboBox<>();

    private final Label studentInfo = new Label();
    private final Label cwaNumber = new Label("-");
    private final Label creditsNumber = new Label("-");
    private final Label classText = new Label("-");
    private final Label standingText = new Label("-");
    private final Label semesterLine = new Label();
    private final Label trailingLine = new Label();
    private final TableView<Registration> resultsTable = new TableView<>();
    private final TableView<Registration> examTable = new TableView<>();
    private final TextField targetField = new TextField("70");
    private final TextField creditsField = new TextField("20");
    private final Label targetResult = new Label();

    private final boolean pickStudent;
    private Student currentStudent;
    private Transcript transcript;
    private boolean loading;

    public TranscriptPane(boolean pickStudent) {
        this.pickStudent = pickStudent;
        setPadding(new Insets(20, 0, 0, 0));

        VBox content = new VBox(16);
        content.setPadding(new Insets(0, 12, 24, 0));

        if (pickStudent) {
            studentSearch.setPromptText("Type a name or index number");
            studentSearch.getStyleClass().add("search-field");
            studentSearch.setPrefWidth(240);
            studentSearch.textProperty().addListener((obs, oldText, newText) -> loadStudents());

            studentBox.setPrefWidth(380);
            studentBox.setPromptText("Choose a student");
            studentBox.setConverter(new StringConverter<Student>() {
                @Override
                public String toString(Student s) {
                    return s == null ? "" : s.getStudentId() + "   " + s.getName();
                }

                @Override
                public Student fromString(String text) {
                    return null;
                }
            });
            studentBox.valueProperty().addListener((obs, oldValue, newValue) -> {
                if (!loading) {
                    reload();
                }
            });
            HBox pickers = new HBox(14, field("Find student", studentSearch), field("Student", studentBox));
            pickers.setAlignment(Pos.BOTTOM_LEFT);
            content.getChildren().add(pickers);
        }

        studentInfo.getStyleClass().add("section-title");
        studentInfo.setWrapText(true);

        for (Label value : new Label[]{cwaNumber, creditsNumber}) {
            value.getStyleClass().add("card-number");
        }
        for (Label value : new Label[]{classText, standingText}) {
            value.getStyleClass().add("card-text");
            value.setWrapText(true);
        }
        HBox cards = new HBox(16,
                statCard("Cumulative Weighted Average", cwaNumber),
                statCard("Credit hours counted", creditsNumber),
                statCard("Class at current CWA", classText),
                statCard("Academic standing (advisory)", standingText));

        buildResultsTable();
        semesterLine.setWrapText(true);
        semesterLine.getStyleClass().add("page-subtitle");
        trailingLine.setWrapText(true);

        Label predictorTitle = new Label("Grade predictor");
        predictorTitle.getStyleClass().add("section-title");

        buildExamTable();
        VBox targetCard = buildTargetCard();

        content.getChildren().addAll(studentInfo, cards, resultsTable, semesterLine, trailingLine,
                predictorTitle, heading("What exam mark do I need? (courses waiting for an exam mark)"),
                examTable, targetCard);

        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("transparent-scroll");
        VBox.setVgrow(scroll, Priority.ALWAYS);
        getChildren().add(scroll);

        if (pickStudent) {
            loadStudents();
        } else {
            try {
                String id = Session.current().studentId();
                currentStudent = id == null ? null : studentDao.findById(id);
            } catch (SQLException e) {
                showError("Could not load your record", e.getMessage());
            }
            reload();
        }
    }

    // ---------- Building the page ----------

    private void buildResultsTable() {
        resultsTable.getColumns().add(this.<Registration>column("Semester", Registration::semester));
        resultsTable.getColumns().add(this.<Registration>column("Code", Registration::courseCode));
        resultsTable.getColumns().add(this.<Registration>column("Course Title", Registration::courseTitle));
        resultsTable.getColumns().add(this.<Registration>column("Credits", r -> String.valueOf(r.credits())));
        resultsTable.getColumns().add(this.<Registration>column("CA", r -> ResultsService.mark(r.ca())));
        resultsTable.getColumns().add(this.<Registration>column("Attendance", r -> ResultsService.mark(r.attendance())));
        resultsTable.getColumns().add(this.<Registration>column("Exam", r -> ResultsService.mark(r.exam())));
        resultsTable.getColumns().add(this.<Registration>column("Total",
                r -> r.isGraded() && r.status() == null ? ResultsService.mark(r.total()) : "-"));
        resultsTable.getColumns().add(this.<Registration>column("Grade", ResultsService::grade));

        resultsTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        setWidths(resultsTable, new double[][]{{110, 120}, {70, 80}, {180, 280}, {70, 70}, {60, 60},
                {95, 100}, {60, 70}, {60, 70}, {60, 70}});
        resultsTable.setPrefHeight(290);
        resultsTable.setMinHeight(200);
        resultsTable.setPlaceholder(new Label("No courses registered yet."));
    }

    private void buildExamTable() {
        examTable.getColumns().add(this.<Registration>column("Course", r -> r.courseCode() + "   " + r.courseTitle()));
        examTable.getColumns().add(this.<Registration>column("CA + attendance so far",
                r -> ResultsService.mark(r.ca() + r.attendance()) + " / 40"));
        examTable.getColumns().add(this.<Registration>column("For A (80)", r -> needed(r, 80)));
        examTable.getColumns().add(this.<Registration>column("For B (70)", r -> needed(r, 70)));
        examTable.getColumns().add(this.<Registration>column("For C (60)", r -> needed(r, 60)));
        examTable.getColumns().add(this.<Registration>column("For D (50)", r -> needed(r, 50)));

        examTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        setWidths(examTable, new double[][]{{200, 320}, {150, 170}, {90, 100}, {90, 100}, {90, 100}, {90, 100}});
        examTable.setPrefHeight(170);
        examTable.setMinHeight(120);
        examTable.setPlaceholder(new Label("No course is waiting for an exam mark."));
    }

    private VBox buildTargetCard() {
        targetField.setPrefWidth(90);
        creditsField.setPrefWidth(90);

        Button calculate = new Button("Calculate");
        calculate.getStyleClass().add("primary-button");
        calculate.setOnAction(e -> predictTarget());

        HBox inputs = new HBox(14, field("Target CWA", targetField),
                field("Credit hours next semester", creditsField), calculate);
        inputs.setAlignment(Pos.BOTTOM_LEFT);

        targetResult.setWrapText(true);
        targetResult.getStyleClass().add("status-ok");

        VBox card = new VBox(10, heading("What average do I need next semester to reach a target CWA?"),
                inputs, targetResult);
        card.getStyleClass().add("card");
        return card;
    }

    private VBox statCard(String caption, Label value) {
        Label label = new Label(caption);
        label.getStyleClass().add("card-label");
        label.setWrapText(true);
        VBox card = new VBox(6, value, label);
        card.getStyleClass().add("card");
        card.setPrefWidth(210);
        HBox.setHgrow(card, Priority.ALWAYS);
        return card;
    }

    private Label heading(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("form-label");
        label.setWrapText(true);
        return label;
    }

    private VBox field(String label, Node control) {
        Label caption = new Label(label);
        caption.getStyleClass().add("form-label");
        return new VBox(4, caption, control);
    }

    private void setWidths(TableView<?> table, double[][] widths) {
        for (int i = 0; i < widths.length; i++) {
            table.getColumns().get(i).setMinWidth(widths[i][0]);
            table.getColumns().get(i).setPrefWidth(widths[i][1]);
        }
    }

    private <T> TableColumn<T, String> column(String title, Function<T, String> getter) {
        TableColumn<T, String> col = new TableColumn<>(title);
        col.setCellValueFactory(cell -> new SimpleStringProperty(getter.apply(cell.getValue())));
        return col;
    }

    // ---------- Loading ----------

    private void loadStudents() {
        try {
            String keyword = studentSearch.getText() == null ? "" : studentSearch.getText().trim();
            List<Student> students = keyword.isEmpty() ? studentDao.findAll() : studentDao.search(keyword);

            Student previous = studentBox.getValue();
            Student toSelect = null;
            if (previous != null) {
                for (Student s : students) {
                    if (s.getStudentId().equals(previous.getStudentId())) {
                        toSelect = s;
                    }
                }
            }
            if (toSelect == null && !students.isEmpty()) {
                toSelect = students.get(0);
            }

            loading = true;
            studentBox.setItems(FXCollections.observableArrayList(students));
            studentBox.setValue(toSelect);
            loading = false;
            reload();
        } catch (SQLException e) {
            loading = false;
            showError("Could not load students", e.getMessage());
        }
    }

    private void reload() {
        if (pickStudent) {
            currentStudent = studentBox.getValue();
        }
        transcript = null;
        targetResult.setText("");

        if (currentStudent == null) {
            studentInfo.setText(pickStudent ? "Choose a student to see their results."
                    : "Your account is not linked to a student record yet. Please contact the administrator.");
            resultsTable.getItems().clear();
            examTable.getItems().clear();
            cwaNumber.setText("-");
            creditsNumber.setText("-");
            classText.setText("-");
            standingText.setText("-");
            semesterLine.setText("");
            trailingLine.setText("");
            return;
        }

        try {
            transcript = service.transcriptFor(currentStudent);

            studentInfo.setText(currentStudent.getName() + "   |   " + currentStudent.getProgram()
                    + "   |   Level " + currentStudent.getLevel()
                    + "   |   " + ProgrammeCatalog.awardLabel(currentStudent.getAwardType()));

            boolean any = transcript.countedCredits() > 0;
            cwaNumber.setText(any ? String.format(Locale.ROOT, "%.2f", transcript.cwa()) : "-");
            creditsNumber.setText(String.valueOf(transcript.countedCredits()));
            classText.setText(transcript.classification());
            standingText.setText(transcript.standing());

            resultsTable.setItems(FXCollections.observableArrayList(transcript.results()));

            if (transcript.semesters().isEmpty()) {
                semesterLine.setText("No fully graded results yet.");
            } else {
                List<String> parts = new ArrayList<>();
                for (SemesterAverage s : transcript.semesters()) {
                    parts.add(s.semester() + ": " + ResultsService.mark(s.average())
                            + " (" + s.credits() + " credits)");
                }
                semesterLine.setText("Semester averages:   " + String.join("   |   ", parts));
            }

            trailingLine.getStyleClass().removeAll("status-ok", "status-warn");
            if (transcript.trailing().isEmpty()) {
                trailingLine.setText("Trailing courses: none");
                trailingLine.getStyleClass().add("status-ok");
            } else {
                trailingLine.setText("Trailing courses: " + String.join(", ", transcript.trailing())
                        + "   (failed or incomplete; they can be registered again)");
                trailingLine.getStyleClass().add("status-warn");
            }

            List<Registration> waiting = new ArrayList<>();
            for (Registration r : transcript.results()) {
                if (r.ca() != null && r.attendance() != null && r.exam() == null && r.status() == null) {
                    waiting.add(r);
                }
            }
            examTable.setItems(FXCollections.observableArrayList(waiting));
        } catch (SQLException e) {
            showError("Could not load the results", e.getMessage());
        }
    }

    // ---------- Predictors ----------

    /** The exam mark needed for a target total, given the CA and attendance already scored. */
    private static String needed(Registration r, double target) {
        Double need = GradingService.requiredExamScore(r.ca(), r.attendance(), target);
        if (need == null) {
            return "Not possible";
        }
        if (need == 0) {
            return "Secured";
        }
        return ResultsService.mark(need);
    }

    private void predictTarget() {
        if (transcript == null) {
            targetResult.setText("Choose a student first.");
            return;
        }
        Double target = number(targetField.getText(), 0, 100);
        Double credits = number(creditsField.getText(), 1, 24);
        if (target == null || credits == null) {
            targetResult.setText("Enter a target CWA from 0 to 100 and credit hours from 1 to 24.");
            return;
        }
        Double required = GradingService.requiredSemesterAverage(
                transcript.weightedMarks(), transcript.countedCredits(), credits.intValue(), target);
        if (required == null) {
            targetResult.setText("A CWA of " + ResultsService.mark(target) + " cannot be reached in one semester of "
                    + credits.intValue() + " credit hours, even with 100% in every course.");
        } else {
            targetResult.setText("To reach a CWA of " + ResultsService.mark(target) + ", you need an average of "
                    + ResultsService.mark(required) + "% across " + credits.intValue()
                    + " credit hours next semester.");
        }
    }

    private static Double number(String text, double min, double max) {
        try {
            double value = Double.parseDouble(text.trim().replace(',', '.'));
            return Double.isNaN(value) || value < min || value > max ? null : value;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void showError(String header, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Error");
        alert.setHeaderText(header);
        alert.setContentText(message);
        alert.getDialogPane().getStylesheets().add(getClass().getResource("/styles.css").toExternalForm());
        alert.showAndWait();
    }
}