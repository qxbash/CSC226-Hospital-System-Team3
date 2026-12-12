package gui;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import medical_action_tracking.EmergencyWaitingRoom;
import medical_action_tracking.TreatmentHistory;
import navigation.GraphLoader;
import navigation.HospitalGraph;
import patient_intake.Patient;
import patient_intake.PatientRegistry;
import persistence.PersistenceService;
import staff_assignment.StaffMember;
import staff_assignment.StaffRoster;
import triage_efficiency.EfficiencyTester;
import visit_workflow.Visit;
import visit_workflow.VisitService;

/** The data shared by every screen. Screens register a listener to redraw when it changes. */
public class AppModel {

    // Relative to the project folder that contains pom.xml
    public static final String PATIENTS_CSV = "data/patients.csv";
    public static final String STAFF_CSV = "data/staff.csv";
    public static final String LAYOUT_CSV = "data/hospital-layout.csv";
    public static final String SAVE_DIR = "data/save";
        private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /** What happened when the sample data was loaded. */
    public record LoadReport(int patients, int queued, int staff, int locations, int connections, List<String> problems) {

        public boolean ok() { return problems.isEmpty(); }

        /** One clear line for the status bar. */
        public String message() {
            if (ok()) {
                return "Sample data loaded: " + patients + " patients (" + queued + " in the waiting room), " + staff + " staff, "
                        + locations + " locations, " + connections + " connections.";
            }
            if (patients == 0 && staff == 0 && locations == 0) {
                return "Failed to load sample data: " + problems.get(0);
            }
            return "Sample data loaded with " + problems.size() + " problem(s): "
                    + patients + " patients, " + staff + " staff, " + locations + " locations.";
        }
    }

    // ---- model ----
    private final PatientRegistry registry = new PatientRegistry();
    private final EmergencyWaitingRoom waitingRoom = new EmergencyWaitingRoom();
    private final TreatmentHistory history = new TreatmentHistory();
    private final StaffRoster roster = new StaffRoster();
    private final EfficiencyTester tester = new EfficiencyTester();
    private HospitalGraph graph = new HospitalGraph();
    // Shares the same waiting room, roster and history, so visits show up on every screen
    private final VisitService visitService = new VisitService(waitingRoom, roster, history);

    // ---- observable views shared by more than one screen ----
    private final ObservableList<Patient> patientData = FXCollections.observableArrayList();
    private final ObservableList<StaffMember> staffData = FXCollections.observableArrayList();

    private final List<Runnable> listeners = new ArrayList<>();

    // ---- accessors ----
    public PatientRegistry registry() { return registry; }
    public EmergencyWaitingRoom waitingRoom() { return waitingRoom; }
    public TreatmentHistory history() { return history; }
    public StaffRoster roster() { return roster; }
    public EfficiencyTester tester() { return tester; }
    public HospitalGraph graph() { return graph; }
    public VisitService visitService() { return visitService; }
    public ObservableList<Patient> patientData() { return patientData; }
    public ObservableList<StaffMember> staffData() { return staffData; }

    // ---- change notification ----
    public void addListener(Runnable listener) { listeners.add(listener); }

    public void fireChanged() {
        for (Runnable r : listeners) r.run();
    }

    // =====================================================================
    // data loading
    // =====================================================================

    /** Loads patients, staff and the hospital map. Call once at startup. */
    public LoadReport loadAll() {
        List<String> problems = new ArrayList<>();
        int patients = loadPatientsCsv(problems);
        int queued = queueAllPatients();   // waiting room starts filled, same as the patient list
        int staff = loadStaffCsv(problems);
        loadGraph(problems);
        return new LoadReport(patients, queued, staff, graph.locationCount(), graph.connectionCount(), problems);
    }

    /** Adds every patient from patients.csv that is not already in the registry. */
    public int loadPatientsCsv(List<String> problems) {
        int added = 0;
        try {
            for (Patient p : PersistenceService.loadPatients(PATIENTS_CSV, problems)) {
                // skip patients already loaded (Load CSV can be pressed twice)
                if (registry.getPatientByID(p.getPatientID()) != null) continue;
                registry.addPatient(p);
                added++;
            }
        } catch (IOException ex) {
            problems.add(ex.getMessage());
        }
        refreshPatients();
        return added;
    }

    /** Adds every staff member from staff.csv. */
    public int loadStaffCsv(List<String> problems) {
        int added = 0;
        try {
            for (StaffMember m : PersistenceService.loadStaff(STAFF_CSV, problems)) {
                try {
                    // rejects duplicate IDs
                    roster.addStaff(m);
                    staffData.add(m);
                    added++;
                } catch (IllegalArgumentException ex) {
                    problems.add(ex.getMessage());
                }
            }
        } catch (IOException ex) {
            problems.add(ex.getMessage());
        }
        sortStaff();
        return added;
    }

    /** (Re)loads the hospital graph from data/hospital-layout.csv. */
    public void loadGraph(List<String> problems) {
        List<String> warnings = new ArrayList<>();
        try {
            graph = GraphLoader.load(LAYOUT_CSV, warnings);
        } catch (IOException ex) {
            problems.add(ex.getMessage());
            graph = new HospitalGraph();
        }
        problems.addAll(warnings);
        fireChanged();
    }

    /** Saves everything to data/save/ (one file per kind of data). Throws IOException if a file can't be written. */
    public void saveAll() throws IOException {
        PersistenceService.saveAll(SAVE_DIR, graph, registry, visitService, waitingRoom, roster, history);
    }

    // =====================================================================
    // actions the screens share
    // =====================================================================

    /** Adds a patient to the registry (throws IllegalArgumentException on a duplicate ID). */
    public void addPatient(Patient p) {
        registry.addPatient(p);
        refreshPatients();
    }

    /**
     * Registers a new patient and opens a WAITING visit for them through VisitService,
     * which also puts them in the waiting room.
     * Throws IllegalArgumentException (and changes nothing) on a duplicate ID or bad triage level.
     */
    public Visit registerPatient(Patient p) {
        registry.addPatient(p);                        // duplicate ID throws here, before anything changes
        try {
            Visit visit = visitService.createVisit(p); // queues the patient in the waiting room
            refreshPatients();
            return visit;
        } catch (IllegalArgumentException ex) {
            registry.removePatient(p.getPatientID());  // undo the registration so nothing changes
            throw ex;
        }
    }

    /**
     * Sends one registered patient to the waiting room by opening a WAITING visit through VisitService.
     * Throws IllegalArgumentException (and changes nothing) if they already have an open visit,
     * are already waiting, or have a bad triage level.
     */
    public Visit openVisit(Patient p) {
        Visit visit = visitService.createVisit(p);
        fireChanged();
        return visit;
    }

    /** Queues every registered patient that is not already waiting. Returns how many were added. */
    public int queueAllPatients() {
        int count = 0;
        for (Patient p : registry.getPatientRegistry()) {
            try {
                visitService.createVisit(p);
                count++;
            } catch (IllegalArgumentException ex) {
                // already waiting, already has an open visit, or bad triage level: skip
            }
        }
        if (count > 0) fireChanged();
        return count;
    }

    public boolean isQueued(String patientId) { return waitingRoom.isQueued(patientId); }

    /**
     * Assigns staff to the next WAITING visit (most urgent level first, oldest first) through VisitService,
     * which also takes the patient out of the waiting room.
     * Returns the visit, or null if nobody is waiting or no staff member qualifies for that visit.
     */
    public Visit assignNextWaiting() {
        List<Visit> waiting = waitingVisits();
        if (waiting.isEmpty()) return null;
        Visit next = waiting.get(0);
        return assignStaff(next) ? next : null;
    }

    /** The patient's open visit, or null if they have none. */
    public Visit findOpenVisit(String patientId) {
        return visitService.getOpenVisit(patientId);
    }

    /** Every WAITING visit, in the order patients will be called. */
    public List<Visit> waitingVisits() {
        List<Visit> visits = new ArrayList<>();
        for (int level = 1; level <= 4; level++) visits.addAll(visitService.getQueue(level));
        return visits;
    }

    /** VisitService picks the staff member. Returns false if the visit isn't WAITING or nobody qualifies. */
    public boolean assignStaff(Visit visit) {
        if (!visitService.assignStaff(visit)) return false;
        sortStaff(); // a workload changed, so re-sort the staff table (also redraws)
        return true;
    }

    /** Returns false if the visit isn't ASSIGNED. */
    public boolean completeVisit(Visit visit) {
        if (!visitService.completeVisit(visit)) return false;
        sortStaff();
        return true;
    }

    /** Throws IllegalArgumentException if the visit isn't ASSIGNED. */
    public void recordCareAction(Visit visit, String treatment) {
        visitService.recordCareAction(visit, treatment, LocalDateTime.now().format(TIMESTAMP));
        fireChanged();
    }
    /** Most senior first, then lightest load, mirroring displayRoster(). */
    public void sortStaff() {
        FXCollections.sort(staffData, Comparator
                .comparing(StaffMember::getSeniority).reversed()
                .thenComparing(StaffMember::compareTo));
        fireChanged();
    }

    private void refreshPatients() {
        patientData.setAll(registry.getPatientRegistry());
        fireChanged();
    }
}