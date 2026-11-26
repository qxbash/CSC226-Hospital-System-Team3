package gui;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.stream.Collectors;

import javafx.application.Application;
import javafx.application.Platform;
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
import navigation.GraphLoader;
import navigation.HospitalGraph;
import patient_intake.Patient;
import patient_intake.PatientRegistry;
import staff_assignment.Seniority;
import staff_assignment.StaffMember;
import staff_assignment.StaffRoster;
import triage_efficiency.EfficiencyTester;

/** JavaFX front end for the Hospital/ER Simulator. */
public class HospitalApp extends Application {

    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    // Data files (relative to the project folder that contains pom.xml)
    private static final String PATIENTS_CSV = "data/patients.csv";
    private static final String STAFF_CSV = "data/staff.csv";
    private static final String LAYOUT_CSV = "data/hospital-layout.csv";

    // ---- model ----
    private final PatientRegistry registry = new PatientRegistry();
    private final EmergencyWaitingRoom waitingRoom = new EmergencyWaitingRoom();
    private final TreatmentHistory history = new TreatmentHistory();
    private final StaffRoster roster = new StaffRoster();
    private final EfficiencyTester tester = new EfficiencyTester();
    private final Set<String> queuedIds = new HashSet<>(); // patients currently in the waiting room
    private HospitalGraph graph = new HospitalGraph();

    // ---- observable views of the model ----
    private final ObservableList<Patient> patientData = FXCollections.observableArrayList();
    private final ObservableList<String> queueData = FXCollections.observableArrayList();
    private final ObservableList<String> waitingLog = FXCollections.observableArrayList();
    private final ObservableList<String> historyData = FXCollections.observableArrayList();
    private final ObservableList<StaffMember> staffData = FXCollections.observableArrayList();
    private final ObservableList<String> staffLog = FXCollections.observableArrayList();
    private final ObservableList<MapRow> mapData = FXCollections.observableArrayList();

    private TableView<Patient> patientTable;
    private TableView<StaffMember> staffTable;
    private final Label waitingCount = new Label();
    private final Label mapSummary = new Label();
    private final Label statusBar = new Label();

    /** One row of the hospital map table. */
    private record MapRow(String location, int connections, String neighbors) { }

    @Override
    public void start(Stage stage) {
        // Load everything from data/ BEFORE building the screens, so it shows up on launch.
        List<String> problems = new ArrayList<>();
        loadPatientsCsv(problems);
        loadStaffCsv(problems);
        loadGraph(problems);

        TabPane tabs = new TabPane(
                tab("Patients & Waiting Room", buildPatientsTab()),
                tab("Treatment History", buildHistoryTab()),
                tab("Staff Assignment", buildStaffTab()),
                tab("Hospital Map", buildMapTab()));

        statusBar.setPadding(new Insets(6, 12, 6, 12));
        BorderPane root = new BorderPane(tabs);
        root.setBottom(statusBar);
        updateStatus();

        stage.setTitle("CSC226 Hospital / ER Simulator");
        stage.setScene(new Scene(root, 1100, 680));
        stage.show();

        if (!problems.isEmpty()) {
            Platform.runLater(() -> warn(summarize(problems)));
        }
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
        patientTable.getColumns().add(strCol("Stage", p -> p.getCurrentStage()));
        patientTable.getColumns().add(strCol("Room", p -> p.getAssignedRoom()));
        patientTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        // ---- patient intake form ----
        TextField id = field("Patient ID"), first = field("First"), last = field("Last");
        TextField age = field("Age"), complaint = field("Complaint"), insurance = field("Insurance ID");
        for (TextField f : new TextField[]{id, first, last, age, complaint, insurance}) f.setPrefWidth(110);
        age.setPrefWidth(60);
        Spinner<Integer> triage = new Spinner<>(1, 4, 3);
        triage.setPrefWidth(70);
        CheckBox autoQueue = new CheckBox("Add to waiting room");
        autoQueue.setSelected(true);
        Button add = new Button("Add patient");
        add.setOnAction(e -> {
            try {
                if (id.getText().isBlank() || first.getText().isBlank())
                    throw new IllegalArgumentException("Patient ID and first name are required.");
                int ageValue = Integer.parseInt(age.getText().trim());
                if (ageValue < 0 || ageValue > 120)
                    throw new IllegalArgumentException("Age must be between 0 and 120.");
                Patient p = new Patient(id.getText().trim(), first.getText().trim(), last.getText().trim(),
                        ageValue, complaint.getText().trim(), triage.getValue(),
                        "Waiting", "Unassigned", LocalDateTime.now().getHour(), insurance.getText().trim());
                registry.addPatient(p); // rejects duplicate IDs
                refreshPatients();
                if (autoQueue.isSelected()) {
                    tryQueue(p);
                    refreshQueue();
                }
                for (TextField f : new TextField[]{id, first, last, age, complaint, insurance}) f.clear();
            } catch (NumberFormatException ex) {
                error("Age must be a whole number.");
            } catch (IllegalArgumentException ex) {
                error(ex.getMessage());
            }
        });
        FlowPane form = new FlowPane(6, 6, id, first, last, age, complaint, insurance,
                new Label("Triage"), triage, autoQueue, add);

        // ---- search ----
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
        loadCsv.setOnAction(e -> {
            List<String> problems = new ArrayList<>();
            int added = loadPatientsCsv(problems);
            String msg = "Loaded " + added + " new patients from " + PATIENTS_CSV + ".";
            if (problems.isEmpty()) info(msg); else warn(msg + "\n\n" + summarize(problems));
        });
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox searchBar = new HBox(6, searchId, method, search, spacer, loadCsv);

        VBox left = new VBox(8, new Label("Patient registry"), searchBar, patientTable, form);
        VBox.setVgrow(patientTable, Priority.ALWAYS);

        // ---- waiting room ----
        Button toRoom = new Button("Send selected");
        toRoom.setOnAction(e -> {
            Patient p = patientTable.getSelectionModel().getSelectedItem();
            if (p == null) { info("Select a patient first."); return; }
            if (queuedIds.contains(p.getPatientID())) { info(p.getPatientID() + " is already in the waiting room."); return; }
            if (!tryQueue(p)) error("Invalid triage level (must be 1-4).");
            refreshQueue();
        });
        Button allToRoom = new Button("Send all");
        allToRoom.setOnAction(e -> {
            int count = 0;
            for (Patient p : registry.getPatientRegistry()) if (tryQueue(p)) count++;
            refreshQueue();
            info(count + " patient(s) added to the waiting room.");
        });
        Button next = new Button("Call next patient");
        next.setOnAction(e -> {
            Patient p = waitingRoom.nextPatient();
            if (p == null) {
                waitingLog.add(0, "Waiting room is empty.");
            } else {
                queuedIds.remove(p.getPatientID());
                waitingLog.add(0, "> serving " + p.getPatientID() + " " + p.getFirstName() + " "
                        + p.getLastName() + " (level " + p.getTriageLevel() + ")");
            }
            refreshQueue();
        });
        ListView<String> queueView = new ListView<>(queueData);
        ListView<String> logView = new ListView<>(waitingLog);
        logView.setPrefHeight(150);
        VBox right = new VBox(8, new Label("ER waiting room (next up first)"), waitingCount,
                new HBox(6, toRoom, allToRoom, next), queueView, new Label("Activity"), logView);
        VBox.setVgrow(queueView, Priority.ALWAYS);
        right.setPrefWidth(360);
        refreshQueue();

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
            if (sid.getText().isBlank() || sname.getText().isBlank() || slevel.getValue() == null) {
                error("Enter a staff ID, name and seniority.");
                return;
            }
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
                new FlowPane(6, 6, sid, sname, slevel, addStaff),
                new FlowPane(6, 6, pid, treatment, new Label("Requires at least"), required, assign),
                new HBox(6, release, undo),
                new Label("Activity"), log);
        VBox.setVgrow(staffTable, Priority.ALWAYS);
        log.setPrefHeight(120);
        root.setPadding(new Insets(12));
        sortStaff();
        return root;
    }

    // =====================================================================
    // Tab 4: hospital map (graph proof)
    // =====================================================================
    private Pane buildMapTab() {
        TableView<MapRow> mapTable = new TableView<>(mapData);
        mapTable.getColumns().add(strCol("Location", MapRow::location));
        mapTable.getColumns().add(intCol("Connections", MapRow::connections));
        mapTable.getColumns().add(strCol("Connects to (distance)", MapRow::neighbors));
        mapTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        mapSummary.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");
        Button reload = new Button("Reload hospital layout");
        reload.setOnAction(e -> {
            List<String> problems = new ArrayList<>();
            loadGraph(problems);
            if (!problems.isEmpty()) warn(summarize(problems));
        });

        VBox root = new VBox(8, new Label("Hospital map (loaded from " + LAYOUT_CSV + ")"),
                mapSummary, mapTable, reload);
        VBox.setVgrow(mapTable, Priority.ALWAYS);
        root.setPadding(new Insets(12));
        return root;
    }

    // =====================================================================
    // data loading
    // =====================================================================

    /** Adds every patient from patients.csv that is not already in the registry. */
    private int loadPatientsCsv(List<String> problems) {
        List<String> lines;
        try {
            lines = Files.readAllLines(Path.of(PATIENTS_CSV));
        } catch (IOException ex) {
            problems.add("Could not read " + PATIENTS_CSV + " (run from the folder that contains pom.xml).");
            return 0;
        }
        int added = 0;
        for (int i = 1; i < lines.size(); i++) { // line 0 is the header
            String line = lines.get(i).strip();
            if (line.isEmpty()) continue;
            try {
                String[] c = line.split(",", -1);
                if (c.length < 9) throw new IllegalArgumentException("expected 9 columns");
                String pid = c[0].strip();
                if (registry.getPatientByID(pid) != null) continue;
                String[] name = c[1].strip().split("\\s+", 2);
                registry.addPatient(new Patient(pid, name[0], name.length > 1 ? name[1] : "",
                        Integer.parseInt(c[2].strip()), c[3].strip(), Integer.parseInt(c[4].strip()),
                        c[5].strip(), c[6].strip(), Integer.parseInt(c[7].strip()), c[8].strip()));
                added++;
            } catch (RuntimeException ex) {
                problems.add(PATIENTS_CSV + " line " + (i + 1) + " skipped: " + ex.getMessage());
            }
        }
        refreshPatients();
        return added;
    }

    /** Adds every staff member from staff.csv (columns: staffId,name,seniority,caseLoad). */
    private int loadStaffCsv(List<String> problems) {
        List<String> lines;
        try {
            lines = Files.readAllLines(Path.of(STAFF_CSV));
        } catch (IOException ex) {
            problems.add("Could not read " + STAFF_CSV + " (run from the folder that contains pom.xml).");
            return 0;
        }
        int added = 0;
        for (int i = 1; i < lines.size(); i++) {
            String line = lines.get(i).strip();
            if (line.isEmpty()) continue;
            try {
                String[] c = line.split(",", -1);
                if (c.length < 3) throw new IllegalArgumentException("expected staffId,name,seniority,caseLoad");
                StaffMember m = new StaffMember(c[0].strip(), c[1].strip(),
                        Seniority.valueOf(c[2].strip().toUpperCase()));
                roster.addStaff(m);   // rejects duplicate IDs
                staffData.add(m);
                added++;
            } catch (RuntimeException ex) {
                problems.add(STAFF_CSV + " line " + (i + 1) + " skipped: " + ex.getMessage());
            }
        }
        return added;
    }

    /** (Re)loads the hospital graph and refreshes the map table and counts. */
    private void loadGraph(List<String> problems) {
        List<String> warnings = new ArrayList<>();
        try {
            graph = GraphLoader.load(LAYOUT_CSV, warnings);
        } catch (IOException ex) {
            problems.add(ex.getMessage());
            graph = new HospitalGraph();
        }
        problems.addAll(warnings);

        List<MapRow> rows = new ArrayList<>();
        for (String location : graph.getLocations()) {
            List<HospitalGraph.Edge> edges = graph.getNeighbors(location);
            String text = edges.stream()
                    .map(edge -> edge.to() + " (" + edge.weight() + ")")
                    .collect(Collectors.joining(", "));
            rows.add(new MapRow(location, edges.size(), text));
        }
        mapData.setAll(rows);
        mapSummary.setText("Locations: " + graph.locationCount()
                + "     Connections: " + graph.connectionCount());
        updateStatus();
    }

    // =====================================================================
    // helpers
    // =====================================================================

    /** Puts a patient in the waiting room. Returns false if already queued or the triage level is invalid. */
    private boolean tryQueue(Patient p) {
        if (queuedIds.contains(p.getPatientID())) return false;
        if (!waitingRoom.addPatient(p)) return false;
        queuedIds.add(p.getPatientID());
        waitingLog.add(0, "+ queued " + p.getPatientID() + " (level " + p.getTriageLevel() + ")");
        return true;
    }

    private void refreshPatients() {
        patientData.setAll(registry.getPatientRegistry());
        updateStatus();
    }

    /** Shows the waiting room in the exact order patients will be called. */
    private void refreshQueue() {
        List<Patient> order = waitingRoom.getQueueOrder();
        List<String> rows = new ArrayList<>();
        int position = 1;
        for (Patient p : order) {
            rows.add(position + ". [Level " + p.getTriageLevel() + "] " + p.getPatientID() + " - "
                    + p.getFirstName() + " " + p.getLastName() + " (" + p.getChiefComplaint() + ")");
            position++;
        }
        queueData.setAll(rows);
        waitingCount.setText("Patients waiting: " + order.size());
        updateStatus();
    }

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
        updateStatus();
    }

    private void updateStatus() {
        statusBar.setText("Patients: " + registry.getPatientRegistry().length
                + "   |   Waiting: " + waitingRoom.size()
                + "   |   Staff: " + roster.size()
                + "   |   Hospital map: " + graph.locationCount() + " locations, "
                + graph.connectionCount() + " connections");
    }

    private static String summarize(List<String> problems) {
        int limit = 8;
        String text = problems.stream().limit(limit).collect(Collectors.joining("\n"));
        if (problems.size() > limit) text += "\n...and " + (problems.size() - limit) + " more.";
        return text;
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

    private static void warn(String msg) { new Alert(Alert.AlertType.WARNING, msg).showAndWait(); }

    private static void error(String msg) { new Alert(Alert.AlertType.ERROR, msg).showAndWait(); }

    public static void main(String[] args) { launch(args); }
}