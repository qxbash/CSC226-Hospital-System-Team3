package app;

import gui.MainWindow;
import javafx.application.Application;
import javafx.stage.Stage;

/** All screens and logic live in the other packages. */
public class App extends Application {

    @Override
    public void start(Stage stage) {
        new MainWindow().show(stage);
    }

    public static void main(String[] args) {
        launch(args);
    }
}