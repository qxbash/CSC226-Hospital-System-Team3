package gui;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * "Visit" tab. The visit workflow (statuses, VisitService) is planned for a later
 * milestone, so for now this screen holds the treatment history (undo stack).
 */
public class VisitPanel extends VBox {

    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final AppModel model;
    private final ObservableList<String> historyData = FXCollections.observableArrayList();

    public VisitPanel(AppModel model) {
        super(8);
        this.model = model;

        Label placeholder = new Label("Visit workflow (check-in, treatment, discharge) - coming in a later milestone.");
        placeholder.setStyle("-fx-text-fill: gray; -fx-font-style: italic;");

        TextField pid = Ui.field("Patient ID"), treatment = Ui.field("Treatment");
        Button record = new Button("Record treatment");
        record.setOnAction(e -> {
            if (pid.getText().isBlank() || treatment.getText().isBlank()) { Ui.error("Enter a patient ID and treatment."); return; }
            model.history().addTreatment(pid.getText().trim(), treatment.getText().trim(), LocalDateTime.now().format(TS));
            refreshHistory();
            treatment.clear();
        });
        Button undo = new Button("Undo last action");
        undo.setOnAction(e -> {
            if (model.history().undoLastAction() == null) Ui.info("Nothing to undo.");
            refreshHistory();
        });
        ListView<String> list = new ListView<>(historyData);

        getChildren().addAll(placeholder, new Label("Treatment history (newest first)"),
                new HBox(6, pid, treatment, record, undo), list);
        VBox.setVgrow(list, Priority.ALWAYS);
        setPadding(new Insets(12));
        refreshHistory();
    }

    private void refreshHistory() {
        String s = model.history().displayHistory();    // "[a, b, c]" newest first
        String inner = s.substring(1, s.length() - 1);
        historyData.setAll(inner.isEmpty() ? new String[0] : inner.split(", "));
    }
}