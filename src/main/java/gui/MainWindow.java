package gui;

import java.io.IOException;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;


/**
 * The application window: loads the last save (or the sample data if there is none), then shows the four tabs
 * and a status bar with Save and a light/dark switch.
 */
public class MainWindow {

    private final AppModel model = new AppModel();

    public void show(Stage stage) {
        // Load BEFORE building the screens so the data is there on launch (data/save if it exists, issue #49).
        AppModel.LoadReport report = model.loadAll();

        TabPane tabs = new TabPane(
                Ui.tab("Dashboard", new DashboardPanel(model)),
                Ui.tab("Patient", new IntakePanel(model)),
                Ui.tab("Visit", new VisitPanel(model)),
                Ui.tab("Navigation", new NavigationPanel(model)));

        // green = loaded fine, red = problems
        Label loadStatus = new Label(report.message());
        Ui.status(loadStatus, report.ok());

        // Save writes data/save, which the next launch loads
        Button save = Ui.button("Save", "btn-primary");
        save.setOnAction(e -> save(loadStatus));

        Button themeToggle = new Button();

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox statusBar = new HBox(8, loadStatus, spacer, save, themeToggle);
        statusBar.setAlignment(Pos.CENTER_LEFT);
        statusBar.getStyleClass().add("status-bar");
        statusBar.setPadding(new Insets(6, 12, 6, 12));

        BorderPane root = new BorderPane(tabs);
        root.setBottom(statusBar);

        stage.setTitle("CSC226 Hospital / ER Simulator");
        Scene scene = new Scene(root, 1100, 680);
        Ui.applyTheme(scene);

        // the button names the mode it switches TO
        themeToggle.setText(Ui.isLightMode() ? "Dark mode" : "Light mode");
        themeToggle.setOnAction(e -> {
            Ui.setLightMode(scene, !Ui.isLightMode());
            themeToggle.setText(Ui.isLightMode() ? "Dark mode" : "Light mode");
        });
        // closing the window asks to save first; Cancel (or a failed save) keeps the app open
        stage.setOnCloseRequest(e -> {
            if (!confirmClose(loadStatus)) e.consume();
        });

        stage.setScene(scene);
        stage.show();

        if (!report.ok()) {
            Platform.runLater(() -> Ui.warn(report.message() + "\n\n" + Ui.summarize(report.problems())));
        }
    }

    /** Shows the save prompt. Returns true if the window may close. */
    private boolean confirmClose(Label status) {
        ButtonType choice = Ui.askSaveBeforeClosing();
        if (choice == Ui.SAVE) return save(status); // stay open if the save failed, so nothing is lost
        return choice == Ui.DONT_SAVE;
    }

    /** Saves everything to data/save and says so in the status bar, or shows an error dialog if it fails. Returns true if it saved. */
    private boolean save(Label status) {
        try {
            model.saveAll();
            status.setText("Saved to " + AppModel.SAVE_DIR + " at " + LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
                    + ". It will load next time the app starts.");
            Ui.status(status, true);
            return true;
        } catch (IOException ex) {
            status.setText("Save failed: " + ex.getMessage());
            Ui.status(status, false);
            Ui.error("Could not save to " + AppModel.SAVE_DIR + ":\n" + ex.getMessage());
            return false;
        }
    }

    // temporary: replaced by a real panel in a later step
    private static Tab placeholder(String name) {
        return Ui.tab(name, new StackPane(new Label(name + " (coming soon)")));
    }
}