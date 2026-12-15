package rgs.ui;

import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import rgs.service.Session;

public class ResultsView extends VBox {

    public ResultsView() {
        setSpacing(8);
        setPadding(new Insets(30));

        Label title = new Label("Results & CWA");
        title.getStyleClass().add("page-title");

        String subtitleText;
        if (Session.isStudent()) {
            subtitleText = "Your results, your Cumulative Weighted Average and a grade predictor";
        } else if (Session.isAdmin()) {
            subtitleText = "Enter marks, check any student's CWA, and review every change";
        } else {
            subtitleText = "Enter the marks of the courses you teach";
        }
        Label subtitle = new Label(subtitleText);
        subtitle.getStyleClass().add("page-subtitle");

        TabPane tabs = new TabPane();
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        if (Session.isAdmin() || Session.isLecturer()) {
            tabs.getTabs().add(new Tab("Enter Marks", new MarksEntryPane()));
        }
        if (Session.isAdmin()) {
            tabs.getTabs().add(new Tab("Student Results", new TranscriptPane(true)));
            tabs.getTabs().add(new Tab("Activity Log", new ActivityLogPane()));
        }
        if (Session.isStudent()) {
            tabs.getTabs().add(new Tab("My Results", new TranscriptPane(false)));
        }
        VBox.setVgrow(tabs, Priority.ALWAYS);

        getChildren().addAll(title, subtitle, tabs);
    }
}