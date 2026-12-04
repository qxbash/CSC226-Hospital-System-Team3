package gui;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;


/** The application window: loads the sample data, then shows the four tabs and a status bar. */
public class MainWindow {

    private final AppModel model = new AppModel();

    public void show(Stage stage) {
        // Load BEFORE building the screens so the data is there on launch.
        AppModel.LoadReport report = model.loadAll();

        TabPane tabs = new TabPane(
                Ui.tab("Dashboard", new DashboardPanel(model)),
                Ui.tab("Patient", new IntakePanel(model)),
                Ui.tab("Visit", new VisitPanel(model)),
                Ui.tab("Navigation", new NavigationPanel(model)));

        // green = loaded fine, red = problems
        Label loadStatus = new Label(report.message());
        loadStatus.setStyle(report.ok() ? "-fx-text-fill: #1b7f3b;" : "-fx-text-fill: #b00020;");
        HBox statusBar = new HBox(loadStatus);
        statusBar.setPadding(new Insets(6, 12, 6, 12));

        BorderPane root = new BorderPane(tabs);
        root.setBottom(statusBar);

        stage.setTitle("CSC226 Hospital / ER Simulator");
        stage.setScene(new Scene(root, 1100, 680));
        stage.show();

        if (!report.ok()) {
            Platform.runLater(() -> Ui.warn(report.message() + "\n\n" + Ui.summarize(report.problems())));
        }
    }

    // temporary: replaced by a real panel in a later step
    private static Tab placeholder(String name) {
        return Ui.tab(name, new StackPane(new Label(name + " (coming soon)")));
    }
}