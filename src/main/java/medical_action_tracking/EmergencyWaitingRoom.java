package medical_action_tracking;
// testing the git push
import patient_intake.Patient;

public class EmergencyWaitingRoom {
    private LinkedQueue<Patient> level1;
    private LinkedQueue<Patient> level2;
    private LinkedQueue<Patient> level3;
    private LinkedQueue<Patient> level4;

    public EmergencyWaitingRoom() {
        // COMPLETED: Create one empty FIFO queue for each triage level.
        level1 = new LinkedQueue<>();
        level2 = new LinkedQueue<>();
        level3 = new LinkedQueue<>();
        level4 = new LinkedQueue<>();
    }

    /**
     * Add a patient to the FIFO lane matching their triage level.
     *
     * @return true if added; false for null patients or levels outside 1-4
     */
    public boolean addPatient(Patient patient) {
        // COMPLETED: Validate the patient and place them in the matching lane.
        if (patient == null || isQueued(patient.getPatientID())) {
            return false;
        }
        int level = patient.getTriageLevel();

        if (level == 1) {
            level1.enqueue(patient);
        } else if (level == 2) {
            level2.enqueue(patient);
        } else if (level == 3) {
            level3.enqueue(patient);
        } else if (level == 4) {
            level4.enqueue(patient);
        } else {
            return false;   // invalid, nothing was added 
        }
        return true;
    }   
    // return true if a patient with this ID is in any lanes
    public boolean isQueued(String patientId) {
    return getQueueOrder().stream().anyMatch(p -> p.getPatientID().equalsIgnoreCase(patientId));
}

    public boolean removePatient(String patientID) {
        if (patientID == null) {
            return false;
        }
        return removePatientFromLane(level1, patientID)
                || removePatientFromLane(level2, patientID)
                || removePatientFromLane(level3, patientID)
                || removePatientFromLane(level4, patientID);
    }

    private boolean removePatientFromLane(LinkedQueue<Patient> lane, String patientID) {
        for (Patient patient : lane.toList()) {
            if (patientID.equalsIgnoreCase(patient.getPatientID())) {
                return lane.remove(patient);
            }
        }
        return false;
    }

    /**
     * Remove the next patient, checking triage level 1 before level 2, and so on.
     */
    public Patient nextPatient() {
        // COMPLETED: Dequeue from the first non-empty lane, or return null if all are empty.
        if (!level1.isEmpty()) {
            return level1.dequeue();
        }
        if (!level2.isEmpty()) {
            return level2.dequeue();
        }
        if (!level3.isEmpty()) {
            return level3.dequeue();
        }
        if (!level4.isEmpty()) {
            return level4.dequeue();
        }
        return null;
    }
    // calls todo list based on the different lanes and combines into one list
    public java.util.List<Patient> getQueueOrder() {
        java.util.List<Patient> order = new java.util.ArrayList<>();
        order.addAll(level1.toList());
        order.addAll(level2.toList());
        order.addAll(level3.toList());
        order.addAll(level4.toList());
        return order;
}
    public boolean isEmpty() {
        // COMPLETED: Return true only when all four lanes are empty.
        return level1.isEmpty() && level2.isEmpty() && level3.isEmpty() && level4.isEmpty();
    }

    /**
     * How many patients are waiting in one triage lane (used by the Dashboard).
     *
     * @return the lane size, or 0 for a level outside 1-4
     */
    public int countAtLevel(int level) {
        return switch (level) {
            case 1 -> level1.size();
            case 2 -> level2.size();
            case 3 -> level3.size();
            case 4 -> level4.size();
            default -> 0;
        };
    }

    public int size() {
        // COMPLETED: Return the total number of patients across all four lanes.
        return level1.size() + level2.size() + level3.size() + level4.size();
    }
}
