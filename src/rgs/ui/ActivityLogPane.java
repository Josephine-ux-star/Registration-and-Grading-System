package rgs.ui;

import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import rgs.dao.AuditDao;
import rgs.dao.AuditDao.Entry;

import java.sql.SQLException;
import java.util.List;
import java.util.function.Function;

/** The administrator's view of everything that happened: sign-ins, changes to students, courses and marks. */
public class ActivityLogPane extends VBox {

    private final AuditDao audit = new AuditDao();
    private final TableView<Entry> table = new TableView<>();
    private final Label countLabel = new Label();

    public ActivityLogPane() {
        setSpacing(14);
        setPadding(new Insets(20, 0, 0, 0));

        Label note = new Label("The 300 most recent actions. Mark changes show the old and the new values.");
        note.getStyleClass().add("page-subtitle");

        Button refreshButton = new Button("Refresh");
        refreshButton.getStyleClass().add("secondary-button");
        refreshButton.setOnAction(e -> refresh());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox top = new HBox(10, note, spacer, refreshButton);
        top.setAlignment(Pos.CENTER_LEFT);

        table.getColumns().add(column("Time (GMT)", Entry::timestamp));
        table.getColumns().add(column("User", Entry::username));
        table.getColumns().add(column("Action", e -> readable(e.action())));
        table.getColumns().add(column("Details", e -> e.details() == null ? "" : e.details()));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        double[][] widths = {{140, 160}, {90, 120}, {140, 170}, {300, 600}};
        for (int i = 0; i < widths.length; i++) {
            table.getColumns().get(i).setMinWidth(widths[i][0]);
            table.getColumns().get(i).setPrefWidth(widths[i][1]);
        }
        table.setPlaceholder(new Label("Nothing has been recorded yet."));
        VBox.setVgrow(table, Priority.ALWAYS);

        countLabel.getStyleClass().add("page-subtitle");

        getChildren().addAll(top, table, countLabel);
        refresh();
    }

    private TableColumn<Entry, String> column(String title, Function<Entry, String> getter) {
        TableColumn<Entry, String> col = new TableColumn<>(title);
        col.setCellValueFactory(cell -> new SimpleStringProperty(getter.apply(cell.getValue())));
        return col;
    }

    /** ENTER_MARKS becomes "Enter marks". */
    private static String readable(String action) {
        String text = action.toLowerCase().replace('_', ' ');
        return text.isEmpty() ? text : Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    private void refresh() {
        try {
            List<Entry> entries = audit.recent(300);
            table.setItems(FXCollections.observableArrayList(entries));
            countLabel.setText(entries.size() + " entries");
        } catch (SQLException e) {
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle("Error");
            alert.setHeaderText("Could not load the activity log");
            alert.setContentText(e.getMessage());
            alert.showAndWait();
        }
    }
}