package rgs.ui;

import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import rgs.dao.StatsDao;

import java.sql.SQLException;

public class DashboardView extends VBox {

    private final StatsDao stats = new StatsDao();

    public DashboardView() {
        setSpacing(24);
        setPadding(new Insets(30));

        Label title = new Label("Dashboard");
        title.getStyleClass().add("page-title");

        Label subtitle = new Label("Overview of the registration and grading system");
        subtitle.getStyleClass().add("page-subtitle");

        HBox cards = new HBox(20,
                statCard("Students", "students"),
                statCard("Courses", "courses"),
                statCard("Enrollments", "enrollments"));

        getChildren().addAll(title, subtitle, cards);
    }

    private VBox statCard(String label, String table) {
        int total = 0;
        try {
            total = stats.count(table);
        } catch (SQLException e) {
            e.printStackTrace();
        }

        Label number = new Label(String.valueOf(total));
        number.getStyleClass().add("card-number");

        Label text = new Label(label);
        text.getStyleClass().add("card-label");

        VBox card = new VBox(6, number, text);
        card.getStyleClass().add("card");
        card.setPrefWidth(220);
        return card;
    }
}