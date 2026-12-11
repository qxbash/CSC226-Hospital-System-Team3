package visit_workflow;

import org.junit.jupiter.api.Test;

import medical_action_tracking.EmergencyWaitingRoom;
import patient_intake.Patient;
import staff_assignment.Seniority;
import staff_assignment.StaffMember;
import staff_assignment.StaffRoster;
import medical_action_tracking.TreatmentHistory;
import medical_action_tracking.TreatmentRecord;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class VisitServiceTest {

    @Test
    void createsReadableSequentialIdsAndLooksUpOpenVisits() {
        VisitService service = new VisitService(new EmergencyWaitingRoom(), new StaffRoster());
        Patient firstPatient = patient("P001", 1);
        Patient secondPatient = patient("P002", 2);

        Visit firstVisit = service.createVisit(firstPatient);
        Visit secondVisit = service.createVisit(secondPatient);

        assertEquals("V1", firstVisit.getVisitID());
        assertEquals("V2", secondVisit.getVisitID());
        assertEquals(firstVisit, service.getOpenVisit("P001"));
        assertNull(service.getOpenVisit("unknown"));
    }

    @Test
    void createVisitThrowsInformativeExceptionsForInvalidRequests() {
        VisitService service = new VisitService(new EmergencyWaitingRoom(), new StaffRoster());
        Patient patient = patient("P001", 1);

        assertEquals("Patient cannot be null",
                assertThrows(IllegalArgumentException.class, () -> service.createVisit(null)).getMessage());
        assertThrows(IllegalArgumentException.class, () -> service.createVisit(patient("P002", 5)));
        service.createVisit(patient);
        assertTrue(assertThrows(IllegalArgumentException.class, () -> service.createVisit(patient))
                .getMessage().contains("P001"));
    }

    @Test
    void assignmentDerivesSeniorityFromTriageLevelAndRemovesPatientFromWaitingRoom() {
        Seniority[] expected = {
                Seniority.ATTENDING, Seniority.RESIDENT, Seniority.NURSE, Seniority.TECH
        };

        for (int triageLevel = 1; triageLevel <= expected.length; triageLevel++) {
            EmergencyWaitingRoom waitingRoom = new EmergencyWaitingRoom();
            StaffRoster roster = new StaffRoster();
            StaffMember[] staff = {
                    new StaffMember("TECH", "Tech", Seniority.TECH),
                    new StaffMember("NURSE", "Nurse", Seniority.NURSE),
                    new StaffMember("RESIDENT", "Resident", Seniority.RESIDENT),
                    new StaffMember("ATTENDING", "Attending", Seniority.ATTENDING)
            };
            for (StaffMember member : staff) {
                roster.addStaff(member);
            }
            VisitService service = new VisitService(waitingRoom, roster);
            Patient patient = patient("P" + triageLevel, triageLevel);
            Visit visit = service.createVisit(patient);

            assertEquals(1, waitingRoom.size());
            assertTrue(service.assignStaff(visit));
            assertEquals(expected[triageLevel - 1].name(), visit.getAssignedStaffID());
            assertEquals(0, waitingRoom.size());
            assertEquals(VisitStatus.ASSIGNED, visit.getStatus());
        }
    }

    @Test
    void failedAssignmentKeepsPatientInWaitingRoomAndCompletionCleansUp() {
        EmergencyWaitingRoom waitingRoom = new EmergencyWaitingRoom();
        StaffRoster roster = new StaffRoster();
        roster.addStaff(new StaffMember("S1", "Tech", Seniority.TECH));
        VisitService service = new VisitService(waitingRoom, roster);
        Patient patient = patient("P001", 1);
        Visit visit = service.createVisit(patient);

        assertFalse(service.assignStaff(visit));
        assertEquals(1, waitingRoom.size());
        assertEquals(VisitStatus.WAITING, visit.getStatus());

        roster.addStaff(new StaffMember("S2", "Attending", Seniority.ATTENDING));
        assertTrue(service.assignStaff(visit));
        assertTrue(service.completeVisit(visit));

        assertEquals(0, waitingRoom.size());
        assertNull(service.getOpenVisit("P001"));
        assertEquals(VisitStatus.COMPLETE, visit.getStatus());
    }

    @Test
    void assignRaisesWorkloadOnceAndSecondAssignChangesNothing() {
        StaffRoster roster = new StaffRoster();
        StaffMember first = new StaffMember("A1", "Attending One", Seniority.ATTENDING);
        StaffMember second = new StaffMember("A2", "Attending Two", Seniority.ATTENDING);
        roster.addStaff(first);
        roster.addStaff(second);
        VisitService service = new VisitService(new EmergencyWaitingRoom(), roster);
        Visit visit = service.createVisit(patient("P001", 1));

        assertTrue(service.assignStaff(visit));
        assertEquals("A1", visit.getAssignedStaffID());
        assertEquals(1, first.getCaseLoad());

        // Second assign on the same visit must change nothing
        assertFalse(service.assignStaff(visit));
        assertEquals("A1", visit.getAssignedStaffID());
        assertEquals(VisitStatus.ASSIGNED, visit.getStatus());
        assertEquals(1, first.getCaseLoad());
        assertEquals(0, second.getCaseLoad());
    }

    @Test
    void assignWithNoQualifiedStaffLeavesVisitWaitingAndWorkloadsUnchanged() {
        StaffRoster roster = new StaffRoster();
        StaffMember tech = new StaffMember("T1", "Tech", Seniority.TECH);
        roster.addStaff(tech);
        VisitService service = new VisitService(new EmergencyWaitingRoom(), roster);
        Visit visit = service.createVisit(patient("P001", 1)); // level 1 needs an ATTENDING

        assertFalse(service.assignStaff(visit));
        assertEquals(VisitStatus.WAITING, visit.getStatus());
        assertNull(visit.getAssignedStaffID());
        assertEquals(0, tech.getCaseLoad());
    }

    private Patient patient(String patientID, int triageLevel) {
        return new Patient(patientID, "Test", "Patient", 30, "Checkup", triageLevel,
                "Waiting", "ER-001", 9, "INS-001");
    }

    @Test
    void recordingCareActionSavesVisitIdAndNewestComesFirst() {
        TreatmentHistory history = new TreatmentHistory();
        StaffRoster roster = new StaffRoster();
        roster.addStaff(new StaffMember("R1", "Resident", Seniority.RESIDENT));
        roster.addStaff(new StaffMember("N1", "Nurse", Seniority.NURSE));
        VisitService service = new VisitService(new EmergencyWaitingRoom(), roster, history);
        Visit first = service.createVisit(patient("P001", 2));
        Visit second = service.createVisit(patient("P002", 3));
        assertTrue(service.assignStaff(first));
        assertTrue(service.assignStaff(second));

        service.recordCareAction(first, "Assessment", "2026-09-27 09:00");
        service.recordCareAction(second, "X-ray", "2026-09-27 09:05");

        assertTrue(history.displayHistory().startsWith("[2026-09-27 09:05"));
        TreatmentRecord newest = history.undoLastAction();
        assertEquals("V2", newest.getVisitID());
        assertEquals("N1", newest.getPerformedBy());
        assertEquals("V1", history.undoLastAction().getVisitID());
    }

    // Care actions are rejected unless the visit is ASSIGNED, and nothing is recorded
    @Test
    void recordingCareActionOnWaitingVisitIsRejected() {
        TreatmentHistory history = new TreatmentHistory();
        VisitService service = new VisitService(new EmergencyWaitingRoom(), new StaffRoster(), history);
        Visit visit = service.createVisit(patient("P001", 3));

        assertThrows(IllegalArgumentException.class,
                () -> service.recordCareAction(visit, "X-ray", "2026-09-27 09:05"));
        assertNull(history.undoLastAction());
    }
    // visit lookup ignores case like the rest of the patient lookups
    @Test
    void getOpenVisitIgnoresCase() {
        VisitService service = new VisitService(new EmergencyWaitingRoom(), new StaffRoster());
        Visit visit = service.createVisit(patient("P001", 2));
        assertSame(visit, service.getOpenVisit("p001"));
    }
    // Repeated complete lowers workload only once
    @Test
    void secondCompleteChangesNothing() {
        StaffRoster roster = new StaffRoster();
        StaffMember nurse = new StaffMember("N1", "Nurse", Seniority.NURSE);
        roster.addStaff(nurse);
        VisitService service = new VisitService(new EmergencyWaitingRoom(), roster);
        Visit visit = service.createVisit(patient("P001", 3));
        assertTrue(service.assignStaff(visit));

        assertTrue(service.completeVisit(visit));
        assertFalse(service.completeVisit(visit));
        assertEquals(0, nurse.getCaseLoad());
        assertEquals(VisitStatus.COMPLETE, visit.getStatus());
    }

    // Two patients at the same level stay FIFO as visits
    @Test
    void sameLevelVisitsStayFifo() {
        VisitService service = new VisitService(new EmergencyWaitingRoom(), new StaffRoster());
        Visit first = service.createVisit(patient("FIRST", 2));
        Visit second = service.createVisit(patient("SECOND", 2));

        assertEquals(List.of(first, second), service.getQueue(2));
    }
}

