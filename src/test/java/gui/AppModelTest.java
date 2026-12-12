package gui;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import patient_intake.Patient;
import staff_assignment.Seniority;
import staff_assignment.StaffMember;
import visit_workflow.Visit;
import visit_workflow.VisitStatus;

// Tests for the shared GUI model. None of these open a window:
// AppModel only uses ObservableList, which works without starting JavaFX.
class AppModelTest {

    private AppModel model;
    private int changeCount;

    @BeforeEach
    void setUp() {
        model = new AppModel();
        changeCount = 0;
        model.addListener(() -> changeCount++);
    }

    private static Patient patient(String id, int triage) {
        return new Patient(id, "Test", "Patient", 30, "Cough", triage, "Waiting", "ER-1", 8, "INS-1");
    }

    // ---------------------------------------------------------------
    // listeners
    // ---------------------------------------------------------------

    @Test
    void fireChangedRunsEveryListener() {
        int[] second = {0};
        model.addListener(() -> second[0]++);

        model.fireChanged();

        assertEquals(1, changeCount);
        assertEquals(1, second[0]);
    }

    @Test
    void fireChangedWithNoListenersDoesNothing() {
        assertDoesNotThrow(() -> new AppModel().fireChanged());
    }

    // ---------------------------------------------------------------
    // addPatient
    // ---------------------------------------------------------------

    @Test
    void addPatientUpdatesRegistryAndObservableList() {
        model.addPatient(patient("P1", 2));

        assertNotNull(model.registry().getPatientByID("P1"));
        assertEquals(1, model.patientData().size());
        assertEquals("P1", model.patientData().get(0).getPatientID());
        assertTrue(changeCount > 0, "screens should be told to redraw");
    }

    @Test
    void addPatientWithDuplicateIdThrowsAndKeepsOneCopy() {
        model.addPatient(patient("P1", 2));

        assertThrows(IllegalArgumentException.class, () -> model.addPatient(patient("P1", 3)));
        assertEquals(1, model.patientData().size());
    }

    // ---------------------------------------------------------------
    // registerPatient (issue #42)
    // ---------------------------------------------------------------

    @Test
    void registerPatientCreatesOneWaitingVisit() {
        Visit visit = model.registerPatient(patient("P1", 2));

        assertEquals(VisitStatus.WAITING, visit.getStatus());
        assertEquals("P1", visit.getPatientID());
        assertSame(visit, model.visitService().getOpenVisit("P1"));
        assertEquals(1, model.waitingRoom().size(), "patient should be in the waiting list once");
        assertEquals(1, model.visitService().getQueue(2).size());
        assertEquals(1, model.patientData().size());
    }

    @Test
    void registerDuplicatePatientChangesNothing() {
        model.registerPatient(patient("P1", 2));

        assertThrows(IllegalArgumentException.class, () -> model.registerPatient(patient("P1", 3)));
        assertEquals(1, model.patientData().size());
        assertEquals(1, model.waitingRoom().size());
        assertTrue(model.visitService().getQueue(3).isEmpty(), "no visit should be opened for the duplicate");
    }

    @Test
    void registerPatientWithBadTriageLevelChangesNothing() {
        assertThrows(IllegalArgumentException.class, () -> model.registerPatient(patient("P1", 9)));
        assertNull(model.registry().getPatientByID("P1"), "registration should be undone");
        assertEquals(0, model.waitingRoom().size());
    }

    // ---------------------------------------------------------------
    // openVisit ("Send selected") / isQueued
    // ---------------------------------------------------------------

    @Test
    void openVisitQueuesPatientWithWaitingVisit() {
        Patient p = patient("P1", 2);
        model.addPatient(p);
        changeCount = 0;

        Visit visit = model.openVisit(p);

        assertEquals(VisitStatus.WAITING, visit.getStatus());
        assertSame(visit, model.findOpenVisit("P1"));
        assertTrue(model.isQueued("P1"));
        assertEquals(1, model.waitingRoom().size());
        assertEquals(1, changeCount);
    }

    @Test
    void openVisitRejectsSamePatientTwice() {
        Patient p = patient("P1", 2);
        model.addPatient(p);
        model.openVisit(p);
        changeCount = 0;

        assertThrows(IllegalArgumentException.class, () -> model.openVisit(p));
        assertEquals(1, model.waitingRoom().size());
        assertEquals(0, changeCount, "nothing changed, so no redraw");
    }

    @Test
    void openVisitRejectsInvalidTriageLevel() {
        assertThrows(IllegalArgumentException.class, () -> model.openVisit(patient("P1", 0)));
        assertThrows(IllegalArgumentException.class, () -> model.openVisit(patient("P2", 5)));
        assertNull(model.findOpenVisit("P1"));
        assertTrue(model.waitingRoom().isEmpty());
    }

    @Test
    void isQueuedIsFalseForUnknownPatient() {
        assertFalse(model.isQueued("nobody"));
    }

    // ---------------------------------------------------------------
    // queueAllPatients
    // ---------------------------------------------------------------

    @Test
    void queueAllPatientsQueuesEveryRegisteredPatient() {
        model.addPatient(patient("P1", 1));
        model.addPatient(patient("P2", 3));

        assertEquals(2, model.queueAllPatients());
        assertEquals(2, model.waitingRoom().size());
    }

    @Test
    void queueAllPatientsSkipsOnesAlreadyWaiting() {
        model.addPatient(patient("P1", 1));
        model.addPatient(patient("P2", 3));
        model.openVisit(model.registry().getPatientByID("P1"));

        assertEquals(1, model.queueAllPatients());
        assertEquals(2, model.waitingRoom().size());
    }

    @Test
    void queueAllPatientsCalledTwiceAddsNothingTheSecondTime() {
        model.addPatient(patient("P1", 1));
        model.queueAllPatients();

        assertEquals(0, model.queueAllPatients());
    }

    @Test
    void queueAllPatientsSkipsInvalidTriageLevels() {
        model.addPatient(patient("P1", 1));
        model.addPatient(patient("P2", 9));

        assertEquals(1, model.queueAllPatients());
        assertFalse(model.isQueued("P2"));
    }

    @Test
    void queueAllPatientsWithEmptyRegistryReturnsZero() {
        assertEquals(0, model.queueAllPatients());
    }

    // ---------------------------------------------------------------
    // assignNextWaiting ("Call next patient")
    // ---------------------------------------------------------------

    private void addStaff(String id, Seniority level) {
        StaffMember m = new StaffMember(id, id, level);
        model.roster().addStaff(m);
        model.staffData().add(m);
    }

    @Test
    void assignNextWaitingTakesMostUrgentFirst() {
        addStaff("A1", Seniority.ATTENDING);
        model.registerPatient(patient("LOW", 4));
        model.registerPatient(patient("HIGH", 1));
        model.registerPatient(patient("MID", 2));

        assertEquals("HIGH", model.assignNextWaiting().getPatientID());
        assertEquals("MID", model.assignNextWaiting().getPatientID());
        assertEquals("LOW", model.assignNextWaiting().getPatientID());
    }

    @Test
    void assignNextWaitingKeepsArrivalOrderWithinSameLevel() {
        addStaff("A1", Seniority.ATTENDING);
        model.registerPatient(patient("FIRST", 2));
        model.registerPatient(patient("SECOND", 2));

        assertEquals("FIRST", model.assignNextWaiting().getPatientID());
        assertEquals("SECOND", model.assignNextWaiting().getPatientID());
    }

    @Test
    void assignNextWaitingMovesVisitOutOfWaitingRoom() {
        addStaff("N1", Seniority.NURSE);
        model.registerPatient(patient("P1", 3));

        Visit visit = model.assignNextWaiting();

        assertEquals(VisitStatus.ASSIGNED, visit.getStatus());
        assertEquals("N1", visit.getAssignedStaffID());
        assertFalse(model.isQueued("P1"));
        assertEquals(1, model.roster().countBusy());
    }

    @Test
    void assignNextWaitingWithNoQualifiedStaffChangesNothing() {
        addStaff("T1", Seniority.TECH);
        model.registerPatient(patient("P1", 1)); // needs an attending

        assertNull(model.assignNextWaiting());
        assertTrue(model.isQueued("P1"));
        assertEquals(VisitStatus.WAITING, model.findOpenVisit("P1").getStatus());
        assertEquals(0, model.roster().countBusy());
    }

    @Test
    void assignNextWaitingOnEmptyRoomReturnsNull() {
        assertNull(model.assignNextWaiting());
    }

    @Test
    void completedPatientCanBeSentAgain() {
        addStaff("N1", Seniority.NURSE);
        Patient p = patient("P1", 3);
        model.registerPatient(p);
        model.completeVisit(model.assignNextWaiting());

        Visit again = model.openVisit(p);

        assertEquals(VisitStatus.WAITING, again.getStatus());
        assertTrue(model.isQueued("P1"));
    }

    // ---------------------------------------------------------------
    // waiting room and visit statuses always agree (
    // ---------------------------------------------------------------

    /** Every queued patient has a WAITING visit, and every WAITING visit's patient is queued. */
    private void assertWaitingRoomMatchesVisits() {
        List<String> queued = new ArrayList<>();
        for (Patient p : model.waitingRoom().getQueueOrder()) queued.add(p.getPatientID());
        List<String> waiting = new ArrayList<>();
        for (Visit v : model.waitingVisits()) waiting.add(v.getPatientID());
        assertEquals(queued, waiting);
        for (Visit v : model.visitService().getAllVisits()) {
            if (v.getStatus() == VisitStatus.COMPLETE) continue; // an old visit; the patient may have been sent again
            assertEquals(v.getStatus() == VisitStatus.WAITING, model.isQueued(v.getPatientID()),
                    v.getVisitID() + " is " + v.getStatus());
        }
    }

    @Test
    void waitingRoomAndVisitsAgreeAfterRegisterAssignAndComplete() {
        addStaff("A1", Seniority.ATTENDING);
        addStaff("N1", Seniority.NURSE);
        model.registerPatient(patient("P1", 1));
        model.registerPatient(patient("P2", 3));
        model.registerPatient(patient("P3", 3));
        assertWaitingRoomMatchesVisits();

        Visit first = model.assignNextWaiting();
        assertWaitingRoomMatchesVisits();
        model.assignStaff(model.findOpenVisit("P3"));
        assertWaitingRoomMatchesVisits();

        model.completeVisit(first);
        assertWaitingRoomMatchesVisits();
        model.openVisit(model.registry().getPatientByID("P1"));
        assertWaitingRoomMatchesVisits();
    }

    // ---------------------------------------------------------------
    // dashboard counts (#75)
    // ---------------------------------------------------------------

    @Test
    void dashboardCountsFollowRegisterAssignAndComplete() {
        addStaff("A1", Seniority.ATTENDING);
        addStaff("N1", Seniority.NURSE);
        model.registerPatient(patient("P1", 1));
        model.registerPatient(patient("P2", 3));
        model.registerPatient(patient("P3", 3));

        assertEquals(1, model.waitingRoom().countAtLevel(1));
        assertEquals(0, model.waitingRoom().countAtLevel(2));
        assertEquals(2, model.waitingRoom().countAtLevel(3));
        assertEquals(0, model.waitingRoom().countAtLevel(4));
        assertEquals(2, model.roster().countFree());
        assertEquals(0, model.roster().countBusy());

        Visit visit = model.assignNextWaiting(); // P1 -> A1
        assertEquals(0, model.waitingRoom().countAtLevel(1));
        assertEquals(1, model.roster().countFree());
        assertEquals(1, model.roster().countBusy());

        changeCount = 0;
        model.completeVisit(visit);
        assertTrue(changeCount > 0, "completing a visit redraws the dashboard");
        assertEquals(2, model.roster().countFree());
        assertEquals(0, model.roster().countBusy());
    }

    // ---------------------------------------------------------------
    // sortStaff
    // ---------------------------------------------------------------

    @Test
    void sortStaffPutsMostSeniorFirst() {
        model.staffData().add(new StaffMember("T1", "Tech", Seniority.TECH));
        model.staffData().add(new StaffMember("A1", "Attending", Seniority.ATTENDING));
        model.staffData().add(new StaffMember("N1", "Nurse", Seniority.NURSE));
        model.staffData().add(new StaffMember("R1", "Resident", Seniority.RESIDENT));

        model.sortStaff();

        assertEquals("A1", model.staffData().get(0).getStaffId());
        assertEquals("R1", model.staffData().get(1).getStaffId());
        assertEquals("N1", model.staffData().get(2).getStaffId());
        assertEquals("T1", model.staffData().get(3).getStaffId());
    }

    @Test
    void sortStaffBreaksTiesById() {
        model.staffData().add(new StaffMember("N2", "B", Seniority.NURSE));
        model.staffData().add(new StaffMember("N1", "A", Seniority.NURSE));

        model.sortStaff();

        assertEquals("N1", model.staffData().get(0).getStaffId());
        assertEquals("N2", model.staffData().get(1).getStaffId());
    }

    // ---------------------------------------------------------------
    // loading the real sample data (data/ folder)
    // ---------------------------------------------------------------

    @Test
    void loadAllLoadsSampleDataWithoutProblems() {
        AppModel.LoadReport report = model.loadAll();

        assertTrue(report.ok(), "problems: " + report.problems());
        assertTrue(report.patients() > 0);
        assertTrue(report.staff() > 0);
        assertTrue(report.locations() > 0);
        assertTrue(report.connections() > 0);
        assertEquals(report.patients(), model.patientData().size());
        assertEquals(report.staff(), model.staffData().size());
    }

    @Test
    void loadAllFillsWaitingRoomWithValidPatients() {
        AppModel.LoadReport report = model.loadAll();

        assertEquals(report.queued(), model.waitingRoom().size());
        assertTrue(report.queued() <= report.patients());
    }

    @Test
    void loadPatientsCsvTwiceDoesNotDuplicatePatients() {
        List<String> problems = new ArrayList<>();
        int first = model.loadPatientsCsv(problems);

        int second = model.loadPatientsCsv(problems);

        assertTrue(first > 0);
        assertEquals(0, second);
        assertEquals(first, model.patientData().size());
    }

    @Test
    void loadStaffCsvTwiceReportsDuplicatesAndAddsNone() {
        List<String> problems = new ArrayList<>();
        int first = model.loadStaffCsv(problems);
        problems.clear();

        int second = model.loadStaffCsv(problems);

        assertEquals(0, second);
        assertEquals(first, problems.size(), "one duplicate problem per staff member");
        assertEquals(first, model.staffData().size());
    }

    // ---------------------------------------------------------------
    // LoadReport.message()
    // ---------------------------------------------------------------

    @Test
    void reportWithNoProblemsIsOkAndSaysLoaded() {
        AppModel.LoadReport r = new AppModel.LoadReport(5, 4, 3, 2, 1, List.of());

        assertTrue(r.ok());
        assertEquals("Sample data loaded: 5 patients (4 in the waiting room), 3 staff, 2 locations, 1 connections.",
                r.message());
    }

    @Test
    void reportWithNothingLoadedShowsFirstProblem() {
        AppModel.LoadReport r = new AppModel.LoadReport(0, 0, 0, 0, 0, List.of("File not found", "second"));

        assertFalse(r.ok());
        assertEquals("Failed to load sample data: File not found", r.message());
    }

    @Test
    void reportWithPartialLoadCountsProblems() {
        AppModel.LoadReport r = new AppModel.LoadReport(5, 5, 0, 2, 1, List.of("a", "b"));

        assertEquals("Sample data loaded with 2 problem(s): 5 patients, 0 staff, 2 locations.", r.message());
    }

    @Test
    void reportWithOnlyStaffLoadedIsPartialNotFailed() {
        AppModel.LoadReport r = new AppModel.LoadReport(0, 0, 3, 0, 0, List.of("patients missing"));

        assertTrue(r.message().startsWith("Sample data loaded with 1 problem(s)"), r.message());
    }
}