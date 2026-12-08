package rgs;

import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import rgs.db.DatabaseManager;
import rgs.ui.DashboardView;
import rgs.ui.PlaceholderView;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public class App extends Application {

    private final StackPane content = new StackPane();
    private final List<Button> navButtons = new ArrayList<>();

    @Override
    public void start(Stage stage) {
        DatabaseManager.initialize();

        BorderPane root = new BorderPane();
        root.setLeft(buildSidebar());
        root.setCenter(content);

        Scene scene = new Scene(root, 1100, 700);
        scene.getStylesheets().add(getClass().getResource("/styles.css").toExternalForm());

        stage.setTitle("Registration and Grading System");
        stage.setMinWidth(900);
        stage.setMinHeight(600);
        stage.setScene(scene);
        stage.show();

        navButtons.get(0).fire(); // open the Dashboard first
    }

    private VBox buildSidebar() {
        Label title = new Label("Registration &\nGrading System");
        title.getStyleClass().add("app-title");

        Label subtitle = new Label("University portal");
        subtitle.getStyleClass().add("app-subtitle");

        VBox header = new VBox(4, title, subtitle);
        header.setPadding(new Insets(10, 24, 24, 24));

        VBox sidebar = new VBox(2,
                header,
                navButton("Dashboard", DashboardView::new),
                navButton("Students", () -> new PlaceholderView("Students")),
                navButton("Courses", () -> new PlaceholderView("Courses")),
                navButton("Registration", () -> new PlaceholderView("Registration")),
                navButton("Grades", () -> new PlaceholderView("Grades")));
        sidebar.getStyleClass().add("sidebar");
        return sidebar;
    }

    private Button navButton(String text, Supplier<Node> view) {
        Button button = new Button(text);
        button.getStyleClass().add("nav-button");
        button.setMaxWidth(Double.MAX_VALUE);
        button.setOnAction(e -> select(button, view));
        navButtons.add(button);
        return button;
    }

    private void select(Button selected, Supplier<Node> view) {
        for (Button b : navButtons) {
            b.getStyleClass().remove("active");
        }
        selected.getStyleClass().add("active");
        content.getChildren().setAll(view.get());
    }
}