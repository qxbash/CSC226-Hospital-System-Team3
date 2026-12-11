package medical_action_tracking;

public class TreatmentHistory {
    private LinkedStack<TreatmentRecord> allRecords;

    public TreatmentHistory() {
        allRecords = new LinkedStack<>();
    }
    // 3 argument addTreatment method
    public void addTreatment(String patientID, String treatment, String timestamp) {
        // This is a small worked example: create the record, then push it on the stack.
        TreatmentRecord record = new TreatmentRecord(patientID, treatment, timestamp);
        allRecords.push(record);
    }
    // 4 argument addTreatment method
    public void addTreatment(String patientID, String treatment, String timestamp, String performedBy) {
        // creates record, then pushes on the stack 
        TreatmentRecord record = new TreatmentRecord(patientID, treatment, timestamp, performedBy);
        allRecords.push(record);
    }
    // 5 argument addTreatment method
    public void addTreatment(String patientID, String treatment, String timestamp, String performedBy, String visitID) {
        // creates record, then pushes on the stack 
        TreatmentRecord record = new TreatmentRecord(patientID, treatment, timestamp, performedBy, visitID);
        allRecords.push(record);
    }

    /**
     * Remove and return the newest record in the hospital-wide log.
     *
     * @return the newest record, or null when the log is empty
     */
    public TreatmentRecord undoLastAction() {
        // COMPLETED: Pop and return the newest record. Empty pop returns null.
        return allRecords.pop();
    }

    /**
     * Every record, newest first, without changing the stack. Used when saving.
     */
    public java.util.List<TreatmentRecord> getRecords() {
        return allRecords.toList();
    }

    /**
     * Return the complete log newest-first without changing the stack.
     */
    public String displayHistory() {
        // COMPLETED: Use the stack's top-to-bottom string representation.
        return allRecords.toString();
    }
}
