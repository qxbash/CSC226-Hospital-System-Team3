package navigation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

// Map of the hospital: each location has a list of the places it connects to and how far each is.
// Connections go both ways, so each one is stored in both lists but counted once.

public class HospitalGraph {

    // One connection: where it goes and how far.
    public record Edge(String to, int weight) { } //record basically a full class collapsed into one lines

    //linkedhashmap is ordered in the order that the data is read from the csv file
    //default bucket type hash map that states the location and the other locations that that one connects to. ex:
    //Entrance: door1, door2
    //Door1: lobby, stairs
    private final LinkedHashMap<String, List<Edge>> graphMap = new LinkedHashMap<>();

    //connection count -- doesnt double count for when a connection goes both ways
    private int connectionCount = 0;


     //adds a location with no connections yet. Adding an existing location does nothing.
     //throws an IllegalArgumentException if the name is null or blank

    public void addLocation(String name) {
        String location = cleanName(name);
        graphMap.putIfAbsent(location, new ArrayList<>());
    }

    // Adds a two-way connection, creating either location if it doesnt exist yet.
    // Throws IllegalArgumentException for a blank name, the same name twice, a weight of 0 or less, or a duplicate.
    public void addConnection(String from, String to, int weight) {
        String newFrom = cleanName(from);
        String newTo = cleanName(to);

        if (newFrom.equals(newTo)) throw new IllegalArgumentException("A location cannot connect to itself: " + newFrom);
        if (weight <= 0) throw new IllegalArgumentException("Weight must be positive for " + newFrom + " - " + newTo + ": " + weight);
        if (hasConnection(newFrom, newTo)) throw new IllegalArgumentException("Duplicate connection: " + newFrom + " - " + newTo);

        graphMap.putIfAbsent(newFrom, new ArrayList<>());
        graphMap.get(newFrom).add(new Edge(newTo, weight));

        graphMap.putIfAbsent(newTo, new ArrayList<>());
        graphMap.get(newTo).add(new Edge(newFrom, weight));

        connectionCount++;
    }

    // Returns true if the location exists in the graph
    public boolean hasLocation(String name) {
        return name != null && graphMap.containsKey(name.trim());
    }

    //Returns true if the two locations are directly connected
    public boolean hasConnection(String from, String to) {
        if (!hasLocation(from) || !hasLocation(to)) return false; //if either arent in the graph it returns false
        String target = to.trim();
        for (Edge edge : graphMap.get(from.trim())) { //for each edge in the from locations bucket
            if (edge.to().equals(target)) return true; //if the edges to location matches the target return true
        }
        return false;
    }

     //Returns the connections of a location
     //throws IllegalArgumentException if the location is not in the graph
    public List<Edge> getNeighbors(String location) {
        if (!hasLocation(location)) throw new IllegalArgumentException("Unknown location: " + location);
        //collections.unmodifiablelist makes the returned data unchangeable
        return Collections.unmodifiableList(graphMap.get(location.trim()));
    }

    //Returns all location names
    public Set<String> getLocations() {
        //collections.unmodifiableset makes the returned data unchangeable
        return Collections.unmodifiableSet(graphMap.keySet());
    }

    //number of locations/vertices
    public int locationCount() {
        return graphMap.size();
    }

    //number of connections/edges
    public int connectionCount() {
        return connectionCount;
    }

    @Override
    public String toString() {
        String result = "HospitalGraph: " + locationCount() + " locations, " + connectionCount() + " connections\n";
        for (String location : graphMap.keySet()) {           // each location name
            result += "  " + location + " -> ";
            for (Edge edge : graphMap.get(location)) {          // each of its connections
                result += edge.to() + " (" + edge.weight() + ") ";
            }
            result += "\n";
        }
        return result;
    }

    private static String cleanName(String name) {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Location name must not be blank.");
        return name.trim();
    }
}