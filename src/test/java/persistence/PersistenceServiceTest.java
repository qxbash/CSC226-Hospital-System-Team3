package persistence;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import medical_action_tracking.EmergencyWaitingRoom;
import patient_intake.Patient;
import patient_intake.PatientRegistry;
import staff_assignment.Seniority;
import staff_assignment.StaffMember;
import medical_action_tracking.TreatmentHistory;
import navigation.HospitalGraph;
import staff_assignment.StaffRoster;
import visit_workflow.Visit;
import visit_workflow.VisitService;

// Tests for loading patients.csv and staff.csv.
// Each test writes its own small CSV into a temporary folder, so the real data files are never touched.
class PersistenceServiceTest {

    private static final String PATIENT_HEADER =
            "patientID,name,age,chiefComplaint,triageLevel,currentStage,assignedRoom,arrivalHour,insuranceID";
    private static final String STAFF_HEADER = "staffId,name,seniority,caseLoad";

    @TempDir
    Path tempDir;

    // Writes the given lines to a file in the temp folder and returns its path as a String.
    private String writeCsv(String fileName, String... lines) throws IOException {
        Path file = tempDir.resolve(fileName);
        Files.write(file, List.of(lines));
        return file.toString();
    }

    // ---------------------------------------------------------------
    // loadPatients
    // ---------------------------------------------------------------

    @Test
    void loadPatientsReadsEveryFieldOfAValidRow() throws IOException {
        String path = writeCsv("patients.csv", PATIENT_HEADER,
                "P001,Marcus Bell,45,Chest Pain,1,Waiting,ER-101,8,INS-10001");
        List<String> warnings = new ArrayList<>();

        List<Patient> patients = PersistenceService.loadPatients(path, warnings);

        assertEquals(1, patients.size());
        Patient p = patients.get(0);
        assertEquals("P001", p.getPatientID());
        assertEquals("Marcus", p.getFirstName());
        assertEquals("Bell", p.getLastName());
        assertEquals(45, p.getAge());
        assertEquals("Chest Pain", p.getChiefComplaint());
        assertEquals(1, p.getTriageLevel());
        assertEquals("Waiting", p.getCurrentStage());
        assertEquals("ER-101", p.getAssignedRoom());
        assertEquals(8, p.getArrivalHour());
        assertEquals("INS-10001", p.getInsuranceID());
        assertTrue(warnings.isEmpty());
    }

    @Test
    void loadPatientsKeepsRowsInFileOrder() throws IOException {
        String path = writeCsv("patients.csv", PATIENT_HEADER,
                "P001,Marcus Bell,45,Chest Pain,1,Waiting,ER-101,8,INS-10001",
                "P002,Jessica Ramos,32,Headache,3,Waiting,ER-102,8,INS-10002",
                "P003,Ana Cruz,60,Fever,2,Waiting,ER-103,9,INS-10003");

        List<Patient> patients = PersistenceService.loadPatients(path, new ArrayList<>());

        assertEquals(3, patients.size());
        assertEquals("P001", patients.get(0).getPatientID());
        assertEquals("P002", patients.get(1).getPatientID());
        assertEquals("P003", patients.get(2).getPatientID());
    }

    @Test
    void loadPatientsWithOnlyAHeaderReturnsEmptyList() throws IOException {
        String path = writeCsv("patients.csv", PATIENT_HEADER);
        List<String> warnings = new ArrayList<>();

        assertTrue(PersistenceService.loadPatients(path, warnings).isEmpty());
        assertTrue(warnings.isEmpty());
    }

    @Test
    void loadPatientsWithOneWordNameGivesEmptyLastName() throws IOException {
        String path = writeCsv("patients.csv", PATIENT_HEADER,
                "P001,Cher,45,Chest Pain,1,Waiting,ER-101,8,INS-10001");

        Patient p = PersistenceService.loadPatients(path, new ArrayList<>()).get(0);

        assertEquals("Cher", p.getFirstName());
        assertEquals("", p.getLastName());
    }

    @Test
    void loadPatientsPutsEverythingAfterFirstWordInLastName() throws IOException {
        String path = writeCsv("patients.csv", PATIENT_HEADER,
                "P001,Mary Ann Smith,45,Chest Pain,1,Waiting,ER-101,8,INS-10001");

        Patient p = PersistenceService.loadPatients(path, new ArrayList<>()).get(0);

        assertEquals("Mary", p.getFirstName());
        assertEquals("Ann Smith", p.getLastName());
    }

    @Test
    void loadPatientsTrimsSpacesAroundValues() throws IOException {
        String path = writeCsv("patients.csv", PATIENT_HEADER,
                " P001 , Marcus Bell , 45 , Chest Pain , 1 , Waiting , ER-101 , 8 , INS-10001 ");

        Patient p = PersistenceService.loadPatients(path, new ArrayList<>()).get(0);

        assertEquals("P001", p.getPatientID());
        assertEquals(45, p.getAge());
        assertEquals("INS-10001", p.getInsuranceID());
    }

    @Test
    void loadPatientsSkipsBlankLinesWithoutWarning() throws IOException {
        String path = writeCsv("patients.csv", PATIENT_HEADER,
                "",
                "P001,Marcus Bell,45,Chest Pain,1,Waiting,ER-101,8,INS-10001",
                "   ",
                "P002,Jessica Ramos,32,Headache,3,Waiting,ER-102,8,INS-10002");
        List<String> warnings = new ArrayList<>();

        List<Patient> patients = PersistenceService.loadPatients(path, warnings);

        assertEquals(2, patients.size());
        assertTrue(warnings.isEmpty());
    }

    @Test
    void loadPatientsSkipsRowWithTooFewColumnsAndReportsLineNumber() throws IOException {
        String path = writeCsv("patients.csv", PATIENT_HEADER,
                "P001,Marcus Bell,45,Chest Pain,1,Waiting,ER-101,8,INS-10001",
                "P002,Jessica Ramos,32");   // line 3 of the file
        List<String> warnings = new ArrayList<>();

        List<Patient> patients = PersistenceService.loadPatients(path, warnings);

        assertEquals(1, patients.size());
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0).contains("line 3"), warnings.get(0));
        assertTrue(warnings.get(0).contains("9 columns"), warnings.get(0));
    }

    @Test
    void loadPatientsSkipsRowWithNonNumericAgeAndNamesThePatient() throws IOException {
        String path = writeCsv("patients.csv", PATIENT_HEADER,
                "P001,Marcus Bell,forty,Chest Pain,1,Waiting,ER-101,8,INS-10001",
                "P002,Jessica Ramos,32,Headache,3,Waiting,ER-102,8,INS-10002");
        List<String> warnings = new ArrayList<>();

        List<Patient> patients = PersistenceService.loadPatients(path, warnings);

        assertEquals(1, patients.size());
        assertEquals("P002", patients.get(0).getPatientID());
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0).contains("P001"), warnings.get(0));
    }

    @Test
    void loadPatientsSkipsRowWithNonNumericTriageLevel() throws IOException {
        String path = writeCsv("patients.csv", PATIENT_HEADER,
                "P001,Marcus Bell,45,Chest Pain,high,Waiting,ER-101,8,INS-10001");
        List<String> warnings = new ArrayList<>();

        assertTrue(PersistenceService.loadPatients(path, warnings).isEmpty());
        assertEquals(1, warnings.size());
    }

    @Test
    void loadPatientsSkipsRowWithDecimalArrivalHour() throws IOException {
        String path = writeCsv("patients.csv", PATIENT_HEADER,
                "P001,Marcus Bell,45,Chest Pain,1,Waiting,ER-101,8.5,INS-10001");
        List<String> warnings = new ArrayList<>();

        assertTrue(PersistenceService.loadPatients(path, warnings).isEmpty());
        assertEquals(1, warnings.size());
    }

    @Test
    void loadPatientsKeepsGoingAfterSeveralBadRows() throws IOException {
        String path = writeCsv("patients.csv", PATIENT_HEADER,
                "P001,Marcus Bell,x,Chest Pain,1,Waiting,ER-101,8,INS-10001",
                "short,row",
                "P003,Ana Cruz,60,Fever,2,Waiting,ER-103,9,INS-10003");
        List<String> warnings = new ArrayList<>();

        List<Patient> patients = PersistenceService.loadPatients(path, warnings);

        assertEquals(1, patients.size());
        assertEquals("P003", patients.get(0).getPatientID());
        assertEquals(2, warnings.size());
    }

    @Test
    void loadPatientsAddsToExistingWarningsInsteadOfClearingThem() throws IOException {
        String path = writeCsv("patients.csv", PATIENT_HEADER, "bad,row");
        List<String> warnings = new ArrayList<>();
        warnings.add("earlier warning");

        PersistenceService.loadPatients(path, warnings);

        assertEquals(2, warnings.size());
        assertEquals("earlier warning", warnings.get(0));
    }

    @Test
    void loadPatientsMissingFileThrowsIOExceptionNamingTheFile() {
        String missing = tempDir.resolve("does-not-exist.csv").toString();

        IOException error = assertThrows(IOException.class,
                () -> PersistenceService.loadPatients(missing, new ArrayList<>()));
        assertTrue(error.getMessage().contains("does-not-exist.csv"), error.getMessage());
    }

    @Test
    void loadPatientsReadsTheRealSampleFile() throws IOException {
        // Maven runs tests from the project folder, so this relative path works
        List<String> warnings = new ArrayList<>();

        List<Patient> patients = PersistenceService.loadPatients("data/patients.csv", warnings);

        assertFalse(patients.isEmpty());
        assertTrue(warnings.isEmpty(), "sample file should load cleanly: " + warnings);
    }

    // ---------------------------------------------------------------
    // loadStaff
    // ---------------------------------------------------------------

    @Test
    void loadStaffReadsAValidRow() throws IOException {
        String path = writeCsv("staff.csv", STAFF_HEADER, "T1,Sam Reyes,TECH,0");
        List<String> warnings = new ArrayList<>();

        List<StaffMember> staff = PersistenceService.loadStaff(path, warnings);

        assertEquals(1, staff.size());
        StaffMember m = staff.get(0);
        assertEquals("T1", m.getStaffId());
        assertEquals("Sam Reyes", m.getName());
        assertEquals(Seniority.TECH, m.getSeniority());
        assertEquals(0, m.getCaseLoad());
        assertTrue(warnings.isEmpty());
    }

    @Test
    void loadStaffReadsEverySeniorityLevel() throws IOException {
        String path = writeCsv("staff.csv", STAFF_HEADER,
                "T1,A,TECH,0", "N1,B,NURSE,0", "R1,C,RESIDENT,0", "A1,D,ATTENDING,0");

        List<StaffMember> staff = PersistenceService.loadStaff(path, new ArrayList<>());

        assertEquals(4, staff.size());
        assertEquals(Seniority.TECH, staff.get(0).getSeniority());
        assertEquals(Seniority.NURSE, staff.get(1).getSeniority());
        assertEquals(Seniority.RESIDENT, staff.get(2).getSeniority());
        assertEquals(Seniority.ATTENDING, staff.get(3).getSeniority());
    }

    @Test
    void loadStaffAcceptsLowercaseSeniority() throws IOException {
        String path = writeCsv("staff.csv", STAFF_HEADER, "N1,Pat Lee,nurse,0");

        List<StaffMember> staff = PersistenceService.loadStaff(path, new ArrayList<>());

        assertEquals(Seniority.NURSE, staff.get(0).getSeniority());
    }

    @Test
    void loadStaffAcceptsRowWithoutCaseLoadColumn() throws IOException {
        // loadStaff only needs 3 columns
        String path = writeCsv("staff.csv", STAFF_HEADER, "N1,Pat Lee,NURSE");
        List<String> warnings = new ArrayList<>();

        assertEquals(1, PersistenceService.loadStaff(path, warnings).size());
        assertTrue(warnings.isEmpty());
    }

    @Test
    void loadStaffSkipsUnknownSeniorityAndQuotesIt() throws IOException {
        String path = writeCsv("staff.csv", STAFF_HEADER,
                "X1,Dr Who,SURGEON,0",
                "N1,Pat Lee,NURSE,0");
        List<String> warnings = new ArrayList<>();

        List<StaffMember> staff = PersistenceService.loadStaff(path, warnings);

        assertEquals(1, staff.size());
        assertEquals("N1", staff.get(0).getStaffId());
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0).contains("X1"), warnings.get(0));
        assertTrue(warnings.get(0).contains("\"SURGEON\""), warnings.get(0));
    }

    @Test
    void loadStaffSkipsEmptySeniority() throws IOException {
        String path = writeCsv("staff.csv", STAFF_HEADER, "N1,Pat Lee,,0");
        List<String> warnings = new ArrayList<>();

        assertTrue(PersistenceService.loadStaff(path, warnings).isEmpty());
        assertEquals(1, warnings.size());
    }

    @Test
    void loadStaffSkipsRowWithTooFewColumns() throws IOException {
        String path = writeCsv("staff.csv", STAFF_HEADER, "N1,Pat Lee");
        List<String> warnings = new ArrayList<>();

        assertTrue(PersistenceService.loadStaff(path, warnings).isEmpty());
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0).contains("line 2"), warnings.get(0));
    }

    @Test
    void loadStaffDoesNotRejectDuplicateIds() throws IOException {
        // Duplicate checking is StaffRoster's job, not the loader's
        String path = writeCsv("staff.csv", STAFF_HEADER, "N1,Pat Lee,NURSE,0", "N1,Pat Lee,NURSE,0");

        assertEquals(2, PersistenceService.loadStaff(path, new ArrayList<>()).size());
    }

    @Test
    void loadStaffMissingFileThrowsIOException() {
        String missing = tempDir.resolve("nope.csv").toString();

        assertThrows(IOException.class, () -> PersistenceService.loadStaff(missing, new ArrayList<>()));
    }

    @Test
    void loadStaffReadsTheRealSampleFile() throws IOException {
        List<String> warnings = new ArrayList<>();

        List<StaffMember> staff = PersistenceService.loadStaff("data/staff.csv", warnings);

        assertFalse(staff.isEmpty());
        assertTrue(warnings.isEmpty(), "sample file should load cleanly: " + warnings);
    }

    // ---------------------------------------------------------------
    // waiting_queue.csv save/reload (issue #14)
    // ---------------------------------------------------------------

    private static Patient queuePatient(String id, int triage) {
        return new Patient(id, "Test", "Patient", 30, "Cough", triage, "Waiting", "ER-1", 8, "INS-1");
    }

    // The IDs in the exact order patients will be called.
    private static List<String> callOrder(EmergencyWaitingRoom room) {
        List<String> ids = new ArrayList<>();
        for (Patient p : room.getQueueOrder()) ids.add(p.getPatientID());
        return ids;
    }

    @Test
    void waitingQueueKeepsLaneOrderAfterSaveAndReload() throws IOException {
        // Registry order (like patients.csv) is P1, P2, P3, P4, P5 ...
        PatientRegistry registry = new PatientRegistry();
        Patient p1 = queuePatient("P1", 2), p2 = queuePatient("P2", 2), p3 = queuePatient("P3", 1);
        Patient p4 = queuePatient("P4", 2), p5 = queuePatient("P5", 3);
        for (Patient p : List.of(p1, p2, p3, p4, p5)) registry.addPatient(p);

        // ... but they arrived in a different order, so lane 2 is P4, P1, P2
        EmergencyWaitingRoom before = new EmergencyWaitingRoom();
        for (Patient p : List.of(p4, p5, p1, p3, p2)) before.addPatient(p);

        String file = tempDir.resolve("waiting_queue.csv").toString();
        PersistenceService.saveWaitingQueue(file, before);
        List<String> warnings = new ArrayList<>();
        EmergencyWaitingRoom after = PersistenceService.loadWaitingQueue(file, registry, warnings);

        assertEquals(List.of("P3", "P4", "P1", "P2", "P5"), callOrder(before));
        assertEquals(callOrder(before), callOrder(after), "lane order must be the same after a restart");
        assertTrue(warnings.isEmpty(), warnings.toString());
    }

    @Test
    void waitingQueueFileStoresLaneAndPosition() throws IOException {
        EmergencyWaitingRoom room = new EmergencyWaitingRoom();
        room.addPatient(queuePatient("P2", 2));
        room.addPatient(queuePatient("P1", 2));

        String file = tempDir.resolve("waiting_queue.csv").toString();
        PersistenceService.saveWaitingQueue(file, room);

        assertEquals(List.of("lane,position,patientID", "2,1,P2", "2,2,P1"), Files.readAllLines(Path.of(file)));
    }

    @Test
    void loadWaitingQueueUsesPositionNotLineOrder() throws IOException {
        PatientRegistry registry = new PatientRegistry();
        registry.addPatient(queuePatient("A", 3));
        registry.addPatient(queuePatient("B", 3));
        registry.addPatient(queuePatient("C", 1));

        // lines are shuffled on purpose
        String file = writeCsv("waiting_queue.csv",
                "lane,position,patientID", "3,2,A", "1,1,C", "3,1,B");
        List<String> warnings = new ArrayList<>();
        EmergencyWaitingRoom room = PersistenceService.loadWaitingQueue(file, registry, warnings);

        assertEquals(List.of("C", "B", "A"), callOrder(room));
    }

    @Test
    void loadWaitingQueueSkipsUnknownPatientWithWarning() throws IOException {
        PatientRegistry registry = new PatientRegistry();
        registry.addPatient(queuePatient("A", 2));

        String file = writeCsv("waiting_queue.csv", "lane,position,patientID", "2,1,A", "2,2,GHOST");
        List<String> warnings = new ArrayList<>();
        EmergencyWaitingRoom room = PersistenceService.loadWaitingQueue(file, registry, warnings);

        assertEquals(List.of("A"), callOrder(room));
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0).contains("GHOST"));
    }

    // ---------------------------------------------------------------
    // saveAll (issue #46)
    // ---------------------------------------------------------------

    // saves a small system and checks each kind of data is in its own file
    @Test
    void saveAllWritesEachKindOfDataToItsOwnFile() throws IOException {
        HospitalGraph graph = new HospitalGraph();
        graph.addConnection("Entrance", "Triage", 3);
        PatientRegistry registry = new PatientRegistry();
        EmergencyWaitingRoom room = new EmergencyWaitingRoom();
        StaffRoster roster = new StaffRoster();
        roster.addStaff(new StaffMember("R1", "Resident", Seniority.RESIDENT));
        TreatmentHistory history = new TreatmentHistory();
        VisitService visits = new VisitService(room, roster, history);

        Patient p1 = queuePatient("P1", 2);
        Patient p2 = queuePatient("P2", 3);
        registry.addPatient(p1);
        registry.addPatient(p2);
        Visit v1 = visits.createVisit(p1);
        visits.createVisit(p2);
        visits.assignStaff(v1);
        visits.recordCareAction(v1, "X-ray", "2026-12-11 09:05");

        String folder = tempDir.resolve("save").toString();
        PersistenceService.saveAll(folder, graph, registry, visits, room, roster, history);

        assertEquals(List.of("from,to,weight", "Entrance,Triage,3"), Files.readAllLines(Path.of(folder, "graph.csv")));
        assertEquals(List.of("visitID,patientID,triageLevel,status,assignedStaffID", "V1,P1,2,ASSIGNED,R1", "V2,P2,3,WAITING,"),
                Files.readAllLines(Path.of(folder, "visits.csv")));
        assertEquals(List.of("lane,position,patientID", "3,1,P2"), Files.readAllLines(Path.of(folder, "waiting_queue.csv")));
        assertEquals(List.of("staffId,name,seniority,caseLoad", "R1,Resident,RESIDENT,1"), Files.readAllLines(Path.of(folder, "staff.csv")));
        assertEquals(List.of("patientID,treatment,timestamp,performedBy,visitID", "P1,X-ray,2026-12-11 09:05,R1,V1"),
                Files.readAllLines(Path.of(folder, "treatment_history.csv")));
        assertEquals(3, Files.readAllLines(Path.of(folder, "patients.csv")).size()); // header + 2 patients
    }

    // files are written to a temp file first, and no temp files are left behind
    @Test
    void saveAllLeavesNoTempFiles() throws IOException {
        String folder = tempDir.resolve("save").toString();
        PersistenceService.saveAll(folder, new HospitalGraph(), new PatientRegistry(),
                new VisitService(new EmergencyWaitingRoom(), new StaffRoster()),
                new EmergencyWaitingRoom(), new StaffRoster(), new TreatmentHistory());

        try (var files = Files.list(Path.of(folder))) {
            assertEquals(0, files.filter(f -> f.toString().endsWith(".tmp")).count());
        }
    }
}
