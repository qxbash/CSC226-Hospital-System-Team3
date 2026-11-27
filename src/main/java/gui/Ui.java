package gui;

import java.util.List;
import java.util.function.Function;
import java.util.function.ToIntFunction;
import java.util.stream.Collectors;

import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.scene.control.Alert;
import javafx.scene.control.Tab;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TextField;
import javafx.scene.layout.Pane;

/** Small shared helpers for building screens and showing dialogs. */
final class Ui {

    private Ui() { }

    static TextField field(String prompt) {
        TextField f = new TextField();
        f.setPromptText(prompt);
        return f;
    }

    static Tab tab(String title, Pane content) {
        Tab t = new Tab(title, content);
        t.setClosable(false);
        return t;
    }

    static <T> TableColumn<T, String> strCol(String title, Function<T, String> f) {
        TableColumn<T, String> c = new TableColumn<>(title);
        c.setCellValueFactory(d -> new SimpleStringProperty(f.apply(d.getValue())));
        return c;
    }

    static <T> TableColumn<T, Number> intCol(String title, ToIntFunction<T> f) {
        TableColumn<T, Number> c = new TableColumn<>(title);
        c.setCellValueFactory(d -> new SimpleIntegerProperty(f.applyAsInt(d.getValue())));
        return c;
    }

    /** Joins up to 8 problems into one dialog message. */
    static String summarize(List<String> problems) {
        int limit = 8;
        String text = problems.stream().limit(limit).collect(Collectors.joining("\n"));
        if (problems.size() > limit) text += "\n...and " + (problems.size() - limit) + " more.";
        return text;
    }

    static void info(String msg) { new Alert(Alert.AlertType.INFORMATION, msg).showAndWait(); }

    static void warn(String msg) { new Alert(Alert.AlertType.WARNING, msg).showAndWait(); }

    static void error(String msg) { new Alert(Alert.AlertType.ERROR, msg).showAndWait(); }
}