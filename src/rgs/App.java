package rgs;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

public class App extends Application {

    @Override
    public void start(Stage stage) {
        Label title = new Label("Registration and Grading System");
        Scene scene = new Scene(new StackPane(title), 900, 600);

        stage.setTitle("Registration and Grading System");
        stage.setScene(scene);
        stage.show();
    }
}