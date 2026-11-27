package persistence;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import patient_intake.Patient;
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