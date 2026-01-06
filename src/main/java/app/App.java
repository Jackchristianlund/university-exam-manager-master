package app;

import javafx.application.Application;   // Base JavaFX application class
import javafx.fxml.FXMLLoader;           // Loads FXML files
import javafx.scene.Parent;             // Root node returned by FXMLLoader
import javafx.scene.Scene;              // Scene container
import javafx.stage.Stage;              // Top-level window

/**
 * Entry point for the JavaFX application.
 *
 * Responsibilities:
 * - Bootstrap the JavaFX runtime
 * - Load and display the Login view on startup
 * - Follow the standard JavaFX application lifecycle
 *
 * Lifecycle steps:
 * 1) launch()
 * 2) start(Stage primaryStage) called by JavaFX runtime
 * 3) UI loads and application begins running
 *
 * @author Sondre Hall Jenssen
 */
public class App extends Application {

    /**
     * Called automatically by the JavaFX runtime when the application starts.
     * Loads the Login screen and displays the primary window.
     *
     * @param stage - primary application window provided by JavaFX
     * @throws Exception - if the FXML file fails to load
     */
    @Override
    public void start(Stage stage) throws Exception {
        // Load the login UI layout from the FXML file located in the /ui folder
        Parent root = FXMLLoader.load(getClass().getResource("/ui/LoginView.fxml"));

        // Set the title shown in the application window
        stage.setTitle("University Exam Manager - Login");

        // Create a scene with defined size and set it on the stage
        stage.setScene(new Scene(root, 420, 260));

        // Display the main window
        stage.show();
    }

    /**
     * Standard Java entry point.
     * Calls Application.launch(), which initializes JavaFX and calls start().
     *
     * @param args - command-line arguments (unused in this application)
     */
    public static void main(String[] args) {
        launch();
    }
}
