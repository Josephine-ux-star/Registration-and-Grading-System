package rgs.ui;

import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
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
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;
import rgs.dao.AuditDao;
import rgs.dao.RegistrationDao;
import rgs.dao.RegistrationDao.Registration;
import rgs.dao.StudentDao;
import rgs.model.Course;
import rgs.model.ProgrammeCatalog;
import rgs.model.Student;
import rgs.service.RegistrationService;
import rgs.service.RegistrationService.Offer;
import rgs.service.Session;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

public class RegistrationView extends VBox {

    private final StudentDao studentDao = new StudentDao();
    private final RegistrationDao registrationDao = new RegistrationDao();
    private final RegistrationService service = new RegistrationService();
    private final AuditDao audit = new AuditDao();

    private final boolean admin = Session.isAdmin();
    private final boolean studentUser = Session.isStudent();

    private final TextField studentSearch = new TextField();
    private final ComboBox<Student> studentBox = new ComboBox<>();
    private final ComboBox<String> yearBox = new ComboBox<>();
    private final ComboBox<Integer> semesterBox = new ComboBox<>(FXCollections.observableArrayList(1, 2));

    private final Label studentInfo = new Label();
    private final Label creditStatus = new Label();
    private final TableView<Offer> availableTable = new TableView<>();
    private final TableView<Registration> registeredTable = new TableView<>();

    private Student ownStudent;      // the signed-in student (student accounts only)
    private Student currentStudent;  // the student being registered
    private boolean loading;         // stops reloads while the student list is being rebuilt

    public RegistrationView() {
        setSpacing(16);
        setPadding(new Insets(30));

        Label title = new Label("Course Registration");
        title.getStyleClass().add("page-title");
        getChildren().add(title);

        if (!admin && !studentUser) {
            Label note = new Label("Course registration is done by students and the administrator.");
            note.getStyleClass().add("page-subtitle");
            getChildren().add(note);
            return;
        }

        Label subtitle = new Label(admin
                ? "Register students for the courses of a semester"
                : "Register your courses for the semester");
        subtitle.getStyleClass().add("page-subtitle");

        // ----- academic year and semester (guessed from today's date, the user can change them) -----
        LocalDate today = LocalDate.now();
        int startYear = today.getMonthValue() >= 8 ? today.getYear() : today.getYear() - 1;
        for (int y = startYear - 1; y <= startYear + 1; y++) {
            yearBox.getItems().add(y + "/" + (y + 1));
        }
        yearBox.setValue(startYear + "/" + (startYear + 1));
        semesterBox.setValue(today.getMonthValue() >= 2 && today.getMonthValue() <= 7 ? 2 : 1);
        yearBox.valueProperty().addListener((obs, oldValue, newValue) -> reload());
        semesterBox.valueProperty().addListener((obs, oldValue, newValue) -> reload());

        HBox selectors = new HBox(14);
        selectors.setAlignment(Pos.BOTTOM_LEFT);
        if (admin) {
            studentSearch.setPromptText("Type a name or index number");
            studentSearch.getStyleClass().add("search-field");
            studentSearch.setPrefWidth(240);
            studentSearch.textProperty().addListener((obs, oldText, newText) -> loadStudents());

            studentBox.setPrefWidth(360);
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
            studentBox.valueProperty().addListener((obs, oldValue, newValue) -> reload());

            selectors.getChildren().addAll(field("Find student", studentSearch), field("Student", studentBox));
        }
        selectors.getChildren().addAll(field("Academic year", yearBox), field("Semester", semesterBox));

        // ----- student summary and credit status -----
        studentInfo.getStyleClass().add("section-title");
        studentInfo.setWrapText(true);
        creditStatus.setWrapText(true);
        VBox infoCard = new VBox(6, studentInfo, creditStatus);
        infoCard.getStyleClass().add("card");

        // ----- the two lists -----
        buildTables();

        Button registerButton = new Button("Register selected course");
        registerButton.getStyleClass().add("primary-button");
        registerButton.setOnAction(e -> registerSelected());

        Button registerAllButton = new Button("Register all current courses");
        registerAllButton.getStyleClass().add("secondary-button");
        registerAllButton.setOnAction(e -> registerAll());

        Button dropButton = new Button("Drop selected course");
        dropButton.getStyleClass().add("danger-button");
        dropButton.setOnAction(e -> dropSelected());

        for (Button button : new Button[]{registerButton, registerAllButton, dropButton}) {
            button.setMinWidth(Region.USE_PREF_SIZE);
        }
        registerButton.disableProperty().bind(availableTable.getSelectionModel().selectedItemProperty().isNull());
        dropButton.disableProperty().bind(registeredTable.getSelectionModel().selectedItemProperty().isNull());

        Label availableTitle = new Label("Available courses");
        availableTitle.getStyleClass().add("section-title");
        VBox availableBox = new VBox(10, availableTitle, availableTable,
                new HBox(10, registerButton, registerAllButton));
        VBox.setVgrow(availableTable, Priority.ALWAYS);
        HBox.setHgrow(availableBox, Priority.ALWAYS);

        Label registeredTitle = new Label("Registered courses");
        registeredTitle.getStyleClass().add("section-title");
        VBox registeredBox = new VBox(10, registeredTitle, registeredTable, dropButton);
        VBox.setVgrow(registeredTable, Priority.ALWAYS);
        HBox.setHgrow(registeredBox, Priority.ALWAYS);

        HBox lists = new HBox(20, availableBox, registeredBox);
        VBox.setVgrow(lists, Priority.ALWAYS);

        getChildren().addAll(subtitle, selectors, infoCard, lists);

        // ----- load the first student -----
        if (studentUser) {
            try {
                String id = Session.current().studentId();
                ownStudent = id == null ? null : studentDao.findById(id);
            } catch (SQLException e) {
                showError("Could not load your record", e.getMessage());
            }
            reload();
        } else {
            loadStudents();
        }
    }

    // ---------- Tables ----------

    private void buildTables() {
        availableTable.getColumns().add(this.<Offer>column("Code", o -> o.course().getCode()));
        availableTable.getColumns().add(this.<Offer>column("Course Title", o -> o.course().getTitle()));
        availableTable.getColumns().add(this.<Offer>column("Credits", o -> String.valueOf(o.course().getCreditHours())));
        availableTable.getColumns().add(this.<Offer>column("Type", o -> o.trailed() ? "Trailed" : "Current"));
        availableTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        setWidths(availableTable, new double[][]{{70, 80}, {160, 260}, {70, 70}, {80, 80}});
        availableTable.setPlaceholder(new Label("No courses available for this student and semester."));

        registeredTable.getColumns().add(this.<Registration>column("Code", Registration::courseCode));
        registeredTable.getColumns().add(this.<Registration>column("Course Title", Registration::courseTitle));
        registeredTable.getColumns().add(this.<Registration>column("Credits", r -> String.valueOf(r.credits())));
        registeredTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        setWidths(registeredTable, new double[][]{{70, 80}, {160, 280}, {70, 70}});
        registeredTable.setPlaceholder(new Label("Nothing registered yet for this semester."));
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

    private VBox field(String label, Node control) {
        Label caption = new Label(label);
        caption.getStyleClass().add("form-label");
        return new VBox(4, caption, control);
    }

    // ---------- Loading ----------

    private String semesterLabel() {
        return yearBox.getValue() + " S" + semesterBox.getValue();
    }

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
        if (loading || yearBox.getValue() == null || semesterBox.getValue() == null) {
            return;
        }
        currentStudent = studentUser ? ownStudent : studentBox.getValue();

        if (currentStudent == null) {
            availableTable.getItems().clear();
            registeredTable.getItems().clear();
            studentInfo.setText(studentUser
                    ? "Your account is not linked to a student record yet. Please contact the administrator."
                    : "Choose a student to begin.");
            setStatus("", null);
            return;
        }

        try {
            String semester = semesterLabel();
            List<Offer> offers = service.offersFor(currentStudent, semesterBox.getValue(), semester);
            List<Registration> registered =
                    registrationDao.forStudentInSemester(currentStudent.getStudentId(), semester);
            availableTable.setItems(FXCollections.observableArrayList(offers));
            registeredTable.setItems(FXCollections.observableArrayList(registered));

            String award = currentStudent.getAwardType();
            int total = RegistrationService.totalCredits(registered);
            int min = RegistrationService.minCredits(award);
            int max = RegistrationService.maxCredits(award);

            studentInfo.setText(currentStudent.getName() + "   |   " + currentStudent.getProgram()
                    + "   |   Level " + currentStudent.getLevel()
                    + "   |   " + ProgrammeCatalog.awardLabel(award));

            String text = "Registered: " + total + " credit hours   (allowed: " + min + " to " + max + ")";
            if (total < min) {
                setStatus(text + "   Below the minimum of " + min + " credit hours.", false);
            } else {
                setStatus(text + "   Within the allowed range.", true);
            }
        } catch (SQLException e) {
            showError("Could not load the registration", e.getMessage());
        }
    }

    private void setStatus(String text, Boolean ok) {
        creditStatus.setText(text);
        creditStatus.getStyleClass().removeAll("status-ok", "status-warn");
        if (ok != null) {
            creditStatus.getStyleClass().add(ok ? "status-ok" : "status-warn");
        }
    }

    // ---------- Actions ----------

    private void registerSelected() {
        Offer offer = availableTable.getSelectionModel().getSelectedItem();
        if (offer == null || currentStudent == null) {
            return;
        }
        try {
            String problem = service.problemWith(currentStudent, offer.course(), semesterLabel(), offer.trailed());
            if (problem != null) {
                warn("Cannot register " + offer.course().getCode(), problem);
                return;
            }
            register(offer.course());
            reload();
        } catch (SQLException e) {
            showError("Could not register the course", e.getMessage());
        }
    }

    /** Registers every current-semester course; trailed courses are added one by one. */
    private void registerAll() {
        if (currentStudent == null) {
            return;
        }
        int added = 0;
        List<String> problems = new ArrayList<>();
        for (Offer offer : new ArrayList<>(availableTable.getItems())) {
            if (offer.trailed()) {
                continue;
            }
            try {
                String problem = service.problemWith(currentStudent, offer.course(), semesterLabel(), false);
                if (problem == null) {
                    register(offer.course());
                    added++;
                } else {
                    problems.add(problem);
                }
            } catch (SQLException e) {
                problems.add(offer.course().getCode() + ": " + e.getMessage());
            }
        }
        reload();

        if (!problems.isEmpty()) {
            warn("Registered " + added + " course(s). " + problems.size() + " could not be registered.",
                    String.join("\n", problems));
        } else if (added == 0) {
            warn("Nothing to register", "There are no current-semester courses left to register.");
        }
    }

    private void register(Course course) throws SQLException {
        registrationDao.add(currentStudent.getStudentId(), course.getCode(), semesterLabel());
        audit.log(Session.username(), "REGISTER_COURSE",
                currentStudent.getStudentId() + " " + course.getCode() + " " + semesterLabel());
    }

    private void dropSelected() {
        Registration selected = registeredTable.getSelectionModel().getSelectedItem();
        if (selected == null || currentStudent == null) {
            return;
        }
        if (selected.hasScores()) {
            warn("Cannot drop " + selected.courseCode(),
                    "This course already has scores or a result status, so it cannot be dropped.");
            return;
        }

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Drop Course");
        confirm.setHeaderText("Drop " + selected.courseCode() + " (" + selected.courseTitle() + ")?");
        confirm.setContentText("The course will be removed from this semester's registration.");
        applyStyle(confirm);

        Optional<ButtonType> choice = confirm.showAndWait();
        if (choice.isPresent() && choice.get() == ButtonType.OK) {
            try {
                registrationDao.remove(selected.id());
                audit.log(Session.username(), "DROP_COURSE",
                        currentStudent.getStudentId() + " " + selected.courseCode() + " " + selected.semester());
                reload();
            } catch (SQLException e) {
                showError("Could not drop the course", e.getMessage());
            }
        }
    }

    // ---------- Helpers ----------

    private void warn(String header, String message) {
        Alert alert = new Alert(Alert.AlertType.WARNING);
        alert.setTitle("Registration");
        alert.setHeaderText(header);
        alert.setContentText(message);
        applyStyle(alert);
        alert.showAndWait();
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