package rgs.ui;

import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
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
import javafx.stage.FileChooser;
import rgs.dao.AuditDao;
import rgs.dao.StudentDao;
import rgs.model.ProgrammeCatalog;
import rgs.model.Student;
import rgs.service.IndexNumberGenerator;
import rgs.service.Session;
import rgs.service.StudentImporter;

import java.io.File;
import java.io.IOException;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

public class StudentsView extends VBox {

    private static final String CAMPUS_TARKWA = "Tarkwa";
    private static final String CAMPUS_ESSIKADO = "Essikado (SRID)";

    private final StudentDao dao = new StudentDao();
    private final AuditDao audit = new AuditDao();
    private final IndexNumberGenerator generator = new IndexNumberGenerator();

    private final TableView<Student> table = new TableView<>();
    private final TextField searchField = new TextField();
    private final Label countLabel = new Label();

    private final boolean admin = Session.isAdmin();
    private final boolean studentUser = Session.isStudent();

    public StudentsView() {
        setSpacing(18);
        setPadding(new Insets(30));

        Label title = new Label(studentUser ? "My Profile" : "Students");
        title.getStyleClass().add("page-title");

        String subtitleText;
        if (studentUser) {
            subtitleText = "Your registered details";
        } else if (admin) {
            subtitleText = "Register and manage UMaT students";
        } else {
            subtitleText = "Student directory. Index numbers are partly hidden to protect privacy.";
        }
        Label subtitle = new Label(subtitleText);
        subtitle.getStyleClass().add("page-subtitle");

        searchField.setPromptText("Search by index number, name or programme");
        searchField.getStyleClass().add("search-field");
        searchField.setPrefWidth(360);
        searchField.setMinWidth(160);
        searchField.textProperty().addListener((obs, oldText, newText) -> refresh());
        if (studentUser) {
            searchField.setVisible(false);
            searchField.setManaged(false);
        }

        Button addButton = new Button("+ Add Student");
        addButton.getStyleClass().add("primary-button");
        addButton.setOnAction(e -> addStudent());

        Button importButton = new Button("Import CSV");
        importButton.getStyleClass().add("secondary-button");
        importButton.setOnAction(e -> importStudents());

        Button editButton = new Button("Edit");
        editButton.getStyleClass().add("secondary-button");
        editButton.setOnAction(e -> editStudent());

        Button deleteButton = new Button("Delete");
        deleteButton.getStyleClass().add("danger-button");
        deleteButton.setOnAction(e -> deleteStudent());

        // buttons never shrink, so their text is never cut off
        for (Button button : new Button[]{addButton, importButton, editButton, deleteButton}) {
            button.setMinWidth(Region.USE_PREF_SIZE);
        }

        editButton.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
        deleteButton.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox toolbar = new HBox(10, searchField, spacer);
        toolbar.setAlignment(Pos.CENTER_LEFT);
        if (admin) { // only the administrator can change student records
            toolbar.getChildren().addAll(editButton, deleteButton, importButton, addButton);
        }

        buildTable();
        VBox.setVgrow(table, Priority.ALWAYS);

        countLabel.getStyleClass().add("page-subtitle");

        getChildren().addAll(title, subtitle, toolbar, table, countLabel);
        refresh();
    }

    // ---------- Table ----------

    private void buildTable() {
        table.getColumns().add(column("Index Number", this::displayIndex));
        table.getColumns().add(column("Name", Student::getName));
        table.getColumns().add(column("Programme", Student::getProgram));
        table.getColumns().add(column("Level", s -> String.valueOf(s.getLevel())));
        table.getColumns().add(column("Award", s -> ProgrammeCatalog.awardLabel(s.getAwardType())));
        if (admin || studentUser) { // email is personal: lecturers do not see it here
            table.getColumns().add(column("Email", s -> s.getEmail() == null ? "" : s.getEmail()));
        }

        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        if (studentUser) {
            table.setPlaceholder(new Label("Your account is not linked to a student record yet. "
                    + "Please contact the administrator."));
        } else if (admin) {
            table.setPlaceholder(new Label("No students yet. Click \"+ Add Student\" or \"Import CSV\"."));
        } else {
            table.setPlaceholder(new Label("No students have been registered yet."));
        }

        // double-click a row to edit it (administrator only)
        table.setRowFactory(tv -> {
            TableRow<Student> row = new TableRow<>();
            row.setOnMouseClicked(e -> {
                if (admin && e.getClickCount() == 2 && !row.isEmpty()) {
                    editStudent();
                }
            });
            return row;
        });
    }

    /** The administrator and the student themselves see the full number; everyone else sees it masked. */
    private String displayIndex(Student s) {
        if (admin || studentUser) {
            return s.getStudentId();
        }
        return IndexNumberGenerator.mask(s.getStudentId());
    }

    private TableColumn<Student, String> column(String title, Function<Student, String> getter) {
        TableColumn<Student, String> col = new TableColumn<>(title);
        col.setCellValueFactory(cell -> new SimpleStringProperty(getter.apply(cell.getValue())));
        return col;
    }

    private void refresh() {
        try {
            List<Student> students;
            if (studentUser) {
                String ownId = Session.current().studentId();
                Student own = ownId == null ? null : dao.findById(ownId);
                students = own == null ? List.of() : List.of(own);
            } else {
                String keyword = searchField.getText() == null ? "" : searchField.getText().trim();
                students = keyword.isEmpty() ? dao.findAll() : dao.search(keyword);
            }
            table.setItems(FXCollections.observableArrayList(students));
            countLabel.setText(students.size() + (students.size() == 1 ? " student" : " students"));
        } catch (SQLException e) {
            showError("Could not load students", e.getMessage());
        }
    }

    // ---------- Actions (administrator only) ----------

    private void addStudent() {
        showStudentDialog(null).ifPresent(student -> {
            try {
                dao.add(student);
                audit.log(Session.username(), "ADD_STUDENT", student.getStudentId() + " " + student.getName());
                refresh();
            } catch (SQLException e) {
                showError("Could not save the student", e.getMessage());
            }
        });
    }

    private void editStudent() {
        Student selected = table.getSelectionModel().getSelectedItem();
        if (!admin || selected == null) {
            return;
        }
        showStudentDialog(selected).ifPresent(student -> {
            try {
                String oldId = selected.getStudentId();
                if (!student.getStudentId().equals(oldId)) {
                    dao.changeId(oldId, student.getStudentId());
                    audit.log(Session.username(), "CHANGE_INDEX", oldId + " -> " + student.getStudentId());
                }
                dao.update(student);
                audit.log(Session.username(), "EDIT_STUDENT", student.getStudentId() + " " + student.getName());
                refresh();
            } catch (SQLException e) {
                showError("Could not update the student", e.getMessage());
            }
        });
    }

    private void deleteStudent() {
        Student selected = table.getSelectionModel().getSelectedItem();
        if (!admin || selected == null) {
            return;
        }
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Delete Student");
        confirm.setHeaderText("Delete " + selected.getName() + "?");
        confirm.setContentText("This also removes this student's course registrations and results. "
                + "It cannot be undone.");
        applyStyle(confirm);

        Optional<ButtonType> choice = confirm.showAndWait();
        if (choice.isPresent() && choice.get() == ButtonType.OK) {
            try {
                dao.delete(selected.getStudentId());
                audit.log(Session.username(), "DELETE_STUDENT",
                        selected.getStudentId() + " " + selected.getName());
                refresh();
            } catch (SQLException e) {
                showError("Could not delete the student", e.getMessage());
            }
        }
    }

    private void importStudents() {
        if (!admin) {
            return;
        }
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Choose a CSV file of students");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV files (*.csv)", "*.csv"));
        File file = chooser.showOpenDialog(getScene().getWindow());
        if (file == null) {
            return;
        }

        try {
            StudentImporter.Result result = new StudentImporter().importFile(file);
            audit.log(Session.username(), "IMPORT_STUDENTS",
                    result.imported() + " students from " + file.getName());
            refresh();

            boolean clean = result.problems().isEmpty();
            Alert alert = new Alert(clean ? Alert.AlertType.INFORMATION : Alert.AlertType.WARNING);
            alert.setTitle("Import finished");
            alert.setHeaderText(result.imported() + " student(s) imported"
                    + (clean ? "" : ", " + result.problems().size() + " row(s) skipped"));
            StringBuilder details = new StringBuilder();
            int shown = 0;
            for (String problem : result.problems()) {
                if (shown++ == 12) {
                    details.append("... and ").append(result.problems().size() - 12).append(" more");
                    break;
                }
                details.append(problem).append('\n');
            }
            alert.setContentText(details.toString());
            applyStyle(alert);
            alert.showAndWait();
        } catch (IOException e) {
            showError("Could not read the file", e.getMessage());
        }
    }

    // ---------- Add / Edit dialog ----------

    private Optional<Student> showStudentDialog(Student existing) {
        boolean editing = existing != null;

        Dialog<Student> dialog = new Dialog<>();
        dialog.setTitle(editing ? "Edit Student" : "Add Student");
        dialog.setHeaderText(editing ? "Update the details of " + existing.getName()
                : "Register a new UMaT student");
        applyStyle(dialog);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        Button okButton = (Button) dialog.getDialogPane().lookupButton(ButtonType.OK);
        okButton.setText("Save");

        TextField nameField = new TextField();
        nameField.setPromptText("Full name");

        ComboBox<String> facultyBox = new ComboBox<>(
                FXCollections.observableArrayList(ProgrammeCatalog.faculties()));
        facultyBox.setPromptText("Choose faculty or school");
        ComboBox<String> campusBox = new ComboBox<>(
                FXCollections.observableArrayList(CAMPUS_TARKWA, CAMPUS_ESSIKADO));
        campusBox.setValue(CAMPUS_TARKWA);
        ComboBox<String> programmeBox = new ComboBox<>();
        programmeBox.setPromptText("Choose programme");
        ComboBox<Integer> levelBox = new ComboBox<>(FXCollections.observableArrayList(100, 200, 300, 400));
        levelBox.setPromptText("Choose level");

        Label awardLabel = new Label("-");
        TextField indexField = new TextField();
        indexField.setDisable(true);
        CheckBox manualBox = new CheckBox("Enter the index number myself");
        CheckBox changeBox = new CheckBox("Change the index number");
        TextField emailField = new TextField();
        emailField.setPromptText("Optional");
        Label errorLabel = new Label();
        errorLabel.setStyle("-fx-text-fill: #c8102e;");

        for (Region field : new Region[]{nameField, facultyBox, campusBox, programmeBox, levelBox,
                indexField, emailField}) {
            field.setPrefWidth(340);
        }

        // suggests an index number in the UMaT format whenever the choices change
        Runnable updateIndex = () -> {
            if (manualBox.isSelected() || (editing && !changeBox.isSelected())) {
                return;
            }
            String programme = programmeBox.getValue();
            Integer level = levelBox.getValue();
            if (programme == null || level == null) {
                indexField.clear();
                indexField.setPromptText("Generated after you choose the programme and level");
                return;
            }
            try {
                boolean essikado = CAMPUS_ESSIKADO.equals(campusBox.getValue());
                indexField.setText(generator.next(programme, level, essikado));
            } catch (SQLException e) {
                indexField.clear();
            }
        };

        facultyBox.valueProperty().addListener((obs, oldValue, faculty) -> {
            programmeBox.getItems().setAll(faculty == null ? List.of() : ProgrammeCatalog.programmesIn(faculty));
            programmeBox.setValue(null);
            boolean railways = IndexNumberGenerator.SRID.equals(faculty);
            if (railways) {
                campusBox.setValue(CAMPUS_ESSIKADO); // this school is only at Essikado
            }
            campusBox.setDisable(railways || (editing && !changeBox.isSelected()));
        });
        campusBox.valueProperty().addListener((obs, oldValue, campus) -> updateIndex.run());
        programmeBox.valueProperty().addListener((obs, oldValue, programme) -> {
            awardLabel.setText(programme == null ? "-"
                    : ProgrammeCatalog.awardLabel(ProgrammeCatalog.awardTypeOf(programme)));
            updateIndex.run();
        });
        levelBox.valueProperty().addListener((obs, oldValue, level) -> updateIndex.run());

        manualBox.selectedProperty().addListener((obs, wasManual, manual) -> {
            indexField.setDisable(!manual);
            if (manual) {
                indexField.clear();
                indexField.setPromptText("e.g. SRI.41.008.001.26");
                indexField.requestFocus();
            } else {
                updateIndex.run();
            }
        });

        // editing: the number can be changed on purpose (to fix an old or wrong number)
        changeBox.selectedProperty().addListener((obs, wasChange, change) -> {
            indexField.setDisable(!change);
            boolean railways = IndexNumberGenerator.SRID.equals(facultyBox.getValue());
            campusBox.setDisable(!change || railways);
            if (change) {
                updateIndex.run(); // suggests a new number; the administrator can type the real one instead
                indexField.requestFocus();
                indexField.selectAll();
            } else {
                indexField.setText(existing.getStudentId());
            }
        });

        if (editing) {
            indexField.setText(existing.getStudentId());
            nameField.setText(existing.getName());
            String faculty = ProgrammeCatalog.facultyOf(existing.getProgram());
            if (faculty != null) {
                facultyBox.setValue(faculty);
                programmeBox.setValue(existing.getProgram());
            }
            boolean railways = IndexNumberGenerator.SRID.equals(faculty);
            boolean essikado = existing.getStudentId().startsWith("SRI.") || railways;
            campusBox.setValue(essikado ? CAMPUS_ESSIKADO : CAMPUS_TARKWA);
            campusBox.setDisable(true);
            levelBox.setValue(existing.getLevel());
            emailField.setText(existing.getEmail());
        } else {
            indexField.setPromptText("Generated after you choose the programme and level");
        }

        GridPane grid = new GridPane();
        grid.setHgap(14);
        grid.setVgap(12);
        grid.setPadding(new Insets(20, 20, 10, 20));
        int r = 0;
        grid.add(new Label("Full Name"), 0, r);
        grid.add(nameField, 1, r++);
        grid.add(new Label("Faculty / School"), 0, r);
        grid.add(facultyBox, 1, r++);
        grid.add(new Label("Campus"), 0, r);
        grid.add(campusBox, 1, r++);
        grid.add(new Label("Programme"), 0, r);
        grid.add(programmeBox, 1, r++);
        grid.add(new Label("Level"), 0, r);
        grid.add(levelBox, 1, r++);
        grid.add(new Label("Award"), 0, r);
        grid.add(awardLabel, 1, r++);
        grid.add(new Label("Index Number"), 0, r);
        grid.add(indexField, 1, r++);
        grid.add(editing ? changeBox : manualBox, 1, r++);
        grid.add(new Label("Email"), 0, r);
        grid.add(emailField, 1, r++);
        grid.add(errorLabel, 0, r, 2, 1);
        dialog.getDialogPane().setContent(grid);

        // check the form when Save is clicked; keep the dialog open if something is wrong
        okButton.addEventFilter(ActionEvent.ACTION, event -> {
            String name = nameField.getText().trim();
            String email = emailField.getText().trim();
            String error = null;

            boolean typedIndex = editing ? changeBox.isSelected() : manualBox.isSelected();

            if (name.isEmpty()) {
                error = "Enter the student's full name.";
            } else if (programmeBox.getValue() == null) {
                error = "Choose the faculty and the programme.";
            } else if (levelBox.getValue() == null) {
                error = "Choose the level.";
            } else if (!email.isEmpty() && !email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
                error = "Enter a valid email address, or leave it empty.";
            } else if (typedIndex) {
                String id = indexField.getText().trim().toUpperCase();
                if (!IndexNumberGenerator.FORMAT.matcher(id).matches()) {
                    error = "The index number must look like SRI.41.008.001.26";
                } else if (!editing || !id.equals(existing.getStudentId())) {
                    try {
                        if (dao.findById(id) != null) {
                            error = "A student with that index number already exists.";
                        }
                    } catch (SQLException e) {
                        error = "Could not check the index number: " + e.getMessage();
                    }
                }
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
            String programme = programmeBox.getValue();
            int level = levelBox.getValue();
            String email = emailField.getText().trim();

            String id;
            if (editing) {
                id = changeBox.isSelected() ? indexField.getText().trim().toUpperCase()
                        : existing.getStudentId();
            } else if (manualBox.isSelected()) {
                id = indexField.getText().trim().toUpperCase();
            } else {
                try {
                    boolean essikado = CAMPUS_ESSIKADO.equals(campusBox.getValue());
                    id = generator.next(programme, level, essikado);
                } catch (SQLException e) {
                    return null;
                }
            }
            return new Student(id, nameField.getText().trim(), programme, level,
                    email.isEmpty() ? null : email, ProgrammeCatalog.awardTypeOf(programme));
        });

        return dialog.showAndWait();
    }

    // ---------- Helpers ----------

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