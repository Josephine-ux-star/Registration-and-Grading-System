package rgs.ui;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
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
import javafx.scene.control.ListView;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.CheckBoxListCell;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import rgs.dao.AuditDao;
import rgs.dao.CourseDao;
import rgs.model.Course;
import rgs.model.ProgrammeCatalog;
import rgs.service.Session;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

public class CoursesView extends VBox {

    private static final String ALL_PROGRAMMES = "All programmes";

    private final CourseDao dao = new CourseDao();
    private final AuditDao audit = new AuditDao();
    private final TableView<Course> table = new TableView<>();
    private final TextField searchField = new TextField();
    private final Label countLabel = new Label();
    private final boolean admin = Session.isAdmin();

    private Map<String, List<String>> prerequisites = new HashMap<>();
    private List<String> chosenPrerequisites = new ArrayList<>();

    /** One row of the prerequisite checklist. */
    private static class Choice {
        private final String code;
        private final String label;
        private final BooleanProperty selected = new SimpleBooleanProperty(false);

        Choice(String code, String label) {
            this.code = code;
            this.label = label;
        }

        BooleanProperty selectedProperty() {
            return selected;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public CoursesView() {
        setSpacing(18);
        setPadding(new Insets(30));

        Label title = new Label("Courses");
        title.getStyleClass().add("page-title");

        Label subtitle = new Label(admin
                ? "Create and manage the courses offered each semester"
                : "Courses offered at UMaT. Only the administrator can change them.");
        subtitle.getStyleClass().add("page-subtitle");

        searchField.setPromptText("Search by course code or title");
        searchField.getStyleClass().add("search-field");
        searchField.setPrefWidth(360);
        searchField.setMinWidth(160);
        searchField.textProperty().addListener((obs, oldText, newText) -> refresh());

        Button addButton = new Button("+ Add Course");
        addButton.getStyleClass().add("primary-button");
        addButton.setOnAction(e -> addCourse());

        Button editButton = new Button("Edit");
        editButton.getStyleClass().add("secondary-button");
        editButton.setOnAction(e -> editCourse());

        Button deleteButton = new Button("Delete");
        deleteButton.getStyleClass().add("danger-button");
        deleteButton.setOnAction(e -> deleteCourse());

        for (Button button : new Button[]{addButton, editButton, deleteButton}) {
            button.setMinWidth(Region.USE_PREF_SIZE);
        }
        editButton.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
        deleteButton.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox toolbar = new HBox(10, searchField, spacer);
        toolbar.setAlignment(Pos.CENTER_LEFT);
        if (admin) {
            toolbar.getChildren().addAll(editButton, deleteButton, addButton);
        }

        buildTable();
        VBox.setVgrow(table, Priority.ALWAYS);

        countLabel.getStyleClass().add("page-subtitle");

        getChildren().addAll(title, subtitle, toolbar, table, countLabel);
        refresh();
    }

    // ---------- Table ----------

    private void buildTable() {
        table.getColumns().add(column("Code", Course::getCode));
        table.getColumns().add(column("Course Title", Course::getTitle));
        table.getColumns().add(column("Credits", c -> String.valueOf(c.getCreditHours())));
        table.getColumns().add(column("Level", c -> String.valueOf(c.getLevel())));
        table.getColumns().add(column("Semester", c -> String.valueOf(c.getSemester())));
        table.getColumns().add(column("Capacity", c -> String.valueOf(c.getCapacity())));
        table.getColumns().add(column("Prerequisites", c -> {
            List<String> list = prerequisites.get(c.getCode());
            return list == null || list.isEmpty() ? "-" : String.join(", ", list);
        }));
        table.getColumns().add(column("Programme",
                c -> c.getProgramme() == null ? ALL_PROGRAMMES : c.getProgramme()));

        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        // widths for each column in order: {minimum, preferred}
        double[][] widths = {{80, 90}, {200, 300}, {80, 80}, {70, 70}, {95, 95}, {90, 90},
                {120, 150}, {150, 230}};
        for (int i = 0; i < widths.length; i++) {
            table.getColumns().get(i).setMinWidth(widths[i][0]);
            table.getColumns().get(i).setPrefWidth(widths[i][1]);
        }

        table.setPlaceholder(new Label(admin
                ? "No courses yet. Click \"+ Add Course\" to create one."
                : "No courses have been created yet."));

        table.setRowFactory(tv -> {
            TableRow<Course> row = new TableRow<>();
            row.setOnMouseClicked(e -> {
                if (admin && e.getClickCount() == 2 && !row.isEmpty()) {
                    editCourse();
                }
            });
            return row;
        });
    }

    private TableColumn<Course, String> column(String title, Function<Course, String> getter) {
        TableColumn<Course, String> col = new TableColumn<>(title);
        col.setCellValueFactory(cell -> new SimpleStringProperty(getter.apply(cell.getValue())));
        return col;
    }

    private void refresh() {
        try {
            String keyword = searchField.getText() == null ? "" : searchField.getText().trim();
            prerequisites = dao.allPrerequisites();
            List<Course> courses = keyword.isEmpty() ? dao.findAll() : dao.search(keyword);
            table.setItems(FXCollections.observableArrayList(courses));
            countLabel.setText(courses.size() + (courses.size() == 1 ? " course" : " courses"));
        } catch (SQLException e) {
            showError("Could not load courses", e.getMessage());
        }
    }

    // ---------- Actions (administrator only) ----------

    private void addCourse() {
        showCourseDialog(null).ifPresent(course -> {
            try {
                dao.add(course);
                dao.setPrerequisites(course.getCode(), chosenPrerequisites);
                audit.log(Session.username(), "ADD_COURSE", course.getCode() + " " + course.getTitle());
                refresh();
            } catch (SQLException e) {
                showError("Could not save the course", e.getMessage());
            }
        });
    }

    private void editCourse() {
        Course selected = table.getSelectionModel().getSelectedItem();
        if (!admin || selected == null) {
            return;
        }
        showCourseDialog(selected).ifPresent(course -> {
            try {
                dao.update(course);
                dao.setPrerequisites(course.getCode(), chosenPrerequisites);
                audit.log(Session.username(), "EDIT_COURSE", course.getCode() + " " + course.getTitle());
                refresh();
            } catch (SQLException e) {
                showError("Could not update the course", e.getMessage());
            }
        });
    }

    private void deleteCourse() {
        Course selected = table.getSelectionModel().getSelectedItem();
        if (!admin || selected == null) {
            return;
        }
        int registrations;
        try {
            registrations = dao.registrationCount(selected.getCode());
        } catch (SQLException e) {
            showError("Could not check the course", e.getMessage());
            return;
        }

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Delete Course");
        confirm.setHeaderText("Delete " + selected.getCode() + " (" + selected.getTitle() + ")?");
        confirm.setContentText(registrations > 0
                ? "This course has " + registrations + " registration record(s). Deleting it also removes "
                + "them, with their scores. It cannot be undone."
                : "This cannot be undone.");
        applyStyle(confirm);

        Optional<ButtonType> choice = confirm.showAndWait();
        if (choice.isPresent() && choice.get() == ButtonType.OK) {
            try {
                dao.delete(selected.getCode());
                audit.log(Session.username(), "DELETE_COURSE", selected.getCode() + " " + selected.getTitle());
                refresh();
            } catch (SQLException e) {
                showError("Could not delete the course", e.getMessage());
            }
        }
    }

    // ---------- Add / Edit dialog ----------

    private Optional<Course> showCourseDialog(Course existing) {
        boolean editing = existing != null;

        List<Course> allCourses;
        List<String> currentPrerequisites;
        try {
            allCourses = dao.findAll();
            currentPrerequisites = editing ? dao.prerequisitesOf(existing.getCode()) : List.of();
        } catch (SQLException e) {
            showError("Could not open the form", e.getMessage());
            return Optional.empty();
        }

        Dialog<Course> dialog = new Dialog<>();
        dialog.setTitle(editing ? "Edit Course" : "Add Course");
        dialog.setHeaderText(editing ? "Update " + existing.getCode() : "Create a new course");
        applyStyle(dialog);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        Button okButton = (Button) dialog.getDialogPane().lookupButton(ButtonType.OK);
        okButton.setText("Save");

        TextField codeField = new TextField();
        codeField.setPromptText("e.g. CE 251");
        TextField titleField = new TextField();
        titleField.setPromptText("Course title");
        ComboBox<Integer> creditsBox = new ComboBox<>(FXCollections.observableArrayList(1, 2, 3, 4, 5, 6));
        creditsBox.setPromptText("Choose credit hours");
        ComboBox<Integer> levelBox = new ComboBox<>(FXCollections.observableArrayList(100, 200, 300, 400));
        levelBox.setPromptText("Choose level");
        ComboBox<Integer> semesterBox = new ComboBox<>(FXCollections.observableArrayList(1, 2));
        semesterBox.setPromptText("Choose semester");
        TextField capacityField = new TextField("100");
        capacityField.setPromptText("Number of seats");

        List<String> programmeChoices = new ArrayList<>();
        programmeChoices.add(ALL_PROGRAMMES);
        programmeChoices.addAll(allProgrammes());
        ComboBox<String> programmeBox = new ComboBox<>(FXCollections.observableArrayList(programmeChoices));
        programmeBox.setValue(ALL_PROGRAMMES);

        ListView<Choice> prerequisiteList = new ListView<>();
        prerequisiteList.setPrefHeight(120);
        prerequisiteList.setPlaceholder(new Label("No other courses yet"));
        prerequisiteList.setCellFactory(CheckBoxListCell.forListView(Choice::selectedProperty));
        for (Course c : allCourses) {
            if (editing && c.getCode().equals(existing.getCode())) {
                continue; // a course cannot be its own prerequisite
            }
            Choice choice = new Choice(c.getCode(), c.getCode() + "   " + c.getTitle());
            choice.selectedProperty().set(currentPrerequisites.contains(c.getCode()));
            prerequisiteList.getItems().add(choice);
        }

        Label errorLabel = new Label();
        errorLabel.setStyle("-fx-text-fill: #c8102e;");
        errorLabel.setWrapText(true);

        for (Region field : new Region[]{codeField, titleField, creditsBox, levelBox, semesterBox,
                capacityField, programmeBox, prerequisiteList}) {
            field.setPrefWidth(380);
        }

        if (editing) {
            codeField.setText(existing.getCode());
            codeField.setDisable(true);
            titleField.setText(existing.getTitle());
            creditsBox.setValue(existing.getCreditHours());
            levelBox.setValue(existing.getLevel());
            semesterBox.setValue(existing.getSemester());
            capacityField.setText(String.valueOf(existing.getCapacity()));
            programmeBox.setValue(existing.getProgramme() == null ? ALL_PROGRAMMES : existing.getProgramme());
        }

        GridPane grid = new GridPane();
        grid.setHgap(14);
        grid.setVgap(12);
        grid.setPadding(new Insets(20, 20, 10, 20));
        int r = 0;
        grid.add(new Label("Course Code"), 0, r);
        grid.add(codeField, 1, r++);
        grid.add(new Label("Course Title"), 0, r);
        grid.add(titleField, 1, r++);
        grid.add(new Label("Programme"), 0, r);
        grid.add(programmeBox, 1, r++);
        grid.add(new Label("Credit Hours"), 0, r);
        grid.add(creditsBox, 1, r++);
        grid.add(new Label("Level"), 0, r);
        grid.add(levelBox, 1, r++);
        grid.add(new Label("Semester"), 0, r);
        grid.add(semesterBox, 1, r++);
        grid.add(new Label("Capacity"), 0, r);
        grid.add(capacityField, 1, r++);
        grid.add(new Label("Prerequisites"), 0, r);
        grid.add(prerequisiteList, 1, r++);
        grid.add(errorLabel, 0, r, 2, 1);
        dialog.getDialogPane().setContent(grid);

        // check the form when Save is clicked; keep the dialog open if something is wrong
        okButton.addEventFilter(ActionEvent.ACTION, event -> {
            String error = null;
            String code = editing ? existing.getCode() : normaliseCode(codeField.getText());
            Integer capacity = parsePositive(capacityField.getText());

            if (code == null) {
                error = "The course code must look like CE 251 (letters, then 3 digits).";
            } else if (titleField.getText().trim().isEmpty()) {
                error = "Enter the course title.";
            } else if (creditsBox.getValue() == null) {
                error = "Choose the credit hours.";
            } else if (levelBox.getValue() == null) {
                error = "Choose the level.";
            } else if (semesterBox.getValue() == null) {
                error = "Choose the semester.";
            } else if (capacity == null || capacity > 2000) {
                error = "The capacity must be a whole number from 1 to 2000.";
            } else {
                try {
                    if (!editing && dao.findByCode(code) != null) {
                        error = "A course with that code already exists.";
                    } else {
                        for (Choice choice : prerequisiteList.getItems()) {
                            if (choice.selected.get() && dao.prerequisitesOf(choice.code).contains(code)) {
                                error = choice.code + " already requires " + code
                                        + ", so it cannot also be its prerequisite.";
                                break;
                            }
                        }
                    }
                } catch (SQLException e) {
                    error = "Database problem: " + e.getMessage();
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
            chosenPrerequisites = new ArrayList<>();
            for (Choice choice : prerequisiteList.getItems()) {
                if (choice.selected.get()) {
                    chosenPrerequisites.add(choice.code);
                }
            }
            String code = editing ? existing.getCode() : normaliseCode(codeField.getText());
            String programme = ALL_PROGRAMMES.equals(programmeBox.getValue()) ? null : programmeBox.getValue();
            return new Course(code, titleField.getText().trim(), creditsBox.getValue(),
                    Integer.parseInt(capacityField.getText().trim()), levelBox.getValue(),
                    semesterBox.getValue(), programme);
        });

        return dialog.showAndWait();
    }

    // ---------- Helpers ----------

    /** Every programme once, even if it is listed under more than one faculty. */
    private static List<String> allProgrammes() {
        Set<String> programmes = new LinkedHashSet<>();
        for (String faculty : ProgrammeCatalog.faculties()) {
            programmes.addAll(ProgrammeCatalog.programmesIn(faculty));
        }
        return new ArrayList<>(programmes);
    }

    /** "ce251" or "ce 251" becomes "CE 251"; returns null if it is not a valid code. */
    private static String normaliseCode(String raw) {
        String compact = raw == null ? "" : raw.trim().toUpperCase().replaceAll("\\s+", "");
        if (compact.matches("^[A-Z]{2,4}\\d{3}$")) {
            int split = compact.length() - 3;
            return compact.substring(0, split) + " " + compact.substring(split);
        }
        return null;
    }

    private static Integer parsePositive(String text) {
        try {
            int value = Integer.parseInt(text.trim());
            return value > 0 ? value : null;
        } catch (NumberFormatException e) {
            return null;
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