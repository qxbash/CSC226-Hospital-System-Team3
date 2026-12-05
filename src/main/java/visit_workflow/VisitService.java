package visit_workflow;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;
import java.util.function.Consumer;

public class VisitService {
 private final List<Visit> visits = new ArrayList<>();
    private final Consumer<String> releaseStaff;

    public VisitService(Consumer<String> releaseStaff) {
        this.releaseStaff = releaseStaff; }

    public Visit createVisit(String patientID, int triageLevel) {
        for (Visit v : visits) {
            if (v.getPatientID().equals(patientID) && v.getStatus() != VisitStatus.COMPLETE) {
                return null; // patient already has an open visit
            }
        }
        Visit visit = new Visit(UUID.randomUUID().toString(), patientID, triageLevel);
        visits.add(visit);
        return visit;
    }

    public boolean assignStaff(Visit visit, String staffID) {
        if (visit.getStatus() != VisitStatus.WAITING) {
            return false;
        }
        visit.assignStaff(staffID);
        visit.setStatus(VisitStatus.ASSIGNED);
        return true;
    }

    public boolean completeVisit(Visit visit) {
        if (visit.getStatus() != VisitStatus.ASSIGNED) {
            return false;
        }
        visit.setStatus(VisitStatus.COMPLETE);
        releaseStaff.accept(visit.getAssignedStaffID());
        return true;
    }

    // The waiting visits for one triage level, oldest first
    public List<Visit> getQueue(int triageLevel) {
        return visits.stream()
                .filter(v -> v.getTriageLevel() == triageLevel && v.getStatus() == VisitStatus.WAITING).toList();
    }
   
}
