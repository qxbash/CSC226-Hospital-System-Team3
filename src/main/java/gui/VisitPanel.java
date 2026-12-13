package gui;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import medical_action_tracking.TreatmentRecord;
import visit_workflow.Visit;

/**
 * "Visit" tab: find a patient's visit, then assign staff, record care actions and complete it.
 * The buttons only call AppModel, which calls VisitService. No staff-selection or queue logic lives here.
 */
public class VisitPanel extends VBox {

    private final AppModel model;
    private final ObservableList<Visit> waitingData = FXCollections.observableArrayList();
    private final ObservableList<TreatmentRecord> historyData = FXCollections.observableArrayList();
    private final Label visitInfo = new Label("No visit selected.");
    private Visit current; // the visit the buttons act on

    public VisitPanel(AppModel model) {
        super(8);
        this.model = model;

        // ---- find a visit ----
        TextField pid = Ui.field("Patient ID");
        Button search = Ui.button("Find visit", "btn-primary");
        search.setOnAction(e -> {
            String id = pid.getText().trim();
            if (id.isEmpty()) { Ui.error("Enter a patient ID."); return; }
            Visit visit = model.findOpenVisit(id);
            if (visit == null) {
                String reason = model.registry().getPatientByID(id) == null
                        ? "No patient with ID " + id + "."
                        : id + " has no open visit.";
                Ui.info(reason);
                return;
            }
            select(visit);
        });

        // ---- visit actions ----
        Button assign = new Button("Assign staff");
        assign.setOnAction(e -> {
            if (!hasVisit()) return;
            if (model.assignStaff(current)) {
                Ui.info(current.getVisitID() + " assigned to " + current.getAssignedStaffID() + ".");
            } else {
                Ui.error("Could not assign " + current.getVisitID() + ": it is " + current.getStatus()
                        + " or no qualified staff member is available.");
            }
            showCurrent();
        });

        TextField treatment = Ui.field("Treatment");
        Button record = new Button("Record care action");
        record.setOnAction(e -> {
            if (!hasVisit()) return;
            if (treatment.getText().isBlank()) { Ui.error("Enter a treatment."); return; }
            try {
                model.recordCareAction(current, treatment.getText().trim());
                treatment.clear();
            } catch (IllegalArgumentException ex) {
                Ui.error(ex.getMessage());
            }
        });

        Button complete = Ui.button("Complete visit", "btn-success");
        complete.setOnAction(e -> {
            if (!hasVisit()) return;
            if (model.completeVisit(current)) {
                Ui.info(current.getVisitID() + " is complete.");
            } else {
                Ui.error("Only an ASSIGNED visit can be completed. " + current.getVisitID()
                        + " is " + current.getStatus() + ".");
            }
            showCurrent();
        });

        Button undo = Ui.button("Undo last action", "btn-warning");
        undo.setOnAction(e -> {
            if (model.history().undoLastAction() == null) Ui.info("Nothing to undo.");
            refresh();
        });

        // ---- waiting visits (click one to select it) ----
        ListView<Visit> waitingList = new ListView<>(waitingData);
        waitingList.setCellFactory(list -> new ListCell<>() {
            @Override protected void updateItem(Visit v, boolean empty) {
                super.updateItem(v, empty);
                setText(empty || v == null ? null : describe(v));
            }
        });
        waitingList.getSelectionModel().selectedItemProperty().addListener((obs, old, v) -> {
            if (v != null) select(v);
        });

        ListView<TreatmentRecord> historyList = new ListView<>(historyData);
        historyList.setCellFactory(list -> new ListCell<>() {
            @Override protected void updateItem(TreatmentRecord r, boolean empty) {
                super.updateItem(r, empty);
                setText(empty || r == null ? null : r
                        + (r.getVisitID() == null ? "" : " | visit " + r.getVisitID())
                        + (r.getPerformedBy() == null ? "" : " | staff " + r.getPerformedBy()));
            }
        });

        getChildren().addAll(
                new HBox(6, pid, search), visitInfo,
                new HBox(6, assign, treatment, record, complete),
                Ui.title("Waiting visits (next up first)"), waitingList,
                Ui.title("Treatment history (newest first)"), new HBox(6, undo), historyList);
        VBox.setVgrow(waitingList, Priority.ALWAYS);
        VBox.setVgrow(historyList, Priority.ALWAYS);
        setPadding(new Insets(12));

        model.addListener(this::refresh);
        refresh();
    }

    private void select(Visit visit) {
        current = visit;
        showCurrent();
    }

    private boolean hasVisit() {
        if (current == null) Ui.info("Find or select a visit first.");
        return current != null;
    }

    private void showCurrent() {
        visitInfo.setText(current == null ? "No visit selected." : "Current visit: " + describe(current));
    }

    private static String describe(Visit v) {
        String text = v.getVisitID() + " for " + v.getPatientID() + " (level " + v.getTriageLevel() + ") - " + v.getStatus();
        if (v.getAssignedStaffID() != null) text += " - staff " + v.getAssignedStaffID();
        return text;
    }

    private void refresh() {
        waitingData.setAll(model.waitingVisits());
        historyData.setAll(model.history().getRecords()); // newest first, straight from the stack
        showCurrent();
    }
}
