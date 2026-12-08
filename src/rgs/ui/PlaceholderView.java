package rgs.ui;

import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

public class PlaceholderView extends VBox {

    public PlaceholderView(String pageName) {
        setSpacing(12);
        setPadding(new Insets(30));

        Label title = new Label(pageName);
        title.getStyleClass().add("page-title");

        Label note = new Label("This page is coming in the next steps.");
        note.getStyleClass().add("page-subtitle");

        getChildren().addAll(title, note);
    }
}