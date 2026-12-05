package visit_workflow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class VisitTest {

    @Test
    void newVisitStartsWaitingWithNoStaff() {
        Visit visit = new Visit("V001", "P001", 2);

        assertEquals(VisitStatus.WAITING, visit.getStatus());
        assertNull(visit.getAssignedStaffID());
    }

    @Test
    void gettersReturnCreatedValues() {
        Visit visit = new Visit("V001", "P001", 2);

        assertEquals("V001", visit.getVisitID());
        assertEquals("P001", visit.getPatientID());
        assertEquals(2, visit.getTriageLevel());
    }

    @Test
    void statusCanBeChanged() {
        Visit visit = new Visit("V001", "P001", 2);

        visit.setStatus(VisitStatus.ASSIGNED);
        assertEquals(VisitStatus.ASSIGNED, visit.getStatus());

        visit.setStatus(VisitStatus.COMPLETE);
        assertEquals(VisitStatus.COMPLETE, visit.getStatus());
    }
    @Test
    void assignStaffSavesStaffID() {
        Visit visit = new Visit("V001", "P001", 2);

        visit.assignStaff("S001");

        assertEquals("S001", visit.getAssignedStaffID());
    }

}

    

