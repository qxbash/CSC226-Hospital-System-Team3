package gui;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import medical_action_tracking.EmergencyWaitingRoom;
import patient_intake.Patient;
import visit_workflow.Visit;

/** "Patient" tab: patient registry, intake form, search and the ER waiting room. */
public class IntakePanel extends HBox {

    private final AppModel model;

    private final ObservableList<String> queueData = FXCollections.observableArrayList();
    private final ObservableList<String> waitingLog = FXCollections.observableArrayList();
    private final Label waitingCount = new Label();
    private final TableView<Patient> patientTable;

    public IntakePanel(AppModel model) {
        super(12);
        this.model = model;

        patientTable = new TableView<>(model.patientData());
        patientTable.getColumns().add(Ui.strCol("ID", p -> p.getPatientID()));
        patientTable.getColumns().add(Ui.strCol("First", p -> p.getFirstName()));
        patientTable.getColumns().add(Ui.strCol("Last", p -> p.getLastName()));
        patientTable.getColumns().add(Ui.intCol("Age", p -> p.getAge()));
        patientTable.getColumns().add(Ui.strCol("Complaint", p -> p.getChiefComplaint()));
        patientTable.getColumns().add(Ui.intCol("Triage", p -> p.getTriageLevel()));
        patientTable.getColumns().add(Ui.strCol("Visit", p -> {
            Visit v = model.findOpenVisit(p.getPatientID());
            return v == null ? "No open visit" : v.getVisitID() + " " + v.getStatus();
        }));
        patientTable.getColumns().add(Ui.strCol("Room", p -> p.getAssignedRoom()));
        patientTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        VBox left = new VBox(8, Ui.title("Patient registry"), buildSearchBar(), patientTable, buildIntakeForm());
        VBox.setVgrow(patientTable, Priority.ALWAYS);

        VBox right = buildWaitingRoom();

        getChildren().addAll(left, right);
        HBox.setHgrow(left, Priority.ALWAYS);
        setPadding(new Insets(12));

        // redraw the queue whenever the shared data changes
        model.addListener(this::refreshQueue);
        refreshQueue();

        // patients queued automatically at startup (before this panel existed) get a log line too
        int waiting = model.waitingRoom().size();
        if (waiting > 0) waitingLog.add(0, "Auto-queued " + waiting + " patient(s) from the sample data.");
    }

    // ---- patient intake form ----
    private FlowPane buildIntakeForm() {
        TextField id = Ui.field("Patient ID"), first = Ui.field("First"), last = Ui.field("Last");
        TextField age = Ui.field("Age"), complaint = Ui.field("Complaint"), insurance = Ui.field("Insurance ID");
        TextField triage = Ui.field("Triage (1-4)");
        TextField[] fields = {id, first, last, age, complaint, insurance, triage};
        for (TextField f : fields) f.setPrefWidth(110);
        age.setPrefWidth(60);
        triage.setPrefWidth(90);
        Button add = Ui.button("Add patient", "btn-primary");
        add.setOnAction(e -> {
            try {
                if (id.getText().isBlank() || first.getText().isBlank())
                    throw new IllegalArgumentException("Patient ID and first name are required.");
                int ageValue = Integer.parseInt(age.getText().trim());
                if (ageValue < 0 || ageValue > 120)
                    throw new IllegalArgumentException("Age must be between 0 and 120.");
                int triageValue = AppModel.parseTriage(triage.getText()); // error dialog if not 1 to 4
                Patient p = new Patient(id.getText().trim(), first.getText().trim(), last.getText().trim(),
                        ageValue, complaint.getText().trim(), triageValue,
                        "Waiting", "Unassigned", LocalDateTime.now().getHour(), insurance.getText().trim());
                // registers the patient and opens a WAITING visit (rejects duplicate IDs)
                Visit visit = model.registerPatient(p);
                waitingLog.add(0, "+ " + visit.getVisitID() + " opened for " + p.getPatientID()
                        + " (level " + p.getTriageLevel() + ")");
                for (TextField f : fields) f.clear();
            } catch (NumberFormatException ex) {
                Ui.error("Age must be a whole number.");
            } catch (IllegalArgumentException ex) {
                Ui.error(ex.getMessage());
            }
        });
        return new FlowPane(6, 6, id, first, last, age, complaint, insurance, triage, add);
    }

    // ---- search + Load CSV ----
    private HBox buildSearchBar() {
        TextField searchId = Ui.field("Search by ID");
        ComboBox<String> method = new ComboBox<>(FXCollections.observableArrayList("Linear search", "Binary search"));
        method.getSelectionModel().selectFirst();
        Button search = new Button("Search");
        search.setOnAction(e -> {
            Patient[] arr = model.registry().getPatientRegistry();
            String key = searchId.getText().trim();
            Patient found;
            if (method.getValue().startsWith("Binary")) {
                Patient[] sorted = arr.clone(); // binary search needs sorted IDs
                Arrays.sort(sorted, Comparator.comparing(Patient::getPatientID, String.CASE_INSENSITIVE_ORDER));
                found = model.tester().binarySearch(sorted, key);
            } else {
                found = model.tester().linearSearch(arr, key);
            }
            if (found == null) {
                Ui.info("No patient with ID " + key + ".");
            } else {
                patientTable.getSelectionModel().select(found);
                patientTable.scrollTo(found);
            }
        });
        Button loadCsv = new Button("Load CSV");
        loadCsv.setOnAction(e -> {
            List<String> problems = new ArrayList<>();
            int added = model.loadPatientsCsv(problems);
            String msg = "Loaded " + added + " new patients from " + AppModel.PATIENTS_CSV + ".";
            if (problems.isEmpty()) Ui.info(msg); else Ui.warn(msg + "\n\n" + Ui.summarize(problems));
        });
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        return new HBox(6, searchId, method, search, spacer, loadCsv);
    }

    // ---- waiting room ----
    // Every button here goes through VisitService, so the waiting room and visit statuses always agree.
    private VBox buildWaitingRoom() {
        Button toRoom = new Button("Send selected");
        toRoom.setOnAction(e -> {
            Patient p = patientTable.getSelectionModel().getSelectedItem();
            if (p == null) { Ui.info("Select a patient first."); return; }
            try {
                Visit visit = model.openVisit(p); // opens a WAITING visit, which queues the patient
                waitingLog.add(0, "+ " + visit.getVisitID() + " opened for " + p.getPatientID()
                        + " (level " + p.getTriageLevel() + ")");
            } catch (IllegalArgumentException ex) {
                Ui.info(ex.getMessage()); // already waiting, already has an open visit, or bad triage level
            }
        });
        Button allToRoom = new Button("Send all");
        allToRoom.setOnAction(e -> {
            int count = model.queueAllPatients(); // opens a visit for each one
            waitingLog.add(0, "+ queued " + count + " patient(s)");
            Ui.info(count + " patient(s) added to the waiting room.");
        });
        Button next = Ui.button("Call next patient", "btn-success");
        next.setOnAction(e -> {
            if (model.waitingVisits().isEmpty()) {
                waitingLog.add(0, "Waiting room is empty.");
                return;
            }
            Visit visit = model.assignNextWaiting(); // assigns staff, which takes them out of the waiting room
            if (visit == null) {
                Ui.warn("No staff member is free to take the next patient.");
                return;
            }
            Patient p = model.registry().getPatientByID(visit.getPatientID());
            String name = p == null ? "" : " " + p.getFirstName() + " " + p.getLastName();
            waitingLog.add(0, "> " + visit.getVisitID() + ": " + visit.getPatientID() + name
                    + " (level " + visit.getTriageLevel() + ") assigned to " + visit.getAssignedStaffID());
        });
        ListView<String> queueView = new ListView<>(queueData);
        ListView<String> logView = new ListView<>(waitingLog);
        logView.setPrefHeight(150);
        VBox right = new VBox(8, Ui.title("ER waiting room (next up first)"), waitingCount,
                new HBox(6, toRoom, allToRoom, next), queueView, Ui.title("Activity"), logView);
        VBox.setVgrow(queueView, Priority.ALWAYS);
        right.setPrefWidth(360);
        return right;
    }

    /** Shows the waiting room in the exact order patients will be called. */
    private void refreshQueue() {
        patientTable.refresh();
        EmergencyWaitingRoom room = model.waitingRoom();
        List<Patient> order = room.getQueueOrder();
        List<String> rows = new ArrayList<>();
        int position = 1;
        for (Patient p : order) {
            rows.add(position + ". [Level " + p.getTriageLevel() + "] " + p.getPatientID() + " - "
                    + p.getFirstName() + " " + p.getLastName() + " (" + p.getChiefComplaint() + ")");
            position++;
        }
        queueData.setAll(rows);
        waitingCount.setText("Patients waiting: " + order.size());
    }
}