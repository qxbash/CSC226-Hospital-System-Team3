package visit_workflow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import medical_action_tracking.EmergencyWaitingRoom;
import patient_intake.Patient;
import staff_assignment.Seniority;
import staff_assignment.StaffMember;
import staff_assignment.StaffRoster;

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
            boolean assigned = triageLevel == 1
                    ? service.assignStaff(visit, Seniority.TECH)
                    : service.assignStaff(visit);
            assertTrue(assigned);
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
        waitingRoom.addPatient(patient);
        assertTrue(service.completeVisit(visit));

        assertEquals(0, waitingRoom.size());
        assertNull(service.getOpenVisit("P001"));
        assertEquals(VisitStatus.COMPLETE, visit.getStatus());
    }

    private Patient patient(String patientID, int triageLevel) {
        return new Patient(patientID, "Test", "Patient", 30, "Checkup", triageLevel,
                "Waiting", "ER-001", 9, "INS-001");
    }
}
