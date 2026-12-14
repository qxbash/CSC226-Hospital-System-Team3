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
import medical_action_tracking.TreatmentHistory;
import medical_action_tracking.TreatmentRecord;
import navigation.HospitalGraph;
import patient_intake.Patient;
import patient_intake.PatientRegistry;
import staff_assignment.Seniority;
import staff_assignment.StaffMember;
import staff_assignment.StaffRoster;
import visit_workflow.Visit;
import visit_workflow.VisitService;
import visit_workflow.VisitStatus;

// Issue (reload everything with loadAll) and (save/reload reconstruction test).
// Every test saves into its own temporary folder, so data/save is never touched.
class SaveReloadTest {

    @TempDir
    Path tempDir;

    private static Patient patient(String id, String first, int level) {
        return new Patient(id, first, "Test", 30, "Complaint", level, "Waiting", "ER-1", 8, "INS-" + id);
    }

    // patient ID of every queued patient, in the order they will be called
    private static List<String> callOrder(EmergencyWaitingRoom room) {
        return room.getQueueOrder().stream().map(Patient::getPatientID).toList();
    }

    // "visitID patientID level STATUS staff" for every visit, oldest first
    private static List<String> visitSummary(VisitService visits) {
        return visits.getAllVisits().stream()
                .map(v -> v.getVisitID() + " " + v.getPatientID() + " " + v.getTriageLevel() + " "
                        + v.getStatus() + " " + v.getAssignedStaffID())
                .toList();
    }

    // "staffId seniority load" for every staff member, in roster order
    private static List<String> workloads(StaffRoster roster) {
        return roster.getAllStaff().stream()
                .map(m -> m.getStaffId() + " " + m.getSeniority() + " " + m.getCaseLoad())
                .toList();
    }

    // ---------------------------------------------------------------
    // #48: the full reconstruction test
    // ---------------------------------------------------------------

    @Test
    void savedSystemReloadsIntoANewInstanceThatMatches() throws IOException {
        // ---- build a running system the same way the app does ----
        HospitalGraph graph = new HospitalGraph();
        graph.addConnection("Entrance", "Registration", 3);
        graph.addConnection("Registration", "WaitingRoom", 2);
        graph.addConnection("WaitingRoom", "Radiology", 5);

        PatientRegistry registry = new PatientRegistry();
        EmergencyWaitingRoom room = new EmergencyWaitingRoom();
        StaffRoster roster = new StaffRoster();
        TreatmentHistory history = new TreatmentHistory();
        VisitService visits = new VisitService(room, roster, history);

        roster.addStaff(new StaffMember("A1", "Dana Fox", Seniority.ATTENDING));
        roster.addStaff(new StaffMember("R1", "Riley Park", Seniority.RESIDENT));
        roster.addStaff(new StaffMember("N1", "Pat Lee", Seniority.NURSE));
        roster.addStaff(new StaffMember("N2", "Sam Cole", Seniority.NURSE));

        // register patients: two in lane 1, three in lane 2, two in lane 3 (FIFO inside each lane)
        String[][] people = {{"P1", "Ann", "2"}, {"P2", "Ben", "1"}, {"P3", "Cal", "3"}, {"P4", "Dee", "2"},
                             {"P5", "Eve", "1"}, {"P6", "Fay", "2"}, {"P7", "Gus", "3"}};
        List<Visit> opened = new ArrayList<>();
        for (String[] p : people) {
            Patient patient = patient(p[0], p[1], Integer.parseInt(p[2]));
            registry.addPatient(patient);
            opened.add(visits.createVisit(patient));
        }
        Visit v1 = opened.get(0), v2 = opened.get(1), v3 = opened.get(2);

        // assign staff and record care actions
        assertTrue(visits.assignStaff(v1));                    // P1, level 2 -> R1
        assertTrue(visits.assignStaff(v2));                    // P2, level 1 -> A1
        assertTrue(visits.assignStaff(v3));                    // P3, level 3 -> a nurse
        visits.recordCareAction(v1, "X-ray", "2026-12-01 08:00");
        visits.recordCareAction(v2, "ECG", "2026-12-01 08:10");
        visits.recordCareAction(v1, "Splint", "2026-12-01 08:30");
        visits.recordCareAction(v3, "Bandage", "2026-12-01 08:40");
        assertTrue(visits.completeVisit(v3));                  // nurse released again

        // ---- save to a temp folder ----
        Path folder = tempDir.resolve("save");
        PersistenceService.saveAll(folder.toString(), graph, registry, visits, room, roster, history);

        // ---- load into a brand-new instance ----
        PersistenceService.LoadedState loaded = PersistenceService.loadAll(folder.toString());
        assertTrue(loaded.warnings().isEmpty(), loaded.warnings().toString());

        // nothing is shared with the old system
        assertNotSame(room, loaded.room());
        assertNotSame(roster, loaded.roster());
        assertNotSame(history, loaded.history());
        assertNotSame(visits, loaded.visits());

        // queue order: lane 1 before lane 2 before lane 3, FIFO inside each lane
        assertEquals(List.of("P5", "P4", "P6", "P7"), callOrder(room));
        assertEquals(callOrder(room), callOrder(loaded.room()));
        for (int level = 1; level <= 4; level++) {
            assertEquals(visits.getQueue(level).stream().map(Visit::getVisitID).toList(),
                    loaded.visits().getQueue(level).stream().map(Visit::getVisitID).toList(),
                    "waiting visits in lane " + level);
        }

        // visit states and assignments
        assertEquals(visitSummary(visits), visitSummary(loaded.visits()));
        assertEquals(VisitStatus.ASSIGNED, loaded.visits().getOpenVisit("P1").getStatus());
        assertEquals("R1", loaded.visits().getOpenVisit("P1").getAssignedStaffID());
        assertNull(loaded.visits().getOpenVisit("P3"), "completed visit is not open");

        // workloads
        assertEquals(workloads(roster), workloads(loaded.roster()));
        assertEquals(1, loaded.roster().getStaffById("A1").getCaseLoad());
        assertEquals(1, loaded.roster().getStaffById("R1").getCaseLoad());

        // care history, newest first, with staff and visit kept
        assertEquals(history.displayHistory(), loaded.history().displayHistory());
        TreatmentRecord newest = loaded.history().getRecords().get(0);
        assertEquals("Bandage", newest.getTreatmentName());
        assertEquals("2026-12-01 08:40", newest.getTimestamp());
        assertEquals("V3", newest.getVisitID());
        assertEquals(v3.getAssignedStaffID(), newest.getPerformedBy());

        // patients and map
        assertEquals(registry.getPatientRegistry().length, loaded.registry().getPatientRegistry().length);
        assertEquals("Ann", loaded.registry().getPatientByID("P1").getFirstName());
        assertEquals(graph.locationCount(), loaded.graph().locationCount());
        assertEquals(graph.connectionCount(), loaded.graph().connectionCount());
        // same locations, and every connection keeps its weight
        assertEquals(graph.getLocations(), loaded.graph().getLocations());
        for (String location : graph.getLocations()) {
            assertEquals(java.util.Set.copyOf(graph.getNeighbors(location)),
                    java.util.Set.copyOf(loaded.graph().getNeighbors(location)));
        }

        // the reloaded system keeps working: completing V1 frees R1, a new visit gets a fresh ID
        assertTrue(loaded.visits().completeVisit(loaded.visits().getOpenVisit("P1")));
        assertEquals(0, loaded.roster().getStaffById("R1").getCaseLoad());
        Patient late = patient("P8", "Hal", 4);
        loaded.registry().addPatient(late);
        assertEquals("V8", loaded.visits().createVisit(late).getVisitID());
    }

    // ---------------------------------------------------------------
    // #47: bad rows are skipped with a warning
    // ---------------------------------------------------------------

    // Writes a small valid save by hand: P1 assigned to R1, P2 waiting, one history row.
    private Path writeSave() throws IOException {
        Path folder = tempDir.resolve("hand");
        Files.createDirectories(folder);
        Files.write(folder.resolve("graph.csv"), List.of("from,to,weight", "A,B,1"));
        Files.write(folder.resolve("patients.csv"), List.of(
                "patientID,name,age,chiefComplaint,triageLevel,currentStage,assignedRoom,arrivalHour,insuranceID",
                "P1,Ann Test,30,Cough,2,Waiting,ER-1,8,INS-1",
                "P2,Ben Test,40,Fever,3,Waiting,ER-2,9,INS-2"));
        Files.write(folder.resolve("staff.csv"), List.of("staffId,name,seniority,caseLoad",
                "R1,Riley Park,RESIDENT,1", "N1,Pat Lee,NURSE,0"));
        Files.write(folder.resolve("waiting_queue.csv"), List.of("lane,position,patientID", "3,1,P2"));
        Files.write(folder.resolve("visits.csv"), List.of("visitID,patientID,triageLevel,status,assignedStaffID",
                "V1,P1,2,ASSIGNED,R1", "V2,P2,3,WAITING,"));
        Files.write(folder.resolve("assignments.csv"), List.of("visitID,patientID,staffId", "V1,P1,R1"));
        Files.write(folder.resolve("treatment_history.csv"), List.of("patientID,treatment,timestamp,performedBy,visitID",
                "P1,X-ray,2026-12-01 08:00,R1,V1"));
        return folder;
    }

    private static void append(Path file, String line) throws IOException {
        Files.writeString(file, line + System.lineSeparator(), java.nio.file.StandardOpenOption.APPEND);
    }

    @Test
    void loadAllOfACleanHandWrittenSaveHasNoWarnings() throws IOException {
        PersistenceService.LoadedState loaded = PersistenceService.loadAll(writeSave().toString());

        assertTrue(loaded.warnings().isEmpty(), loaded.warnings().toString());
        assertEquals(List.of("V1 P1 2 ASSIGNED R1", "V2 P2 3 WAITING null"), visitSummary(loaded.visits()));
        assertEquals(List.of("P2"), callOrder(loaded.room()));
    }

    @Test
    void loadAllSkipsBadVisitRowsWithWarnings() throws IOException {
        Path folder = writeSave();
        Path visitsFile = folder.resolve("visits.csv");
        append(visitsFile, "V3,P9,2,WAITING,");        // unknown patient
        append(visitsFile, "V4,P1,2,SLEEPING,");       // unknown status
        append(visitsFile, "V5,P2,x,WAITING,");        // bad triage level
        append(visitsFile, "V1,P2,3,COMPLETE,N1");     // duplicate visit ID
        append(visitsFile, "V6,P2,3,WAITING,");        // P2 already has an open visit
        append(visitsFile, "V7");                      // too few columns

        PersistenceService.LoadedState loaded = PersistenceService.loadAll(folder.toString());

        assertEquals(6, loaded.warnings().size(), loaded.warnings().toString());
        assertEquals(List.of("V1 P1 2 ASSIGNED R1", "V2 P2 3 WAITING null"), visitSummary(loaded.visits()));
    }

    @Test
    void loadAllSkipsAssignedVisitWhoseStaffIsUnknown() throws IOException {
        Path folder = writeSave();
        Files.write(folder.resolve("assignments.csv"), List.of("visitID,patientID,staffId", "V1,P1,ZZ"));

        PersistenceService.LoadedState loaded = PersistenceService.loadAll(folder.toString());

        assertEquals(1, loaded.warnings().size(), loaded.warnings().toString());
        assertTrue(loaded.warnings().get(0).contains("ZZ"));
        assertNull(loaded.visits().getOpenVisit("P1"));
    }

    @Test
    void loadAllFallsBackToVisitStaffWhenAssignmentRowIsMissing() throws IOException {
        Path folder = writeSave();
        Files.write(folder.resolve("assignments.csv"), List.of("visitID,patientID,staffId"));

        PersistenceService.LoadedState loaded = PersistenceService.loadAll(folder.toString());

        assertEquals(1, loaded.warnings().size(), loaded.warnings().toString());
        assertEquals("R1", loaded.visits().getOpenVisit("P1").getAssignedStaffID());
    }

    @Test
    void loadAllSkipsBadStaffWorkloadAndBadHistoryRows() throws IOException {
        Path folder = writeSave();
        append(folder.resolve("staff.csv"), "N2,Sam Cole,NURSE,lots");
        append(folder.resolve("staff.csv"), "N3,Kim Ray,NURSE,-2");
        append(folder.resolve("treatment_history.csv"), ",Splint,2026-12-01 09:00,R1,V1");
        append(folder.resolve("treatment_history.csv"), "P1");

        PersistenceService.LoadedState loaded = PersistenceService.loadAll(folder.toString());

        assertEquals(4, loaded.warnings().size(), loaded.warnings().toString());
        assertEquals(2, loaded.roster().size());
        assertEquals(1, loaded.history().getRecords().size());
        assertEquals(1, loaded.roster().getStaffById("R1").getCaseLoad());
    }

    @Test
    void loadHistoryPutsNewestOnTopAndBlankColumnsBecomeNull() throws IOException {
        Path file = tempDir.resolve("treatment_history.csv");
        Files.write(file, List.of("patientID,treatment,timestamp,performedBy,visitID",
                "P1,First,08:00,R1,V1",
                "P1,Second,09:00,,",
                "P2,Third,10:00"));
        List<String> warnings = new ArrayList<>();

        TreatmentHistory history = PersistenceService.loadHistory(file.toString(), warnings);

        List<TreatmentRecord> records = history.getRecords();
        assertEquals(List.of("Third", "Second", "First"),
                records.stream().map(TreatmentRecord::getTreatmentName).toList());
        assertNull(records.get(1).getPerformedBy());
        assertNull(records.get(1).getVisitID());
        assertEquals("V1", records.get(2).getVisitID());
        assertTrue(warnings.isEmpty(), warnings.toString());
    }

    @Test
    void loadAllMissingFileThrowsIOException() throws IOException {
        Path folder = writeSave();
        Files.delete(folder.resolve("visits.csv"));

        assertThrows(IOException.class, () -> PersistenceService.loadAll(folder.toString()));
    }

    @Test
    void loadStaffReadsCaseLoadSoWorkloadsComeBack() throws IOException {
        Path file = tempDir.resolve("staff.csv");
        Files.write(file, List.of("staffId,name,seniority,caseLoad", "N1,Pat Lee,NURSE,3"));

        List<StaffMember> staff = PersistenceService.loadStaff(file.toString(), new ArrayList<>());

        assertEquals(3, staff.get(0).getCaseLoad());
    }
}
