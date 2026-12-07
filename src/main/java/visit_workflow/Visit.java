package visit_workflow;

public class Visit {
    private final String visitID;
    private final String patientID;
    private final int triageLevel;
    private VisitStatus status;
    private String assignedStaffID;

    public Visit(String visitID, String patientID, int triageLevel) {
        this.visitID = visitID;
        this.patientID = patientID;
        this.triageLevel = triageLevel;
        this.status = VisitStatus.WAITING;
        this.assignedStaffID = null;
    }

    public String getVisitID() {
         return visitID; }

    public String getPatientID() {
         return patientID; }

    public int getTriageLevel() {
         return triageLevel; }

    public VisitStatus getStatus() {
         return status; }

    public String getAssignedStaffID() {
         return assignedStaffID; }

    public void setStatus(VisitStatus status) {
        this.status = status;
    }

    public void assignStaff(String staffID) {
        this.assignedStaffID = staffID;
    }
} //completed



