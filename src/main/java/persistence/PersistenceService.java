package persistence;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import medical_action_tracking.EmergencyWaitingRoom;
import medical_action_tracking.TreatmentHistory;
import medical_action_tracking.TreatmentRecord;
import navigation.GraphLoader;
import navigation.HospitalGraph;
import patient_intake.Patient;
import patient_intake.PatientRegistry;
import staff_assignment.Seniority;
import staff_assignment.StaffMember;
import staff_assignment.StaffRoster;
import visit_workflow.Visit;
import visit_workflow.VisitService;
import visit_workflow.VisitStatus;

// Reads the sample patients and staff CSV files so the GUI doesn't have to, saves all state (saveAll)
// and loads a save back into a brand-new set of objects (loadAll).
// Bad lines are skipped and described in the warnings list instead of stopping the load.
public class PersistenceService {

    //private constructor so people cant make PersistenceService objects
    private PersistenceService() { }

    // Reads patients.csv (patientID,name,age,chiefComplaint,triageLevel,currentStage,assignedRoom,arrivalHour,insuranceID)
    // Throws IOException if the file can't be read.
    public static List<Patient> loadPatients(String location, List<String> warnings) throws IOException {
        List<Patient> patients = new ArrayList<>();
        for (String[] c : readRows(location, 9, warnings)) {
            try {
                // the CSV has one name column, Patient wants first and last
                String[] name = c[1].split("\\s+", 2);
                String last = name.length > 1 ? name[1] : "";
                patients.add(new Patient(c[0], name[0], last,
                        Integer.parseInt(c[2]), c[3], Integer.parseInt(c[4]),
                        c[5], c[6], Integer.parseInt(c[7]), c[8]));
            } catch (NumberFormatException error) {
                warnings.add(location + ": skipped " + c[0] + ", a number column is not a whole number");
            } catch (IllegalArgumentException error) {
                warnings.add(location + ": skipped " + c[0] + ", " + error.getMessage());
            }
        }
        return patients;
    }

    // Reads staff.csv (staffId,name,seniority,caseLoad)
    // Throws IOException if the file can't be read.
    public static List<StaffMember> loadStaff(String location, List<String> warnings) throws IOException {
        List<StaffMember> staff = new ArrayList<>();
        for (String[] c : readRows(location, 3, warnings)) {
            Seniority level;
            try {
                // valueOf turns the text "NURSE" into Seniority.NURSE
                level = Seniority.valueOf(c[2].toUpperCase());
            } catch (IllegalArgumentException error) {
                warnings.add(location + ": skipped " + c[0] + ", unknown seniority \"" + c[2] + "\"");
                continue;
            }
            // caseLoad is optional (0 if missing); a save uses it to bring back each workload (issue #47)
            int load = 0;
            if (c.length > 3 && !c[3].isEmpty()) {
                try {
                    load = Integer.parseInt(c[3]);
                } catch (NumberFormatException error) {
                    load = -1;
                }
                if (load < 0) {
                    warnings.add(location + ": skipped " + c[0] + ", caseLoad \"" + c[3] + "\" is not a whole number of 0 or more");
                    continue;
                }
            }
            staff.add(new StaffMember(c[0], c[1], level, load));
        }
        return staff;
    }

    // Saves the waiting room to waiting_queue.csv (lane,position,patientID).
    // lane is the triage level (1-4) and position is the patient's place in that lane (1 = called first),
    // so the exact order can be rebuilt after a restart. Issue #14.
    public static void saveWaitingQueue(String location, EmergencyWaitingRoom room) throws IOException {
        List<String> lines = new ArrayList<>();
        lines.add("lane,position,patientID");
        int[] nextPosition = new int[5]; // index 1-4 = next position in each lane
        for (Patient p : room.getQueueOrder()) { // already in call order: lane 1 first, oldest first
            int lane = p.getTriageLevel();
            nextPosition[lane]++;
            lines.add(lane + "," + nextPosition[lane] + "," + p.getPatientID());
        }
        writeSafely(Path.of(location), lines);
    }

    // Rebuilds a waiting room from waiting_queue.csv. Patients are looked up in the registry by ID.
    // Rows are sorted by lane, then position, before queueing, so the order comes from the file's
    // numbers and not from the order of the lines or of patients.csv.
    public static EmergencyWaitingRoom loadWaitingQueue(String location, PatientRegistry registry,
                                                        List<String> warnings) throws IOException {
        List<int[]> order = new ArrayList<>();       // {lane, position, row index}
        List<String> ids = new ArrayList<>();
        for (String[] c : readRows(location, 3, warnings)) {
            try {
                order.add(new int[] {Integer.parseInt(c[0]), Integer.parseInt(c[1]), ids.size()});
                ids.add(c[2]);
            } catch (NumberFormatException error) {
                warnings.add(location + ": skipped " + c[2] + ", lane or position is not a whole number");
            }
        }
        order.sort(Comparator.comparingInt((int[] r) -> r[0]).thenComparingInt(r -> r[1]));

        EmergencyWaitingRoom room = new EmergencyWaitingRoom();
        for (int[] row : order) {
            String id = ids.get(row[2]);
            Patient p = registry.getPatientByID(id);
            if (p == null) {
                warnings.add(location + ": skipped " + id + ", no patient with that ID");
            } else if (!room.addPatient(p)) {
                warnings.add(location + ": skipped " + id + ", already queued or bad triage level");
            }
        }
        return room;
    }

    // =====================================================================
    // Save all state (issue #46)
    // =====================================================================

    // File names inside the save folder. #47 (reload) reads these same names.
    public static final String GRAPH_FILE = "graph.csv";
    public static final String PATIENTS_FILE = "patients.csv";
    public static final String VISITS_FILE = "visits.csv";
    public static final String QUEUE_FILE = "waiting_queue.csv";
    public static final String STAFF_FILE = "staff.csv";
    public static final String ASSIGNMENTS_FILE = "assignments.csv";
    public static final String HISTORY_FILE = "treatment_history.csv";

    // Saves every kind of data to its own file in folder (a relative path like "data/save").
    // Each file is written safely: to a temp file first, then moved over the old one,
    // so a crash halfway through never leaves a half-written file behind.
    public static void saveAll(String folder, HospitalGraph graph, PatientRegistry registry,
                               VisitService visits, EmergencyWaitingRoom room,
                               StaffRoster roster, TreatmentHistory history) throws IOException {
        Path dir = Path.of(folder);
        saveGraph(dir.resolve(GRAPH_FILE), graph);
        savePatients(dir.resolve(PATIENTS_FILE), registry);
        saveVisits(dir.resolve(VISITS_FILE), visits);
        saveWaitingQueue(dir.resolve(QUEUE_FILE).toString(), room);
        saveStaff(dir.resolve(STAFF_FILE), roster);
        saveAssignments(dir.resolve(ASSIGNMENTS_FILE), visits);
        saveHistory(dir.resolve(HISTORY_FILE), history);
    }

    // graph.csv (from,to,weight), same format as hospital-layout.csv so GraphLoader.load can read it back.
    // Each connection is stored twice inside the graph (once per direction) but written once.
    private static void saveGraph(Path file, HospitalGraph graph) throws IOException {
        List<String> lines = new ArrayList<>();
        lines.add("from,to,weight");
        Set<String> written = new HashSet<>();
        for (String from : graph.getLocations()) {
            for (HospitalGraph.Edge edge : graph.getNeighbors(from)) {
                // skip the reverse copy of a connection that was already written
                if (written.contains(edge.to() + "\n" + from)) continue;
                written.add(from + "\n" + edge.to());
                lines.add(csv(from) + "," + csv(edge.to()) + "," + edge.weight());
            }
        }
        writeSafely(file, lines);
    }

    // patients.csv, same columns as data/patients.csv so loadPatients can read it back.
    private static void savePatients(Path file, PatientRegistry registry) throws IOException {
        List<String> lines = new ArrayList<>();
        lines.add("patientID,name,age,chiefComplaint,triageLevel,currentStage,assignedRoom,arrivalHour,insuranceID");
        for (Patient p : registry.getPatientRegistry()) {
            String name = (p.getFirstName() + " " + p.getLastName()).strip();
            lines.add(csv(p.getPatientID()) + "," + csv(name) + "," + p.getAge() + ","
                    + csv(p.getChiefComplaint()) + "," + p.getTriageLevel() + ","
                    + csv(p.getCurrentStage()) + "," + csv(p.getAssignedRoom()) + ","
                    + p.getArrivalHour() + "," + csv(p.getInsuranceID()));
        }
        writeSafely(file, lines);
    }

    // visits.csv (visitID,patientID,triageLevel,status,assignedStaffID), oldest visit first.
    // assignedStaffID is blank while the visit is still WAITING.
    private static void saveVisits(Path file, VisitService visits) throws IOException {
        List<String> lines = new ArrayList<>();
        lines.add("visitID,patientID,triageLevel,status,assignedStaffID");
        for (Visit v : visits.getAllVisits()) {
            lines.add(csv(v.getVisitID()) + "," + csv(v.getPatientID()) + "," + v.getTriageLevel() + ","
                    + v.getStatus() + "," + csv(v.getAssignedStaffID()));
        }
        writeSafely(file, lines);
    }

    // staff.csv (staffId,name,seniority,caseLoad), same columns as data/staff.csv.
    // caseLoad is each person's current workload.
    private static void saveStaff(Path file, StaffRoster roster) throws IOException {
        List<String> lines = new ArrayList<>();
        lines.add("staffId,name,seniority,caseLoad");
        for (StaffMember m : roster.getAllStaff()) {
            lines.add(csv(m.getStaffId()) + "," + csv(m.getName()) + "," + m.getSeniority() + "," + m.getCaseLoad());
        }
        writeSafely(file, lines);
    }

    // assignments.csv (visitID,patientID,staffId): which staff member is on each open (ASSIGNED) visit.
    private static void saveAssignments(Path file, VisitService visits) throws IOException {
        List<String> lines = new ArrayList<>();
        lines.add("visitID,patientID,staffId");
        for (Visit v : visits.getAllVisits()) {
            if (v.getStatus() == VisitStatus.ASSIGNED) {
                lines.add(csv(v.getVisitID()) + "," + csv(v.getPatientID()) + "," + csv(v.getAssignedStaffID()));
            }
        }
        writeSafely(file, lines);
    }

    // treatment_history.csv (patientID,treatment,timestamp,performedBy,visitID), OLDEST first,
    // so reload can push the rows in file order and the newest ends up on top of the stack again.
    private static void saveHistory(Path file, TreatmentHistory history) throws IOException {
        List<String> lines = new ArrayList<>();
        lines.add("patientID,treatment,timestamp,performedBy,visitID");
        List<TreatmentRecord> records = history.getRecords(); // newest first
        for (int i = records.size() - 1; i >= 0; i--) {
            TreatmentRecord r = records.get(i);
            lines.add(csv(r.getPatientID()) + "," + csv(r.getTreatmentName()) + "," + csv(r.getTimestamp()) + ","
                    + csv(r.getPerformedBy()) + "," + csv(r.getVisitID()));
        }
        writeSafely(file, lines);
    }

    // =====================================================================
    // Reload all state (issue #47)
    // =====================================================================

    // Everything loadAll rebuilds, all brand-new objects wired together the same way the app wires them
    // (visits share the waiting room, roster and history). warnings lists every row that was skipped.
    public record LoadedState(HospitalGraph graph, PatientRegistry registry, EmergencyWaitingRoom room,
                              StaffRoster roster, TreatmentHistory history, VisitService visits,
                              List<String> warnings) { }

    // Loads every file saveAll wrote in folder into new objects.
    // Bad rows are skipped and described in warnings instead of stopping the load.
    // Throws IOException if one of the files is missing or can't be read.
    public static LoadedState loadAll(String folder) throws IOException {
        Path dir = Path.of(folder);
        List<String> warnings = new ArrayList<>();

        HospitalGraph graph = GraphLoader.load(dir.resolve(GRAPH_FILE).toString(), warnings);

        PatientRegistry registry = new PatientRegistry();
        for (Patient p : loadPatients(dir.resolve(PATIENTS_FILE).toString(), warnings)) {
            try {
                registry.addPatient(p);
            } catch (IllegalArgumentException error) {
                warnings.add(dir.resolve(PATIENTS_FILE) + ": skipped " + p.getPatientID() + ", " + error.getMessage());
            }
        }

        StaffRoster roster = new StaffRoster();
        for (StaffMember m : loadStaff(dir.resolve(STAFF_FILE).toString(), warnings)) {
            try {
                roster.addStaff(m); // workload comes back with the caseLoad column
            } catch (IllegalArgumentException error) {
                warnings.add(dir.resolve(STAFF_FILE) + ": skipped " + m.getStaffId() + ", " + error.getMessage());
            }
        }

        EmergencyWaitingRoom room = loadWaitingQueue(dir.resolve(QUEUE_FILE).toString(), registry, warnings);
        TreatmentHistory history = loadHistory(dir.resolve(HISTORY_FILE).toString(), warnings);

        VisitService visits = new VisitService(room, roster, history);
        Map<String, String> assignments = loadAssignments(dir.resolve(ASSIGNMENTS_FILE).toString(), warnings);
        loadVisits(dir.resolve(VISITS_FILE).toString(), registry, room, visits, assignments, warnings);

        return new LoadedState(graph, registry, room, roster, history, visits, warnings);
    }

    // Reads assignments.csv (visitID,patientID,staffId) into visitID -> staffId, in file order.
    public static Map<String, String> loadAssignments(String location, List<String> warnings) throws IOException {
        Map<String, String> assignments = new LinkedHashMap<>();
        for (String[] c : readRows(location, 3, warnings)) {
            if (c[0].isEmpty() || c[2].isEmpty()) {
                warnings.add(location + ": skipped assignment \"" + String.join(",", c) + "\", visitID or staffId is blank");
            } else if (assignments.containsKey(c[0])) {
                warnings.add(location + ": skipped " + c[0] + ", visit is assigned twice");
            } else {
                assignments.put(c[0], c[2]);
            }
        }
        return assignments;
    }

    // Reads visits.csv (visitID,patientID,triageLevel,status,assignedStaffID) into visits, oldest first.
    // An ASSIGNED visit takes its staff member from assignments (assignments.csv); if it has no row there,
    // the staff ID in visits.csv is used and a warning is added. Returns how many visits were restored.
    public static int loadVisits(String location, PatientRegistry registry, EmergencyWaitingRoom room,
                                 VisitService visits, Map<String, String> assignments,
                                 List<String> warnings) throws IOException {
        int restored = 0;
        for (String[] c : readRows(location, 4, warnings)) {
            String visitID = c[0];
            if (registry.getPatientByID(c[1]) == null) {
                warnings.add(location + ": skipped " + visitID + ", no patient with ID " + c[1]);
                continue;
            }
            int level;
            VisitStatus status;
            try {
                level = Integer.parseInt(c[2]);
                status = VisitStatus.valueOf(c[3].toUpperCase());
            } catch (IllegalArgumentException error) { // NumberFormatException is one of these too
                warnings.add(location + ": skipped " + visitID + ", bad triage level or status");
                continue;
            }

            Visit visit = new Visit(visitID, c[1], level);
            visit.setStatus(status);
            String savedStaff = c.length > 4 && !c[4].isEmpty() ? c[4] : null;
            if (status == VisitStatus.ASSIGNED) {
                String staffId = assignments.get(visitID);
                if (staffId == null) {
                    warnings.add(location + ": " + visitID + " has no row in " + ASSIGNMENTS_FILE
                            + ", using the staff ID saved with the visit");
                    staffId = savedStaff;
                }
                visit.assignStaff(staffId);
            } else {
                visit.assignStaff(savedStaff); // COMPLETE visits keep who treated them; WAITING has none
            }

            try {
                visits.restoreVisit(visit);
                restored++;
            } catch (IllegalArgumentException error) {
                warnings.add(location + ": skipped " + visitID + ", " + error.getMessage());
                continue;
            }
            if (status == VisitStatus.WAITING && !room.isQueued(c[1])) {
                warnings.add(location + ": " + visitID + " is WAITING but " + c[1] + " is not in the waiting queue");
            }
        }
        return restored;
    }

    // Reads treatment_history.csv (patientID,treatment,timestamp,performedBy,visitID), which is saved OLDEST first.
    // Rows are pushed in file order, so the newest record ends up on top again (newest first).
    // performedBy and visitID are optional; a blank one comes back as null.
    public static TreatmentHistory loadHistory(String location, List<String> warnings) throws IOException {
        TreatmentHistory history = new TreatmentHistory();
        for (String[] c : readRows(location, 3, warnings)) {
            if (c[0].isEmpty() || c[1].isEmpty()) {
                warnings.add(location + ": skipped history row \"" + String.join(",", c) + "\", patientID or treatment is blank");
                continue;
            }
            String performedBy = c.length > 3 && !c[3].isEmpty() ? c[3] : null;
            String visitID = c.length > 4 && !c[4].isEmpty() ? c[4] : null;
            history.addTreatment(c[0], c[1], c[2], performedBy, visitID);
        }
        return history;
    }

    // Our CSV files are split on plain commas, so a comma or line break inside a value would break the row.
    // Those characters are swapped for a space, and a missing value (null) is written as an empty column.
    private static String csv(String value) {
        if (value == null) return "";
        return value.replace(',', ' ').replace('\r', ' ').replace('\n', ' ').strip();
    }

    // Writes the lines to a temp file in the same folder, then moves it over the real file.
    // If anything fails the temp file is deleted and the old file is left as it was.
    private static void writeSafely(Path file, List<String> lines) throws IOException {
        Path dir = file.toAbsolutePath().getParent();
        Files.createDirectories(dir);
        Path temp = Files.createTempFile(dir, file.getFileName().toString(), ".tmp");
        try {
            Files.write(temp, lines, StandardCharsets.UTF_8);
            try {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException error) {
                // some drives can't do an atomic move, a normal replace is the next best thing
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp); // already gone if the move worked
        }
    }

    // Reads a CSV file into rows of trimmed values.
    // Skips the header, blank lines, and lines with fewer than minColumns values.
    private static List<String[]> readRows(String location, int minColumns, List<String> warnings) throws IOException {
        List<String[]> rows = new ArrayList<>();
        try (BufferedReader reader = Files.newBufferedReader(Path.of(location), StandardCharsets.UTF_8)) {
            // first line is the header
            reader.readLine();
            String line;
            int lineNumber = 1;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                if (line.isBlank()) continue;
                String[] parts = line.split(",", -1);
                if (parts.length < minColumns) {
                    warnings.add(location + " line " + lineNumber + " was skipped: expected " + minColumns + " columns");
                    continue;
                }
                for (int i = 0; i < parts.length; i++) parts[i] = parts[i].strip();
                rows.add(parts);
            }
        } catch (NoSuchFileException error) {
            throw new IOException("File not found: " + location + " (run the app from the project folder that contains pom.xml)");
        }
        return rows;
    }
}