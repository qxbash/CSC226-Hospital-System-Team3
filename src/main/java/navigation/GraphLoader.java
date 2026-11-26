package navigation;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;


//Reads a hospital layout csv file (format: from,to,weight) into a HospitalGraph
//Skips the header, blank lines and '#' comments.
// Bad lines are skipped with a warning instead of stopping load


public class GraphLoader{

    private static final String HEADER = "from,to,weight";

    //private constructor so people cant make graphloader objects
    private GraphLoader(){
    }

    //Loads the hospital layout file and returns the graph.
    //prints a warning to console when a line is skipped
    //location parameter should be the file path like "data/hospital-layout.csv"
    //throws IOException if the file is missing or cannot be read

    public static HospitalGraph load(String location) throws IOException{
        ArrayList<String> warnings = new ArrayList<>();     //collects warnings if lines get skipped
        HospitalGraph graph = load(location, warnings);         //fills warnings and sets graph so it can return
        for (String warning : warnings) System.err.println("GraphLoader: " + warning);
        return graph;
    }

    //Loads the hospital layout file and returns the graph.
    //adds a warning to the warnings list for each line that was skipped
    //throws IOException if the file is missing or cannot be read

    public static HospitalGraph load(String location, List<String> warnings) throws IOException {
        //location = string of file location. Ex: "data/hospital-layout.csv"
        //warnings = a list (created by the caller) that we add a message to for each skipped line
        //throws IOException = if the file can't be read, the caller has to handle it

        HospitalGraph graph = new HospitalGraph();   // new map, no locations or connections
        Path file = Path.of(location);               // turn the String into an actual file location

        //  reader type      name  = (java class).creating the reader (which file it is, how to read the text)
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String line;
            int lineNumber = 0;

            while ((line = reader.readLine()) != null) { //keep reading until readLine() returns null (null = end of file)
                lineNumber++;
                String trimmed = line.strip(); // remove spaces at the start and end
                if (trimmed.isEmpty() || trimmed.startsWith("#")) continue; //skip blank lines and comment lines starting with #
                if (trimmed.equalsIgnoreCase(HEADER)) continue;

                String[] parts = trimmed.split(",", -1);

                    //if theres not 3 parts (Entrance,Registration,3) the line is invalid
                    if (parts.length != 3) {
                        warnings.add("line " + lineNumber + " was skipped: expected from,to,weight but got \"" + trimmed + "\"");
                        continue;
                    }

                    // turn the weight text into a number: "3" -> 3
                    int weight;
                    try{
                        weight = Integer.parseInt(parts[2].strip());
                    }catch (NumberFormatException error) {   //only happens if the weight isn't a whole number. ex: "abc" or "2.2"
                        warnings.add("line " + lineNumber + " was skipped: weight \"" + parts[2].strip() + "\" is not a whole number");
                        continue;
                    }

                    // add the connection to the graph (both ways)
                    try {
                        graph.addConnection(parts[0], parts[1], weight);
                    } catch (IllegalArgumentException error) {
                        // addConnection refuses: a blank name, a weight of 0 or less, a place connected to itself, or a connection that already exists.
                        warnings.add("line " + lineNumber + " was skipped: " + error.getMessage()); // error.getMessage() is the refusal explanation
                    }
                }   //end of the while loop
            } catch(NoSuchFileException error){ //activates if the file doesnt exist
                throw new IOException("Hospital layout file not found: " + location + " (run the app from the project folder that contains pom.xml)");
            }
            return graph;
        }
    }