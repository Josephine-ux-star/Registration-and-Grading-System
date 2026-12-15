package rgs;

import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.TextAlignment;
import javafx.stage.Stage;
import rgs.db.DatabaseManager;
import rgs.model.User;
import rgs.service.Session;
import rgs.ui.DashboardView;
import rgs.ui.LoginView;
import rgs.ui.PlaceholderView;
import rgs.ui.StudentsView;
import rgs.ui.CoursesView;
import rgs.ui.RegistrationView;
import rgs.ui.ResultsView;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public class App extends Application {

    public static final String SHORT_NAME = "UMaT";
    public static final String UNIVERSITY = "University of Mines and Technology, Tarkwa";
    public static final String MOTTO = "Knowledge, Truth and Excellence";

    // How strong the centre crest is: 0.0 = invisible, 1.0 = solid
    private static final double WATERMARK_OPACITY = 0.07;
    private static final double WATERMARK_SIZE = 380;

    // Menu icons (Material Design icon shapes)
    private static final String ICON_DASHBOARD =
            "M3 13h8V3H3v10zm0 8h8v-6H3v6zm10 0h8V11h-8v10zm0-18v6h8V3h-8z";
    private static final String ICON_STUDENTS =
            "M16 11c1.66 0 2.99-1.34 2.99-3S17.66 5 16 5c-1.66 0-3 1.34-3 3s1.34 3 3 3zm-8 0c1.66 0 2.99-1.34 2.99-3S9.66 5 8 5C6.34 5 5 6.34 5 8s1.34 3 3 3zm0 2c-2.33 0-7 1.17-7 3.5V19h14v-2.5c0-2.33-4.67-3.5-7-3.5zm8 0c-.29 0-.62.02-.97.05 1.16.84 1.97 1.97 1.97 3.45V19h6v-2.5c0-2.33-4.67-3.5-7-3.5z";
    private static final String ICON_COURSES =
            "M18 2H6c-1.1 0-2 .9-2 2v16c0 1.1.9 2 2 2h12c1.1 0 2-.9 2-2V4c0-1.1-.9-2-2-2zM6 4h5v8l-2.5-1.5L6 12V4z";
    private static final String ICON_REGISTRATION =
            "M19 3h-4.18C14.4 1.84 13.3 1 12 1c-1.3 0-2.4.84-2.82 2H5c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h14c1.1 0 2-.9 2-2V5c0-1.1-.9-2-2-2zm-7 0c.55 0 1 .45 1 1s-.45 1-1 1-1-.45-1-1 .45-1 1-1zm2 14H7v-2h7v2zm3-4H7v-2h10v2zm0-4H7V7h10v2z";
    private static final String ICON_RESULTS =
            "M19 3H5c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h14c1.1 0 2-.9 2-2V5c0-1.1-.9-2-2-2zM9 17H7v-7h2v7zm4 0h-2V7h2v10zm4 0h-2v-4h2v4z";

    private Stage stage;
    private StackPane content;
    private final List<Button> navButtons = new ArrayList<>();

    @Override
    public void start(Stage primaryStage) {
        DatabaseManager.initialize();
        stage = primaryStage;

        InputStream iconStream = App.class.getResourceAsStream("/umat-logo.png");
        if (iconStream != null) {
            stage.getIcons().add(new Image(iconStream));
        }

        showLogin();
        stage.show();
    }

    // ---------- Sign-in screen ----------

    private void showLogin() {
        Session.logout();

        Scene scene = new Scene(new LoginView(this::showMainWindow), 900, 600);
        addStyles(scene);

        stage.setTitle(SHORT_NAME + " Registration and Grading System | Sign in");
        stage.setMinWidth(800);
        stage.setMinHeight(560);
        stage.setScene(scene);
        stage.sizeToScene();
        stage.centerOnScreen();
    }

    // ---------- Main window (after signing in) ----------

    private void showMainWindow() {
        content = new StackPane();
        navButtons.clear();

        BorderPane root = new BorderPane();
        root.setLeft(buildSidebar());
        root.setCenter(buildCenter());

        Scene scene = new Scene(root, 1100, 700);
        addStyles(scene);

        stage.setTitle(SHORT_NAME + " Registration and Grading System");
        stage.setMinWidth(900);
        stage.setMinHeight(600);
        stage.setScene(scene);
        stage.sizeToScene();
        stage.centerOnScreen();

        navButtons.get(0).fire(); // open the Dashboard first
    }

    private void addStyles(Scene scene) {
        scene.getStylesheets().add(getClass().getResource("/styles.css").toExternalForm());
    }

    /** The page area: a faded crest in the middle, with the current page on top of it. */
    private StackPane buildCenter() {
        StackPane center = new StackPane();

        InputStream stream = App.class.getResourceAsStream("/umat-logo.png");
        if (stream != null) {
            ImageView watermark = new ImageView(new Image(stream));
            watermark.setPreserveRatio(true);
            watermark.setSmooth(true);
            watermark.setFitWidth(WATERMARK_SIZE);
            watermark.setOpacity(WATERMARK_OPACITY);
            watermark.setMouseTransparent(true); // clicks pass straight through it
            center.getChildren().add(watermark);
        }

        center.getChildren().add(content);
        return center;
    }

    private VBox buildSidebar() {
        // ----- header: crest, name, divider, system name, university -----
        VBox header = new VBox(8);
        header.setAlignment(Pos.CENTER);
        header.getStyleClass().add("sidebar-header");

        InputStream logoStream = App.class.getResourceAsStream("/umat-logo.png");
        if (logoStream != null) {
            ImageView logo = new ImageView(new Image(logoStream));
            logo.setFitWidth(96);
            logo.setPreserveRatio(true);
            logo.setSmooth(true);

            StackPane ring = new StackPane(logo);
            ring.getStyleClass().add("crest-ring");
            ring.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
            header.getChildren().add(ring);
        }

        Label title = new Label(SHORT_NAME);
        title.getStyleClass().add("app-title");

        Region divider = new Region();
        divider.getStyleClass().add("gold-divider");
        divider.setMinSize(70, 3);
        divider.setPrefSize(70, 3);
        divider.setMaxSize(70, 3);

        Label subtitle = new Label("REGISTRATION & GRADING SYSTEM");
        subtitle.getStyleClass().add("app-subtitle");
        subtitle.setWrapText(true);
        subtitle.setTextAlignment(TextAlignment.CENTER);
        subtitle.setAlignment(Pos.CENTER);
        subtitle.setMaxWidth(Double.MAX_VALUE);

        Label school = new Label(UNIVERSITY);
        school.getStyleClass().add("school-name");
        school.setWrapText(true);
        school.setTextAlignment(TextAlignment.CENTER);
        school.setAlignment(Pos.CENTER);
        school.setMaxWidth(Double.MAX_VALUE);

        header.getChildren().addAll(title, divider, subtitle, school);

        // ----- navigation -----
        String studentsLabel = Session.isStudent() ? "My Profile" : "Students";
        VBox nav = new VBox(6,
                navButton("Dashboard", ICON_DASHBOARD, DashboardView::new),
                navButton(studentsLabel, ICON_STUDENTS, StudentsView::new),
                navButton("Courses", ICON_COURSES, CoursesView::new),
                navButton("Registration", ICON_REGISTRATION, RegistrationView::new),
                navButton("Results & CWA", ICON_RESULTS, ResultsView::new));
        nav.setPadding(new Insets(18, 16, 0, 16));

        // ----- footer: who is signed in, sign out, motto -----
        User user = Session.current();
        Label userName = new Label(user.username());
        userName.getStyleClass().add("user-name");
        Label userRole = new Label(roleLabel(user.role()));
        userRole.getStyleClass().add("user-role");

        Button signOut = new Button("Sign out");
        signOut.getStyleClass().add("logout-button");
        signOut.setMaxWidth(Double.MAX_VALUE);
        signOut.setOnAction(e -> showLogin());
        VBox.setMargin(signOut, new Insets(8, 0, 0, 0));

        VBox userBox = new VBox(2, userName, userRole, signOut);
        userBox.getStyleClass().add("user-box");

        Label motto = new Label("\"" + MOTTO + "\"");
        motto.getStyleClass().add("motto");
        motto.setWrapText(true);
        motto.setTextAlignment(TextAlignment.CENTER);
        motto.setAlignment(Pos.CENTER);
        motto.setMaxWidth(Double.MAX_VALUE);

        VBox footer = new VBox(14, userBox, motto);
        footer.getStyleClass().add("sidebar-footer");

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);

        VBox sidebar = new VBox(header, nav, spacer, footer);
        sidebar.getStyleClass().add("sidebar");
        return sidebar;
    }

    private String roleLabel(String role) {
        return switch (role) {
            case "ADMIN" -> "Administrator";
            case "LECTURER" -> "Lecturer";
            default -> "Student";
        };
    }

    private Button navButton(String text, String iconShape, Supplier<Node> view) {
        Button button = new Button(text);
        button.getStyleClass().add("nav-button");
        button.setMaxWidth(Double.MAX_VALUE);
        button.setGraphic(icon(iconShape));
        button.setGraphicTextGap(14);
        button.setOnAction(e -> select(button, view));
        navButtons.add(button);
        return button;
    }

    /** A 20x20 icon drawn from an SVG path; its colour comes from the .nav-icon style. */
    private Region icon(String svgPath) {
        Region icon = new Region();
        icon.getStyleClass().add("nav-icon");
        icon.setStyle("-fx-shape: \"" + svgPath + "\";");
        icon.setMinSize(20, 20);
        icon.setPrefSize(20, 20);
        icon.setMaxSize(20, 20);
        return icon;
    }

    private void select(Button selected, Supplier<Node> view) {
        for (Button b : navButtons) {
            b.getStyleClass().remove("active");
        }
        selected.getStyleClass().add("active");
        content.getChildren().setAll(view.get());
    }
}