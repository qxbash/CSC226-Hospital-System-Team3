package gui;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Comparator;
import java.util.NoSuchElementException;

import javafx.application.Application;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;

import medical_action_tracking.EmergencyWaitingRoom;
import medical_action_tracking.TreatmentHistory;
import patient_intake.Patient;
import patient_intake.PatientRegistry;
import staff_assignment.Seniority;
import staff_assignment.StaffMember;
import staff_assignment.StaffRoster;
import triage_efficiency.EfficiencyTester;

/** JavaFX front end for the Hospital/ER Simulator (Weeks 1-4). */
public class HospitalApp extends Application {

    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    // ---- model (your existing classes) ----
    private final PatientRegistry registry = new PatientRegistry();
    private final EmergencyWaitingRoom waitingRoom = new EmergencyWaitingRoom();
    private final TreatmentHistory history = new TreatmentHistory();
    private final StaffRoster roster = new StaffRoster();
    private final EfficiencyTester tester = new EfficiencyTester();

    // ---- observable views of the model ----
    private final ObservableList<Patient> patientData = FXCollections.observableArrayList();
    private final ObservableList<String> waitingLog = FXCollections.observableArrayList();
    private final ObservableList<String> historyData = FXCollections.observableArrayList();
    private final ObservableList<StaffMember> staffData = FXCollections.observableArrayList();
    private final ObservableList<String> staffLog = FXCollections.observableArrayList();

    private TableView<Patient> patientTable;
    private TableView<StaffMember> staffTable;
    private Label waitingCount;

    @Override
    public void start(Stage stage) {
        seedSampleData();

        TabPane tabs = new TabPane(
                tab("Patients & Waiting Room", buildPatientsTab()),
                tab("Treatment History", buildHistoryTab()),
                tab("Staff Assignment", buildStaffTab()));

        stage.setTitle("CSC226 Hospital / ER Simulator");
        stage.setScene(new Scene(tabs, 1050, 650));
        stage.show();
    }

    // =====================================================================
    // Tab 1: patients + waiting room
    // =====================================================================
    private Pane buildPatientsTab() {
        patientTable = new TableView<>(patientData);
        patientTable.getColumns().add(strCol("ID", p -> p.getPatientID()));
        patientTable.getColumns().add(strCol("First", p -> p.getFirstName()));
        patientTable.getColumns().add(strCol("Last", p -> p.getLastName()));
        patientTable.getColumns().add(intCol("Age", p -> p.getAge()));
        patientTable.getColumns().add(strCol("Complaint", p -> p.getChiefComplaint()));
        patientTable.getColumns().add(intCol("Triage", p -> p.getTriageLevel()));
        patientTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        // add-patient form
        TextField id = field("P001"), first = field("First"), last = field("Last");
        TextField age = field("Age"), complaint = field("Complaint"), insurance = field("Insurance ID");
        Spinner<Integer> triage = new Spinner<>(1, 4, 3);
        triage.setPrefWidth(70);
        Button add = new Button("Add patient");
        add.setOnAction(e -> {
            try {
                Patient p = new Patient(id.getText().trim(), first.getText().trim(), last.getText().trim(),
                        Integer.parseInt(age.getText().trim()), complaint.getText().trim(), triage.getValue(),
                        "Waiting", "ER-001", LocalDateTime.now().getHour(), insurance.getText().trim());
                if (p.getPatientID().isEmpty()) throw new IllegalArgumentException("Patient ID is required.");
                if (registry.getPatientByID(p.getPatientID()) != null)
                    throw new IllegalArgumentException("Patient ID already exists.");
                registry.addPatient(p);
                refreshPatients();
                for (TextField f : new TextField[]{id, first, last, age, complaint, insurance}) f.clear();
            } catch (NumberFormatException ex) {
                error("Age must be a whole number.");
            } catch (IllegalArgumentException ex) {
                error(ex.getMessage());
            }
        });
        HBox form = new HBox(6, id, first, last, age, complaint, insurance, new Label("Triage"), triage, add);

        // search
        TextField searchId = field("Search by ID");
        ComboBox<String> method = new ComboBox<>(FXCollections.observableArrayList("Linear search", "Binary search"));
        method.getSelectionModel().selectFirst();
        Button search = new Button("Search");
        search.setOnAction(e -> {
            Patient[] arr = registry.getPatientRegistry();
            String key = searchId.getText().trim();
            Patient found;
            if (method.getValue().startsWith("Binary")) {
                Patient[] sorted = arr.clone(); // binary search needs sorted IDs
                Arrays.sort(sorted, Comparator.comparing(Patient::getPatientID));
                found = tester.binarySearch(sorted, key);
            } else {
                found = tester.linearSearch(arr, key);
            }
            if (found == null) {
                info("No patient with ID " + key + ".");
            } else {
                patientTable.getSelectionModel().select(found);
                patientTable.scrollTo(found);
            }
        });
        Button loadCsv = new Button("Load CSV");
        loadCsv.setOnAction(e -> loadCsv());
        HBox searchBar = new HBox(6, searchId, method, search, new Region(), loadCsv);
        HBox.setHgrow(searchBar.getChildren().get(3), Priority.ALWAYS);

        VBox left = new VBox(8, new Label("Patient registry"), searchBar, patientTable, form);
        VBox.setVgrow(patientTable, Priority.ALWAYS);

        // waiting room
        waitingCount = new Label();
        Button toRoom = new Button("Send selected to waiting room");
        toRoom.setOnAction(e -> {
            Patient p = patientTable.getSelectionModel().getSelectedItem();
            if (p == null) { info("Select a patient first."); return; }
            if (waitingRoom.addPatient(p)) {
                waitingLog.add(0, "+ queued " + p.getPatientID() + " (level " + p.getTriageLevel() + ")");
            } else {
                error("Invalid triage level (must be 1-4).");
            }
            updateWaitingCount();
        });
        Button next = new Button("Call next patient");
        next.setOnAction(e -> {
            Patient p = waitingRoom.nextPatient();
            waitingLog.add(0, p == null ? "Waiting room is empty."
                    : "> serving " + p.getPatientID() + " " + p.getFirstName() + " " + p.getLastName()
                      + " (level " + p.getTriageLevel() + ")");
            updateWaitingCount();
        });
        updateWaitingCount();
        ListView<String> logView = new ListView<>(waitingLog);
        VBox right = new VBox(8, new Label("ER waiting room"), waitingCount, toRoom, next, logView);
        VBox.setVgrow(logView, Priority.ALWAYS);
        right.setPrefWidth(300);

        HBox root = new HBox(12, left, right);
        HBox.setHgrow(left, Priority.ALWAYS);
        root.setPadding(new Insets(12));
        return root;
    }

    // =====================================================================
    // Tab 2: treatment history (stack)
    // =====================================================================
    private Pane buildHistoryTab() {
        TextField pid = field("Patient ID"), treatment = field("Treatment");
        Button record = new Button("Record treatment");
        record.setOnAction(e -> {
            if (pid.getText().isBlank() || treatment.getText().isBlank()) { error("Enter a patient ID and treatment."); return; }
            history.addTreatment(pid.getText().trim(), treatment.getText().trim(), LocalDateTime.now().format(TS));
            refreshHistory();
            treatment.clear();
        });
        Button undo = new Button("Undo last action");
        undo.setOnAction(e -> {
            if (history.undoLastAction() == null) info("Nothing to undo.");
            refreshHistory();
        });
        ListView<String> list = new ListView<>(historyData);
        VBox root = new VBox(8, new Label("Hospital-wide log (newest first)"),
                new HBox(6, pid, treatment, record, undo), list);
        VBox.setVgrow(list, Priority.ALWAYS);
        root.setPadding(new Insets(12));
        refreshHistory();
        return root;
    }

    // =====================================================================
    // Tab 3: staff roster (TreeMap / TreeSet)
    // =====================================================================
    private Pane buildStaffTab() {
        staffTable = new TableView<>(staffData);
        staffTable.getColumns().add(strCol("Staff ID", StaffMember::getStaffId));
        staffTable.getColumns().add(strCol("Name", StaffMember::getName));
        staffTable.getColumns().add(strCol("Seniority", s -> s.getSeniority().toString()));
        staffTable.getColumns().add(intCol("Case load", StaffMember::getCaseLoad));
        staffTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        // add staff
        TextField sid = field("Staff ID"), sname = field("Name");
        ComboBox<Seniority> slevel = new ComboBox<>(FXCollections.observableArrayList(Seniority.values()));
        slevel.getSelectionModel().select(Seniority.NURSE);
        Button addStaff = new Button("Add staff");
        addStaff.setOnAction(e -> {
            try {
                StaffMember m = new StaffMember(sid.getText().trim(), sname.getText().trim(), slevel.getValue());
                roster.addStaff(m);
                staffData.add(m);
                sid.clear(); sname.clear();
                sortStaff();
            } catch (IllegalArgumentException ex) {
                error(ex.getMessage());
            }
        });

        // assign case
        TextField pid = field("Patient ID"), treatment = field("Treatment");
        ComboBox<Seniority> required = new ComboBox<>(FXCollections.observableArrayList(Seniority.values()));
        required.getSelectionModel().select(Seniority.NURSE);
        Button assign = new Button("Assign case");
        assign.setOnAction(e -> {
            if (pid.getText().isBlank() || treatment.getText().isBlank()) { error("Enter a patient ID and treatment."); return; }
            try {
                StaffMember m = roster.assignTreatment(pid.getText().trim(), treatment.getText().trim(),
                        LocalDateTime.now().format(TS), required.getValue());
                staffLog.add(0, pid.getText().trim() + " " + treatment.getText().trim() + " -> " + m.getName());
                sortStaff();
            } catch (NoSuchElementException ex) {
                error(ex.getMessage());
            }
        });
        Button release = new Button("Release selected (finish case)");
        release.setOnAction(e -> {
            StaffMember m = staffTable.getSelectionModel().getSelectedItem();
            if (m == null) { info("Select a staff member first."); return; }
            roster.release(m);
            staffLog.add(0, "released one case from " + m.getName());
            sortStaff();
        });
        Button undo = new Button("Undo last assignment");
        undo.setOnAction(e -> {
            StaffMember m = roster.undoLastAssignment();
            if (m == null) { info("Nothing to undo."); return; }
            staffLog.add(0, "undid last assignment (" + m.getName() + ")");
            sortStaff();
        });

        ListView<String> log = new ListView<>(staffLog);
        VBox root = new VBox(8,
                new Label("Staff roster"), staffTable,
                new HBox(6, sid, sname, slevel, addStaff),
                new HBox(6, pid, treatment, new Label("Requires at least"), required, assign),
                new HBox(6, release, undo),
                new Label("Activity"), log);
        VBox.setVgrow(staffTable, Priority.ALWAYS);
        log.setPrefHeight(120);
        root.setPadding(new Insets(12));
        sortStaff();
        return root;
    }

    // =====================================================================
    // helpers
    // =====================================================================
    private void seedSampleData() {
        registry.addPatient(new Patient("P001", "John", "Smith", 45, "Chest Pain", 1, "Admission", "ER-101", 8, "INS-12345"));
        registry.addPatient(new Patient("P002", "Mary", "Johnson", 32, "Headache", 3, "Admission", "ER-102", 9, "INS-23456"));
        registry.addPatient(new Patient("P003", "Robert", "Williams", 67, "Abdominal Pain", 2, "Triage", "ER-103", 10, "INS-34567"));
        refreshPatients();

        StaffMember[] seed = {
                new StaffMember("T1", "Tina Tech", Seniority.TECH),
                new StaffMember("N1", "Nora Nurse", Seniority.NURSE),
                new StaffMember("N2", "Ned Nurse", Seniority.NURSE),
                new StaffMember("R1", "Riley Resident", Seniority.RESIDENT),
                new StaffMember("A1", "Dr. Avery Attending", Seniority.ATTENDING)};
        for (StaffMember m : seed) { roster.addStaff(m); staffData.add(m); }
    }

    private void loadCsv() {
        try {
            var lines = Files.readAllLines(Path.of("src/main/java/patient_intake/patients.csv"));
            int added = 0;
            for (String line : lines.subList(1, lines.size())) {
                String[] c = line.split(",");
                if (registry.getPatientByID(c[0]) != null) continue;
                String[] name = c[1].split(" ");
                registry.addPatient(new Patient(c[0], name[0], name.length > 1 ? name[1] : "",
                        Integer.parseInt(c[2]), c[3], Integer.parseInt(c[4]), c[5], c[6],
                        Integer.parseInt(c[7]), c[8]));
                added++;
            }
            refreshPatients();
            info("Loaded " + added + " new patients.");
        } catch (IOException | RuntimeException ex) {
            error("Could not read patients.csv: " + ex.getMessage()
                    + "\n(Run from the project folder that contains pom.xml.)");
        }
    }

    private void refreshPatients() { patientData.setAll(registry.getPatientRegistry()); }

    private void updateWaitingCount() { waitingCount.setText("Patients waiting: " + waitingRoom.size()); }

    private void refreshHistory() {
        String s = history.displayHistory();            // "[a, b, c]" newest first
        String inner = s.substring(1, s.length() - 1);
        historyData.setAll(inner.isEmpty() ? new String[0] : inner.split(", "));
    }

    /** Most senior first, then lightest load, mirroring displayRoster(). */
    private void sortStaff() {
        FXCollections.sort(staffData, Comparator
                .comparing(StaffMember::getSeniority).reversed()
                .thenComparing(StaffMember::compareTo));
        staffTable.refresh();
    }

    private static TextField field(String prompt) {
        TextField f = new TextField();
        f.setPromptText(prompt);
        return f;
    }

    private static Tab tab(String title, Pane content) {
        Tab t = new Tab(title, content);
        t.setClosable(false);
        return t;
    }

    private static <T> TableColumn<T, String> strCol(String title, java.util.function.Function<T, String> f) {
        TableColumn<T, String> c = new TableColumn<>(title);
        c.setCellValueFactory(d -> new SimpleStringProperty(f.apply(d.getValue())));
        return c;
    }

    private static <T> TableColumn<T, Number> intCol(String title, java.util.function.ToIntFunction<T> f) {
        TableColumn<T, Number> c = new TableColumn<>(title);
        c.setCellValueFactory(d -> new SimpleIntegerProperty(f.applyAsInt(d.getValue())));
        return c;
    }

    private static void info(String msg) { new Alert(Alert.AlertType.INFORMATION, msg).showAndWait(); }

    private static void error(String msg) { new Alert(Alert.AlertType.ERROR, msg).showAndWait(); }

    public static void main(String[] args) { launch(args); }
}