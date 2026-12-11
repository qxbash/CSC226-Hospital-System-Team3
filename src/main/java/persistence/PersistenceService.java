package persistence;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import medical_action_tracking.EmergencyWaitingRoom;
import patient_intake.Patient;
import patient_intake.PatientRegistry;
import staff_assignment.Seniority;
import staff_assignment.StaffMember;

// Reads the sample patients and staff CSV files so the GUI doesn't have to.
// Bad lines are skipped and described in the warnings list instead of stopping the load.
public class PersistenceService {

    //private constructor so people cant make PersistenceService objects
    private PersistenceService() { }

    // Reads patients.csv (patientID,name,age,chiefComplaint,triageLevel,currentStage,assignedRoom,arrivalHour,insuranceID)
    // Throws IOException if the file can't be read.
    public static List<Patient> loadPatients(String location, List<String> warnings) throws IOException {
        List<Patient> patients = new ArrayList<>();
        for (String[] c : readRows(location, 9, warnings)) {
            try {
                // the CSV has one name column, Patient wants first and last
                String[] name = c[1].split("\\s+", 2);
                String last = name.length > 1 ? name[1] : "";
                patients.add(new Patient(c[0], name[0], last,
                        Integer.parseInt(c[2]), c[3], Integer.parseInt(c[4]),
                        c[5], c[6], Integer.parseInt(c[7]), c[8]));
            } catch (NumberFormatException error) {
                warnings.add(location + ": skipped " + c[0] + ", a number column is not a whole number");
            }
        }
        return patients;
    }

    // Reads staff.csv (staffId,name,seniority,caseLoad)
    // Throws IOException if the file can't be read.
    public static List<StaffMember> loadStaff(String location, List<String> warnings) throws IOException {
        List<StaffMember> staff = new ArrayList<>();
        for (String[] c : readRows(location, 3, warnings)) {
            try {
                // valueOf turns the text "NURSE" into Seniority.NURSE
                Seniority level = Seniority.valueOf(c[2].toUpperCase());
                staff.add(new StaffMember(c[0], c[1], level));
            } catch (IllegalArgumentException error) {
                warnings.add(location + ": skipped " + c[0] + ", unknown seniority \"" + c[2] + "\"");
            }
        }
        return staff;
    }

    // Saves the waiting room to waiting_queue.csv (lane,position,patientID).
    // lane is the triage level (1-4) and position is the patient's place in that lane (1 = called first),
    // so the exact order can be rebuilt after a restart. Issue #14.
    public static void saveWaitingQueue(String location, EmergencyWaitingRoom room) throws IOException {
        Path path = Path.of(location);
        if (path.getParent() != null) Files.createDirectories(path.getParent());
        try (PrintWriter out = new PrintWriter(Files.newBufferedWriter(path, StandardCharsets.UTF_8))) {
            out.println("lane,position,patientID");
            int[] nextPosition = new int[5]; // index 1-4 = next position in each lane
            for (Patient p : room.getQueueOrder()) { // already in call order: lane 1 first, oldest first
                int lane = p.getTriageLevel();
                nextPosition[lane]++;
                out.println(lane + "," + nextPosition[lane] + "," + p.getPatientID());
            }
        }
    }

    // Rebuilds a waiting room from waiting_queue.csv. Patients are looked up in the registry by ID.
    // Rows are sorted by lane, then position, before queueing, so the order comes from the file's
    // numbers and not from the order of the lines or of patients.csv.
    public static EmergencyWaitingRoom loadWaitingQueue(String location, PatientRegistry registry,
                                                        List<String> warnings) throws IOException {
        List<int[]> order = new ArrayList<>();       // {lane, position, row index}
        List<String> ids = new ArrayList<>();
        for (String[] c : readRows(location, 3, warnings)) {
            try {
                order.add(new int[] {Integer.parseInt(c[0]), Integer.parseInt(c[1]), ids.size()});
                ids.add(c[2]);
            } catch (NumberFormatException error) {
                warnings.add(location + ": skipped " + c[2] + ", lane or position is not a whole number");
            }
        }
        order.sort(Comparator.comparingInt((int[] r) -> r[0]).thenComparingInt(r -> r[1]));

        EmergencyWaitingRoom room = new EmergencyWaitingRoom();
        for (int[] row : order) {
            String id = ids.get(row[2]);
            Patient p = registry.getPatientByID(id);
            if (p == null) {
                warnings.add(location + ": skipped " + id + ", no patient with that ID");
            } else if (!room.addPatient(p)) {
                warnings.add(location + ": skipped " + id + ", already queued or bad triage level");
            }
        }
        return room;
    }

    // Reads a CSV file into rows of trimmed values.
    // Skips the header, blank lines, and lines with fewer than minColumns values.
    private static List<String[]> readRows(String location, int minColumns, List<String> warnings) throws IOException {
        List<String[]> rows = new ArrayList<>();
        try (BufferedReader reader = Files.newBufferedReader(Path.of(location), StandardCharsets.UTF_8)) {
            // first line is the header
            reader.readLine();
            String line;
            int lineNumber = 1;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                if (line.isBlank()) continue;
                String[] parts = line.split(",", -1);
                if (parts.length < minColumns) {
                    warnings.add(location + " line " + lineNumber + " was skipped: expected " + minColumns + " columns");
                    continue;
                }
                for (int i = 0; i < parts.length; i++) parts[i] = parts[i].strip();
                rows.add(parts);
            }
        } catch (NoSuchFileException error) {
            throw new IOException("File not found: " + location + " (run the app from the project folder that contains pom.xml)");
        }
        return rows;
    }
}