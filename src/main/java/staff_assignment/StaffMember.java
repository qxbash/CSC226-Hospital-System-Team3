package staff_assignment;

public class StaffMember implements Comparable<StaffMember> {
    private final String staffId;
    private final String name;
    private final Seniority seniority;
    private int caseLoad;

    public StaffMember(String staffId, String name, Seniority seniority) {
        this.staffId = staffId;
        this.name = name;
        this.seniority = seniority;
        this.caseLoad = 0;
    }

    // Used when reloading a save: brings back the workload the staff member had when saved.
    public StaffMember(String staffId, String name, Seniority seniority, int caseLoad) {
        this(staffId, name, seniority);
        if (caseLoad < 0) {
            throw new IllegalArgumentException("caseLoad cannot be negative: " + caseLoad);
        }
        this.caseLoad = caseLoad;
    }

    public String getStaffId() {
        return staffId;
    }

    public String getName() {
        return name;
    }

    public Seniority getSeniority() {
        return seniority;
    }

    public int getCaseLoad() {
        return caseLoad;
    }

    // Package-private so only StaffRoster can change the load (see "Updating a Load" in the assignment).
    void setCaseLoad(int caseLoad) {
        this.caseLoad = caseLoad;
    }

    // COMPLETED: Order by caseLoad (lowest first), then by staffId to break ties.
    @Override
    public int compareTo(StaffMember other) {
        int byLoad = Integer.compare(this.caseLoad, other.caseLoad); // person with smallest load sorted first
        if(byLoad != 0) {
            return byLoad;
        }
        return this.staffId.compareTo(other.staffId);
    }

    @Override
    public String toString() {
        return name + " (" + staffId + ", " + seniority + ", load " + caseLoad + ")";
    }
}
