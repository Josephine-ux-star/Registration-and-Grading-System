package rgs.ui;

import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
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
import rgs.dao.StudentDao;
import rgs.model.ProgrammeCatalog;
import rgs.model.Student;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

public class StudentsView extends VBox {

    private final StudentDao dao = new StudentDao();
    private final TableView<Student> table = new TableView<>();
    private final TextField searchField = new TextField();
    private final Label countLabel = new Label();

    public StudentsView() {
        setSpacing(18);
        setPadding(new Insets(30));

        Label title = new Label("Students");
        title.getStyleClass().add("page-title");

        Label subtitle = new Label("Register and manage UMaT students");
        subtitle.getStyleClass().add("page-subtitle");

        searchField.setPromptText("Search by index number, name or programme");
        searchField.getStyleClass().add("search-field");
        searchField.textProperty().addListener((obs, oldText, newText) -> refresh());

        Button addButton = new Button("+ Add Student");
        addButton.getStyleClass().add("primary-button");
        addButton.setOnAction(e -> addStudent());

        Button editButton = new Button("Edit");
        editButton.getStyleClass().add("secondary-button");
        editButton.setOnAction(e -> editStudent());

        Button deleteButton = new Button("Delete");
        deleteButton.getStyleClass().add("danger-button");
        deleteButton.setOnAction(e -> deleteStudent());

        editButton.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
        deleteButton.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox toolbar = new HBox(10, searchField, spacer, editButton, deleteButton, addButton);
        toolbar.setAlignment(Pos.CENTER_LEFT);

        buildTable();
        VBox.setVgrow(table, Priority.ALWAYS);

        countLabel.getStyleClass().add("page-subtitle");

        getChildren().addAll(title, subtitle, toolbar, table, countLabel);
        refresh();
    }

    // ---------- Table ----------

    private void buildTable() {
        table.getColumns().add(column("Index Number", Student::getStudentId));
        table.getColumns().add(column("Name", Student::getName));
        table.getColumns().add(column("Programme", Student::getProgram));
        table.getColumns().add(column("Level", s -> String.valueOf(s.getLevel())));
        table.getColumns().add(column("Award", s -> ProgrammeCatalog.awardLabel(s.getAwardType())));
        table.getColumns().add(column("Email", s -> s.getEmail() == null ? "" : s.getEmail()));

        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPlaceholder(new Label("No students yet. Click \"+ Add Student\" to register one."));

        // double-click a row to edit it
        table.setRowFactory(tv -> {
            TableRow<Student> row = new TableRow<>();
            row.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !row.isEmpty()) {
                    editStudent();
                }
            });
            return row;
        });
    }

    private TableColumn<Student, String> column(String title, Function<Student, String> getter) {
        TableColumn<Student, String> col = new TableColumn<>(title);
        col.setCellValueFactory(cell -> new SimpleStringProperty(getter.apply(cell.getValue())));
        return col;
    }

    private void refresh() {
        try {
            String keyword = searchField.getText() == null ? "" : searchField.getText().trim();
            List<Student> students = keyword.isEmpty() ? dao.findAll() : dao.search(keyword);
            table.setItems(FXCollections.observableArrayList(students));
            countLabel.setText(students.size() + (students.size() == 1 ? " student" : " students"));
        } catch (SQLException e) {
            showError("Could not load students", e.getMessage());
        }
    }

    // ---------- Actions ----------

    private void addStudent() {
        showStudentDialog(null).ifPresent(student -> {
            try {
                dao.add(student);
                refresh();
            } catch (SQLException e) {
                showError("Could not save the student", e.getMessage());
            }
        });
    }

    private void editStudent() {
        Student selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }
        showStudentDialog(selected).ifPresent(student -> {
            try {
                dao.update(student);
                refresh();
            } catch (SQLException e) {
                showError("Could not update the student", e.getMessage());
            }
        });
    }

    private void deleteStudent() {
        Student selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) {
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
                refresh();
            } catch (SQLException e) {
                showError("Could not delete the student", e.getMessage());
            }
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

        TextField indexField = new TextField();
        indexField.setPromptText("Index number");
        TextField nameField = new TextField();
        nameField.setPromptText("Full name");

        ComboBox<String> facultyBox = new ComboBox<>(
                FXCollections.observableArrayList(ProgrammeCatalog.faculties()));
        facultyBox.setPromptText("Choose faculty or school");
        ComboBox<String> programmeBox = new ComboBox<>();
        programmeBox.setPromptText("Choose programme");
        ComboBox<Integer> levelBox = new ComboBox<>(FXCollections.observableArrayList(100, 200, 300, 400));
        levelBox.setPromptText("Choose level");

        TextField emailField = new TextField();
        emailField.setPromptText("Optional");
        Label awardLabel = new Label("-");
        Label errorLabel = new Label();
        errorLabel.setStyle("-fx-text-fill: #c8102e;");

        for (Region field : List.of(indexField, nameField, facultyBox, programmeBox, levelBox, emailField)) {
            field.setPrefWidth(340);
        }

        // choosing a faculty fills the programme list; choosing a programme sets the award
        facultyBox.valueProperty().addListener((obs, oldValue, faculty) -> {
            programmeBox.getItems().setAll(faculty == null ? List.of() : ProgrammeCatalog.programmesIn(faculty));
            programmeBox.setValue(null);
        });
        programmeBox.valueProperty().addListener((obs, oldValue, programme) ->
                awardLabel.setText(programme == null ? "-"
                        : ProgrammeCatalog.awardLabel(ProgrammeCatalog.awardTypeOf(programme))));

        if (editing) {
            indexField.setText(existing.getStudentId());
            indexField.setDisable(true);
            nameField.setText(existing.getName());
            String faculty = ProgrammeCatalog.facultyOf(existing.getProgram());
            if (faculty != null) {
                facultyBox.setValue(faculty);
                programmeBox.setValue(existing.getProgram());
            }
            levelBox.setValue(existing.getLevel());
            emailField.setText(existing.getEmail());
        }

        GridPane grid = new GridPane();
        grid.setHgap(14);
        grid.setVgap(12);
        grid.setPadding(new Insets(20, 20, 10, 20));
        grid.add(new Label("Index Number"), 0, 0);
        grid.add(indexField, 1, 0);
        grid.add(new Label("Full Name"), 0, 1);
        grid.add(nameField, 1, 1);
        grid.add(new Label("Faculty / School"), 0, 2);
        grid.add(facultyBox, 1, 2);
        grid.add(new Label("Programme"), 0, 3);
        grid.add(programmeBox, 1, 3);
        grid.add(new Label("Level"), 0, 4);
        grid.add(levelBox, 1, 4);
        grid.add(new Label("Award"), 0, 5);
        grid.add(awardLabel, 1, 5);
        grid.add(new Label("Email"), 0, 6);
        grid.add(emailField, 1, 6);
        grid.add(errorLabel, 0, 7, 2, 1);
        dialog.getDialogPane().setContent(grid);

        // check the form when Save is clicked; keep the dialog open if something is wrong
        okButton.addEventFilter(ActionEvent.ACTION, event -> {
            String id = indexField.getText().trim();
            String name = nameField.getText().trim();
            String email = emailField.getText().trim();
            String error = null;

            if (id.isEmpty()) {
                error = "Enter the index number.";
            } else if (name.isEmpty()) {
                error = "Enter the student's full name.";
            } else if (programmeBox.getValue() == null) {
                error = "Choose the faculty and the programme.";
            } else if (levelBox.getValue() == null) {
                error = "Choose the level.";
            } else if (!email.isEmpty() && !email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
                error = "Enter a valid email address, or leave it empty.";
            } else if (!editing) {
                try {
                    if (dao.findById(id) != null) {
                        error = "A student with that index number already exists.";
                    }
                } catch (SQLException e) {
                    error = "Could not check the index number: " + e.getMessage();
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
            String email = emailField.getText().trim();
            return new Student(
                    indexField.getText().trim(),
                    nameField.getText().trim(),
                    programme,
                    levelBox.getValue(),
                    email.isEmpty() ? null : email,
                    ProgrammeCatalog.awardTypeOf(programme));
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