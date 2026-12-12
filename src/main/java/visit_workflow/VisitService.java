package visit_workflow;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

import medical_action_tracking.EmergencyWaitingRoom;
import patient_intake.Patient;
import staff_assignment.Seniority;
import staff_assignment.StaffMember;
import staff_assignment.StaffRoster;
import medical_action_tracking.TreatmentHistory;

public class VisitService {
    private final EmergencyWaitingRoom waitingRoom;
    private final StaffRoster roster;
    private final TreatmentHistory history;

    // Lookups only (queue ORDER lives in the waiting room lanes).
    private final Map<String, Visit> openVisits = new HashMap<>();          // patientID -> open visit
    private final Map<String, StaffMember> assignedStaff = new HashMap<>(); // patientID -> staff chosen by roster
    private final Map<String, Visit> allVisits = new LinkedHashMap<>();     // visitID -> every visit, oldest first (kept for saving)
    private int nextVisitId = 1;


    public VisitService(EmergencyWaitingRoom waitingroom, StaffRoster roster){
        this(waitingroom, roster, new TreatmentHistory());
    }

    public VisitService(EmergencyWaitingRoom waitingRoom, StaffRoster roster, TreatmentHistory history) {
        this.waitingRoom = waitingRoom;
        this.roster = roster;
        this.history = history;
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
        if (openVisits.containsKey(key(patientID))) {
            throw new IllegalArgumentException("Patient already has an open visit: " + patientID);
        }
        if( waitingRoom.isQueued(patientID)) {
            throw new IllegalArgumentException("Patient is already in the waiting room: " + patientID);
        }
        if (!waitingRoom.addPatient(patient)) {
            throw new IllegalArgumentException("Invalid triage level: " + patient.getTriageLevel());
        }
        Visit visit = new Visit("V" + nextVisitId++, patientID, patient.getTriageLevel());
        openVisits.put(key(patientID), visit);
        allVisits.put(visit.getVisitID(), visit);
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
        assignedStaff.put(key(visit.getPatientID()), staff);
        visit.assignStaff(staff.getStaffId());
        visit.setStatus(VisitStatus.ASSIGNED);
        waitingRoom.removePatient(visit.getPatientID());
        return true;
    }

    

    // Calls release on the StaffRoster directly.
    public boolean completeVisit(Visit visit) {
        if (visit == null || visit.getStatus() != VisitStatus.ASSIGNED) {
            return false;
        }
        StaffMember staff = assignedStaff.remove(key(visit.getPatientID()));
        if (staff != null) {
            roster.release(staff);
        }
        visit.setStatus(VisitStatus.COMPLETE);
        openVisits.remove(key(visit.getPatientID()));
        return true;
    }

    // Records a care action in the history and saves the visit ID with it.
    public void recordCareAction(Visit visit, String treatment, String timestamp) {
        if (visit == null) {
            throw new IllegalArgumentException("Visit cannot be null");
        }
        if (visit.getStatus() != VisitStatus.ASSIGNED) {
            throw new IllegalArgumentException("Care actions can only be recorded on an assigned visit: " + visit.getVisitID());
        }
        history.addTreatment(visit.getPatientID(), treatment, timestamp,
                visit.getAssignedStaffID(), visit.getVisitID());
    }

    
    public Visit getOpenVisit(String patientID) {
        return openVisits.get(key(patientID));
    }

    // Every visit made so far (WAITING, ASSIGNED and COMPLETE), oldest first. Used when saving.
    public List<Visit> getAllVisits() {
        return new ArrayList<>(allVisits.values());
    }

    // Puts back a visit read from a save without touching the waiting room or workloads,
    // since those are reloaded from their own files. The visit's status and assigned staff must already be set.
    // Throws IllegalArgumentException (and changes nothing) if the visit can't fit with what is already loaded.
    public void restoreVisit(Visit visit) {
        if (visit == null) {
            throw new IllegalArgumentException("Visit cannot be null");
        }
        if (allVisits.containsKey(visit.getVisitID())) {
            throw new IllegalArgumentException("Duplicate visit ID: " + visit.getVisitID());
        }
        String patientKey = key(visit.getPatientID());
        boolean open = visit.getStatus() != VisitStatus.COMPLETE;
        if (open && openVisits.containsKey(patientKey)) {
            throw new IllegalArgumentException("Patient already has an open visit: " + visit.getPatientID());
        }
        StaffMember staff = null;
        if (visit.getStatus() == VisitStatus.ASSIGNED) {
            staff = roster.getStaffById(visit.getAssignedStaffID());
            if (staff == null) {
                throw new IllegalArgumentException("No staff member " + visit.getAssignedStaffID()
                        + " for assigned visit " + visit.getVisitID());
            }
        }

        allVisits.put(visit.getVisitID(), visit);
        if (open) {
            openVisits.put(patientKey, visit);
        }
        if (staff != null) {
            assignedStaff.put(patientKey, staff);
        }
        // new visits made after a reload must not reuse a saved ID (V1, V2, ...)
        String id = visit.getVisitID();
        if (id.length() > 1 && (id.charAt(0) == 'V' || id.charAt(0) == 'v')) {
            try {
                nextVisitId = Math.max(nextVisitId, Integer.parseInt(id.substring(1)) + 1);
            } catch (NumberFormatException ignored) {
                // not one of our numbered IDs, nothing to skip past
            }
        }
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
                .map(p -> openVisits.get(key(p.getPatientID())))
                .filter(v -> v != null && v.getStatus() == VisitStatus.WAITING)
                .toList();
    }
    private static String key(String patientID) {
        return patientID.toUpperCase();
    }
}

