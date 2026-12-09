package rgs.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.TextAlignment;
import rgs.App;
import rgs.dao.AuditDao;
import rgs.dao.UserDao;
import rgs.model.User;
import rgs.service.PasswordHasher;
import rgs.service.Session;

import java.io.InputStream;
import java.sql.SQLException;

public class LoginView extends HBox {

    private final UserDao users = new UserDao();
    private final AuditDao audit = new AuditDao();
    private final Runnable onSuccess;

    private final TextField usernameField = new TextField();
    private final PasswordField passwordField = new PasswordField();
    private final PasswordField confirmField = new PasswordField();
    private final Label errorLabel = new Label();
    private boolean setupMode;

    public LoginView(Runnable onSuccess) {
        this.onSuccess = onSuccess;
        try {
            setupMode = !users.anyUsers();
        } catch (SQLException e) {
            setupMode = false;
        }
        getChildren().addAll(buildLeftPanel(), buildRightPanel());
    }

    private VBox buildLeftPanel() {
        VBox left = new VBox(10);
        left.setAlignment(Pos.CENTER);
        left.getStyleClass().add("login-left");

        InputStream stream = App.class.getResourceAsStream("/umat-logo.png");
        if (stream != null) {
            ImageView logo = new ImageView(new Image(stream));
            logo.setFitWidth(150);
            logo.setPreserveRatio(true);
            logo.setSmooth(true);
            StackPane ring = new StackPane(logo);
            ring.getStyleClass().add("crest-ring");
            ring.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
            left.getChildren().add(ring);
        }

        Label title = new Label(App.SHORT_NAME);
        title.getStyleClass().add("app-title");

        Region divider = new Region();
        divider.getStyleClass().add("gold-divider");
        divider.setMinSize(70, 3);
        divider.setPrefSize(70, 3);
        divider.setMaxSize(70, 3);

        Label subtitle = centred("REGISTRATION & GRADING SYSTEM", "app-subtitle");
        Label school = centred(App.UNIVERSITY, "school-name");
        Label motto = centred("\"" + App.MOTTO + "\"", "motto");
        VBox.setMargin(motto, new Insets(24, 0, 0, 0));

        left.getChildren().addAll(title, divider, subtitle, school, motto);
        return left;
    }

    private Label centred(String text, String styleClass) {
        Label label = new Label(text);
        label.getStyleClass().add(styleClass);
        label.setWrapText(true);
        label.setTextAlignment(TextAlignment.CENTER);
        label.setAlignment(Pos.CENTER);
        label.setMaxWidth(Double.MAX_VALUE);
        return label;
    }

    private StackPane buildRightPanel() {
        Label title = new Label(setupMode ? "Set up the administrator" : "Welcome back");
        title.getStyleClass().add("login-title");

        Label hint = new Label(setupMode
                ? "First time here. Create the administrator account that will manage the system."
                : "Sign in to continue.");
        hint.getStyleClass().add("page-subtitle");
        hint.setWrapText(true);

        usernameField.setPromptText(setupMode ? "Choose a username" : "Username");
        passwordField.setPromptText(setupMode ? "Choose a password (at least 8 characters)" : "Password");
        confirmField.setPromptText("Type the password again");
        for (TextField field : new TextField[]{usernameField, passwordField, confirmField}) {
            field.getStyleClass().add("input-field");
        }

        errorLabel.getStyleClass().add("error-text");
        errorLabel.setWrapText(true);

        Button submit = new Button(setupMode ? "Create account and sign in" : "Sign in");
        submit.getStyleClass().add("primary-button");
        submit.setMaxWidth(Double.MAX_VALUE);
        submit.setOnAction(e -> submit());

        usernameField.setOnAction(e -> passwordField.requestFocus());
        passwordField.setOnAction(e -> {
            if (setupMode) {
                confirmField.requestFocus();
            } else {
                submit();
            }
        });
        confirmField.setOnAction(e -> submit());

        VBox form = new VBox(8);
        form.setMaxWidth(340);
        form.getChildren().addAll(title, hint, spacer(12),
                formLabel("Username"), usernameField,
                formLabel("Password"), passwordField);
        if (setupMode) {
            form.getChildren().addAll(formLabel("Confirm password"), confirmField);
        }
        form.getChildren().addAll(errorLabel, spacer(4), submit);

        StackPane right = new StackPane(form);
        right.getStyleClass().add("login-right");
        right.setPadding(new Insets(40));
        HBox.setHgrow(right, Priority.ALWAYS);
        return right;
    }

    private Label formLabel(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("form-label");
        return label;
    }

    private Region spacer(double height) {
        Region region = new Region();
        region.setMinHeight(height);
        region.setPrefHeight(height);
        return region;
    }

    private void submit() {
        String username = usernameField.getText().trim();
        String password = passwordField.getText();
        errorLabel.setText("");

        if (username.isEmpty() || password.isEmpty()) {
            errorLabel.setText("Enter your username and password.");
            return;
        }

        try {
            if (setupMode) {
                if (username.length() < 3) {
                    errorLabel.setText("The username must have at least 3 characters.");
                    return;
                }
                if (password.length() < 8) {
                    errorLabel.setText("The password must have at least 8 characters.");
                    return;
                }
                if (!password.equals(confirmField.getText())) {
                    errorLabel.setText("The two passwords do not match.");
                    return;
                }
                users.add(username, PasswordHasher.hash(password), "ADMIN", null);
                Session.login(new User(username, "ADMIN", null));
                audit.log(username, "ACCOUNT_CREATED", "Administrator account created");
                onSuccess.run();
            } else {
                User user = users.authenticate(username, password);
                if (user == null) {
                    errorLabel.setText("Incorrect username or password.");
                    passwordField.clear();
                    audit.log(username, "LOGIN_FAILED", "Wrong username or password");
                    return;
                }
                Session.login(user);
                audit.log(user.username(), "LOGIN", user.role());
                onSuccess.run();
            }
        } catch (SQLException e) {
            errorLabel.setText("Database problem: " + e.getMessage());
        }
    }
}