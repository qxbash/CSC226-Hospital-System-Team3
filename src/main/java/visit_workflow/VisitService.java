package visit_workflow;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.UUID;

import medical_action_tracking.EmergencyWaitingRoom;
import patient_intake.Patient;
import staff_assignment.Seniority;
import staff_assignment.StaffMember;
import staff_assignment.StaffRoster;

public class VisitService {
    private final EmergencyWaitingRoom waitingRoom;
    private final StaffRoster roster;

    // Lookups only (queue ORDER lives in the waiting room lanes).
    private final Map<String, Visit> openVisits = new HashMap<>();          // patientID -> open visit
    private final Map<String, StaffMember> assignedStaff = new HashMap<>(); // patientID -> staff chosen by roster

    public VisitService(EmergencyWaitingRoom waitingRoom, StaffRoster roster) {
        this.waitingRoom = waitingRoom;
        this.roster = roster;
    }

    // Visits go into the EmergencyWaitingRoom lanes, not a separate list.
    public Visit createVisit(Patient patient) {
        if (patient == null || openVisits.containsKey(patient.getPatientID())) {
            return null; // patient already has an open visit
        }
        if (!waitingRoom.addPatient(patient)) {
            return null; // invalid triage level, nothing was queued
        }
        Visit visit = new Visit(UUID.randomUUID().toString(), patient.getPatientID(), patient.getTriageLevel());
        openVisits.put(patient.getPatientID(), visit);
        return visit;
    }

    // Checks the visit is waiting, then the roster picks the staff member itself.
    public boolean assignStaff(Visit visit, Seniority required) {
        if (visit == null || visit.getStatus() != VisitStatus.WAITING) {
            return false;
        }
        StaffMember staff;
        try {
            staff = roster.assign(required);
        } catch (NoSuchElementException e) {
            return false; // nobody qualifies, nothing changed
        }
        assignedStaff.put(visit.getPatientID(), staff);
        visit.assignStaff(staff.getStaffId());
        visit.setStatus(VisitStatus.ASSIGNED);
        return true;
    }

    // Calls release on the StaffRoster directly.
    public boolean completeVisit(Visit visit) {
        if (visit == null || visit.getStatus() != VisitStatus.ASSIGNED) {
            return false;
        }
        StaffMember staff = assignedStaff.remove(visit.getPatientID());
        if (staff != null) {
            roster.release(staff);
        }
        visit.setStatus(VisitStatus.COMPLETE);
        openVisits.remove(visit.getPatientID());
        return true;
    }

    // The waiting visits for one triage level, in lane order (oldest first).
    public List<Visit> getQueue(int triageLevel) {
        return waitingRoom.getQueueOrder().stream()
                .filter(p -> p.getTriageLevel() == triageLevel)
                .map(p -> openVisits.get(p.getPatientID()))
                .filter(v -> v != null && v.getStatus() == VisitStatus.WAITING)
                .toList();
    }
}

