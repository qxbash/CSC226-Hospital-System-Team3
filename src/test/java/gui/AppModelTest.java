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
    // tryQueue / isQueued
    // ---------------------------------------------------------------

    @Test
    void tryQueueAddsPatientToWaitingRoom() {
        Patient p = patient("P1", 2);

        assertTrue(model.tryQueue(p));
        assertTrue(model.isQueued("P1"));
        assertEquals(1, model.waitingRoom().size());
        assertEquals(1, changeCount);
    }

    @Test
    void tryQueueRejectsSamePatientTwice() {
        Patient p = patient("P1", 2);
        model.tryQueue(p);
        changeCount = 0;

        assertFalse(model.tryQueue(p));
        assertEquals(1, model.waitingRoom().size());
        assertEquals(0, changeCount, "nothing changed, so no redraw");
    }

    @Test
    void tryQueueRejectsInvalidTriageLevel() {
        assertFalse(model.tryQueue(patient("P1", 0)));
        assertFalse(model.tryQueue(patient("P2", 5)));
        assertFalse(model.isQueued("P1"));
        assertFalse(model.isQueued("P2"));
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
        model.tryQueue(model.registry().getPatientByID("P1"));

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
    // callNextPatient
    // ---------------------------------------------------------------

    @Test
    void callNextPatientReturnsMostUrgentFirst() {
        model.tryQueue(patient("LOW", 4));
        model.tryQueue(patient("HIGH", 1));
        model.tryQueue(patient("MID", 2));

        assertEquals("HIGH", model.callNextPatient().getPatientID());
        assertEquals("MID", model.callNextPatient().getPatientID());
        assertEquals("LOW", model.callNextPatient().getPatientID());
    }

    @Test
    void callNextPatientKeepsArrivalOrderWithinSameLevel() {
        model.tryQueue(patient("FIRST", 2));
        model.tryQueue(patient("SECOND", 2));

        assertEquals("FIRST", model.callNextPatient().getPatientID());
        assertEquals("SECOND", model.callNextPatient().getPatientID());
    }

    @Test
    void callNextPatientClearsQueuedFlag() {
        model.tryQueue(patient("P1", 2));

        model.callNextPatient();

        assertFalse(model.isQueued("P1"));
    }

    @Test
    void calledPatientCanBeQueuedAgain() {
        Patient p = patient("P1", 2);
        model.tryQueue(p);
        model.callNextPatient();

        assertTrue(model.tryQueue(p));
    }

    @Test
    void callNextPatientOnEmptyRoomReturnsNull() {
        assertNull(model.callNextPatient());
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