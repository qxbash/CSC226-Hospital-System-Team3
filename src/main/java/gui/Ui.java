package gui;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.ToIntFunction;
import java.util.prefs.Preferences;
import java.util.stream.Collectors;

import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TextField;
import javafx.scene.layout.Pane;

/** Small shared helpers for building screens and showing dialogs. */
final class Ui {

    /** The gruvbox theme, from src/main/resources/gui/Style.css. */
    static final String STYLESHEET = Ui.class.getResource("Style.css").toExternalForm();

    /** Style class that swaps Style.css to the gruvbox light palette. */
    static final String LIGHT = "light";

    // remembers light/dark between runs (stored per user by Java, not in the project folder)
    private static final Preferences PREFS = Preferences.userNodeForPackage(Ui.class);
    private static final String LIGHT_PREF = "lightMode";

    private static boolean lightMode = PREFS.getBoolean(LIGHT_PREF, false);

    private Ui() { }

    /** Applies the app theme to a scene, in the mode picked last time (dark the first time). */
    static void applyTheme(Scene scene) {
        scene.getStylesheets().add(STYLESHEET);
        setLightMode(scene, lightMode);
    }

    static boolean isLightMode() { return lightMode; }

    /** Switches the scene between gruvbox light and dark. Dialogs opened afterwards use the same mode. */
    static void setLightMode(Scene scene, boolean light) {
        lightMode = light;
        scene.getRoot().getStyleClass().remove(LIGHT);
        if (light) scene.getRoot().getStyleClass().add(LIGHT);
        PREFS.putBoolean(LIGHT_PREF, light);
    }

    /** A yellow heading for a section of a screen. */
    static Label title(String text) {
        return styled(new Label(text), "section-title");
    }

    /** A dimmed, italic helper line. */
    static Label hint(String text) {
        return styled(new Label(text), "hint");
    }

    /** A button with an accent colour: "btn-primary", "btn-success", "btn-warning" or "btn-danger". */
    static Button button(String text, String styleClass) {
        return styled(new Button(text), styleClass);
    }

    /** Colours a label green (ok) or red (problem), replacing any earlier status colour. */
    static void status(Label label, boolean ok) {
        label.getStyleClass().removeAll("status-ok", "status-error");
        label.getStyleClass().add(ok ? "status-ok" : "status-error");
    }

    private static <T extends javafx.scene.Node> T styled(T node, String styleClass) {
        node.getStyleClass().add(styleClass);
        return node;
    }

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

    static void info(String msg) { show(Alert.AlertType.INFORMATION, msg); }

    static void warn(String msg) { show(Alert.AlertType.WARNING, msg); }

    static void error(String msg) { show(Alert.AlertType.ERROR, msg); }

    static final ButtonType SAVE = new ButtonType("Save", ButtonBar.ButtonData.YES);
    static final ButtonType DONT_SAVE = new ButtonType("Don't save", ButtonBar.ButtonData.NO);

    /**
     * Asks "Save changes before closing?" and returns SAVE, DONT_SAVE or ButtonType.CANCEL
     * (closing the dialog with the X or Esc counts as Cancel).
     */
    static ButtonType askSaveBeforeClosing() {
        Alert alert = themed(new Alert(Alert.AlertType.CONFIRMATION,
                "Save changes to " + AppModel.SAVE_DIR + " before closing?\n"
                        + "If you don't save, anything since the last save is lost.",
                SAVE, DONT_SAVE, ButtonType.CANCEL));
        alert.setTitle("Close");
        alert.setHeaderText("Save changes before closing?");
        Optional<ButtonType> choice = alert.showAndWait();
        return choice.orElse(ButtonType.CANCEL);
    }

    private static void show(Alert.AlertType type, String msg) {
        themed(new Alert(type, msg)).showAndWait();
    }

    /** Dialogs open in their own window, so they need the theme (and the current mode) added separately. */
    private static Alert themed(Alert alert) {
        DialogPane pane = alert.getDialogPane();
        pane.getStylesheets().add(STYLESHEET);
        if (lightMode) pane.getStyleClass().add(LIGHT);
        return alert;
    }
}