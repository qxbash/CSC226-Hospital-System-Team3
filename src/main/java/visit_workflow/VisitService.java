package visit_workflow;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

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
    private int nextVisitId = 1;

    public VisitService(EmergencyWaitingRoom waitingRoom, StaffRoster roster) {
        this.waitingRoom = waitingRoom;
        this.roster = roster;
    }

    // Visits go into the EmergencyWaitingRoom lanes, not a separate list.
    public Visit createVisit(Patient patient) {
        if (patient == null) {
            throw new IllegalArgumentException("Patient cannot be null");
        }
        String patientID = patient.getPatientID();
        if (patientID == null || patientID.isBlank()) {
            throw new IllegalArgumentException("Patient ID cannot be null or blank");
        }
        if (openVisits.containsKey(patientID)) {
            throw new IllegalArgumentException("Patient already has an open visit: " + patientID);
        }
        if (!waitingRoom.addPatient(patient)) {
            throw new IllegalArgumentException("Invalid triage level: " + patient.getTriageLevel());
        }
        Visit visit = new Visit("V" + nextVisitId++, patientID, patient.getTriageLevel());
        openVisits.put(patientID, visit);
        return visit;
    }

    // Checks the visit is waiting, then the roster picks the staff member itself.
    public boolean assignStaff(Visit visit) {
        if (visit == null || visit.getStatus() != VisitStatus.WAITING) {
            return false;
        }
        StaffMember staff;
        try {
            staff = roster.assign(requiredSeniority(visit.getTriageLevel()));
        } catch (NoSuchElementException e) {
            return false; // nobody qualifies, nothing changed
        }
        assignedStaff.put(visit.getPatientID(), staff);
        visit.assignStaff(staff.getStaffId());
        visit.setStatus(VisitStatus.ASSIGNED);
        waitingRoom.removePatient(visit.getPatientID());
        return true;
    }

    public boolean assignStaff(Visit visit, Seniority ignoredSeniority) {
        return assignStaff(visit);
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
        waitingRoom.removePatient(visit.getPatientID());
        visit.setStatus(VisitStatus.COMPLETE);
        openVisits.remove(visit.getPatientID());
        return true;
    }

    public Visit getOpenVisit(String patientID) {
        return openVisits.get(patientID);
    }

    private Seniority requiredSeniority(int triageLevel) {
        return switch (triageLevel) {
            case 1 -> Seniority.ATTENDING;
            case 2 -> Seniority.RESIDENT;
            case 3 -> Seniority.NURSE;
            case 4 -> Seniority.TECH;
            default -> throw new IllegalArgumentException("Invalid triage level: " + triageLevel);
        };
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

