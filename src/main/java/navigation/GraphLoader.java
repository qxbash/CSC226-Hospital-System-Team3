package navigation;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVRecord;

//Reads a hospital layout csv file (from,to,weight) into a HospitalGraph
//bad rows are skipped with a warning instead of stopping the load
public class GraphLoader {

    private GraphLoader() { }

    //throws ioexception so the error doesnt need to be handled here and can go back to whoever called it
    public static HospitalGraph load(String filePath, List<String> warnings) throws IOException {
        HospitalGraph graph = new HospitalGraph();
        // "CSVFormat.DEFAULT" starts with the default apache csv settings
        // .builder() allows me to change some of those settings
        // .setHeader() classifies the first line as the header
        // .setSkipHeaderRecord(true) skips the header instead of trying to read it as data
        // .setCommentMarker('#') consider # as a comment indicator so it skips lines that start with it
        // .setTrim(true) remove any excess spaces
        // .get(); indicates the end of the settings
        CSVFormat format = CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true).setCommentMarker('#').setTrim(true).get();


        try (Reader reader = Files.newBufferedReader(Path.of(filePath))) {
            //CSVRecord is one row of the file already split
            //format (my settings) .parse (read) reader (the file)
            //for each row in the file
            for (CSVRecord row : format.parse(reader)) {
                //skips the row if there is a missing column, bad number, or the connection doesnt work
                try {
                    graph.addConnection(row.get("from"), row.get("to"), Integer.parseInt(row.get("weight")));
                } catch (IllegalArgumentException error) {
                    warnings.add("row " + row.getRecordNumber() + " skipped: " + error.getMessage());
                }
            }
        }
        return graph;
    }
}