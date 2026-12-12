package staff_assignment;

import static org.junit.jupiter.api.Assertions.*;

import java.util.NoSuchElementException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class StaffRosterTest {
    private StaffRoster roster;
    private StaffMember attending, resident, nurse1, nurse2, tech;

    @BeforeEach
    void setUp() {
        roster = new StaffRoster();
        attending = new StaffMember("S01", "Attending", Seniority.ATTENDING);
        resident = new StaffMember("S02", "Resident", Seniority.RESIDENT);
        nurse1 = new StaffMember("S03", "Nurse1", Seniority.NURSE);
        nurse2 = new StaffMember("S04", "Nurse2", Seniority.NURSE);
        tech = new StaffMember("S05", "Tech", Seniority.TECH);
        for (StaffMember m : new StaffMember[]{attending, resident, nurse1, nurse2, tech}) {
            roster.addStaff(m);
        }
    }

    @Test
    void freeAndBusyCountsFollowWorkload() {
        assertEquals(5, roster.countFree());
        assertEquals(0, roster.countBusy());

        roster.assign(Seniority.NURSE);
        roster.assign(Seniority.NURSE);
        assertEquals(3, roster.countFree());
        assertEquals(2, roster.countBusy());

        roster.release(nurse1);
        assertEquals(4, roster.countFree());
        assertEquals(1, roster.countBusy());
    }

    @Test
    void staffWithTwoCasesCountsAsOneBusy() {
        StaffRoster single = new StaffRoster();
        single.addStaff(new StaffMember("A", "Only", Seniority.ATTENDING));
        single.assign(Seniority.TECH);
        single.assign(Seniority.TECH);

        assertEquals(1, single.countBusy());
        assertEquals(0, single.countFree());
    }

    @Test
    void assignNeverReturnsBelowRequiredSeniority() {
        for (int i = 0; i < 10; i++) {
            assertTrue(roster.assign(Seniority.RESIDENT).getSeniority().compareTo(Seniority.RESIDENT) >= 0);
        }
    }

    @Test
    void undoLastAssignmentReleasesPerformerOfGloballyMostRecentTreatment() {
        StaffMember first = roster.assignTreatment("P1", "Sutures", "2026-10-15 09:00", Seniority.TECH);
        StaffMember second = roster.assignTreatment("P2", "Dressing", "2026-10-15 09:05", Seniority.NURSE);
        assertEquals(1, second.getCaseLoad());
        // The hospital-wide stack is LIFO, regardless of patient.
        assertSame(second, roster.undoLastAssignment());
        assertEquals(0, second.getCaseLoad());
        assertEquals(1, first.getCaseLoad());
    }

    @Test
    void undoLastAssignmentWithNoHistoryReturnsNull() {
        assertNull(roster.undoLastAssignment());
    }

    @Test
    void duplicateStaffIdIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> roster.addStaff(new StaffMember("S01", "Imposter", Seniority.TECH)));
        assertEquals(5, roster.size());
    }

    // ------------------------------------------------------------
    // Release
    // ------------------------------------------------------------

    // Exactly-once workload release
    @Test
    void releaseLowersWorkloadByExactlyOne() {
        StaffRoster single = new StaffRoster();
        StaffMember onlyTech = new StaffMember("T1", "T", Seniority.TECH);
        single.addStaff(onlyTech);
        single.assign(Seniority.TECH);
        single.assign(Seniority.TECH);
        single.release(onlyTech);
        assertEquals(1, onlyTech.getCaseLoad());
    }

    // release() only lowers the released staff member's workload
    @Test
    void releaseOnlyChangesThatStaffMember() {
        StaffRoster r = new StaffRoster();
        StaffMember t1 = new StaffMember("T1", "A", Seniority.TECH);
        StaffMember t2 = new StaffMember("T2", "B", Seniority.TECH);
        r.addStaff(t1);
        r.addStaff(t2);
        r.assign(Seniority.TECH);
        r.assign(Seniority.TECH);
        r.release(t1);
        assertEquals(0, t1.getCaseLoad());
        assertEquals(1, t2.getCaseLoad());
    }

    @Test
    void releaseMakesStaffEligibleAgainInCorrectPosition() {
        for (int i = 0; i < 4; i++) {
            roster.assign(Seniority.NURSE);
        }
        roster.release(attending);
        assertEquals(0, attending.getCaseLoad());
        assertSame(attending, roster.assign(Seniority.NURSE));
    }

    @Test
    void releaseNeverDropsBelowZero() {
        StaffMember assigned = roster.assign(Seniority.TECH);
        roster.release(assigned);
        roster.release(assigned);
        assertEquals(0, assigned.getCaseLoad());
    }

    // ------------------------------------------------------------
    // Staff tie-breakers
    // ------------------------------------------------------------

    @Test
    void assignPicksLeastLoadedQualified() {
        // Ties go to the lower level, then staffId
        assertSame(nurse1, roster.assign(Seniority.NURSE));
        assertSame(nurse2, roster.assign(Seniority.NURSE));
        // both nurses now have load 1, so the resident (load 0) is next
        assertSame(resident, roster.assign(Seniority.NURSE));
        assertSame(attending, roster.assign(Seniority.NURSE));
        assertEquals(1, attending.getCaseLoad());
    }

    // Tie-breaker: same level and same workload, lower staff ID wins
    @Test
    void equalLoadSameLevelPicksLowerStaffId() {
        StaffRoster r = new StaffRoster();
        r.addStaff(new StaffMember("N2", "B", Seniority.NURSE));
        r.addStaff(new StaffMember("N1", "A", Seniority.NURSE));
        assertEquals("N1", r.assign(Seniority.NURSE).getStaffId());
    }

    // Tie-breaker: same workload across levels, lower qualifying level wins (even with a higher ID)
    @Test
    void equalLoadAcrossLevelsPicksLowerSeniority() {
        StaffRoster r = new StaffRoster();
        r.addStaff(new StaffMember("A1", "A", Seniority.ATTENDING));
        r.addStaff(new StaffMember("Z9", "N", Seniority.NURSE));
        assertEquals("Z9", r.assign(Seniority.NURSE).getStaffId());
    }

    // ------------------------------------------------------------
    // Unavailable staff
    // ------------------------------------------------------------

    @Test
    void assignWithNoQualifiedStaffThrows() {
        StaffRoster techsOnly = new StaffRoster();
        techsOnly.addStaff(new StaffMember("T1", "T", Seniority.TECH));
        assertThrows(NoSuchElementException.class, () -> techsOnly.assign(Seniority.NURSE));
    }

    // Unavailable staff: a failed assign leaves every workload unchanged
    @Test
    void failedAssignLeavesWorkloadsUnchanged() {
        StaffRoster techsOnly = new StaffRoster();
        StaffMember onlyTech = new StaffMember("T1", "T", Seniority.TECH);
        techsOnly.addStaff(onlyTech);
        assertThrows(NoSuchElementException.class, () -> techsOnly.assign(Seniority.NURSE));
        assertEquals(0, onlyTech.getCaseLoad());
    }
}
