package navigation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;

// Each location has a list of its edges, the places it connects to and how far they are.
// Connections go both ways, so each one is stored in both lists but counted once.

public class HospitalGraph {

    // One connection: where it goes and how far.
    public record Edge(String to, int weight) { } //record is basically a full class collapsed into one line

    //hashmap because its o(1) lookup by name
    //linkedhashmap because data is ordered in the way its read from the csv file which results in a simple/clean getLocations return
    private final LinkedHashMap<String, List<Edge>> graphMap = new LinkedHashMap<>();

    private int connectionCount = 0;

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
        for (Edge edge : graphMap.get(from.trim())) { //for each edge in the from locations list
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

    //number of connections one location has
    public int neighborCount(String location) {
        return getNeighbors(location).size();
    }

    //one location's connections as display text, like "Registration (3), WaitingRoom (6)"
    public String describeNeighbors(String location) {
        List<String> parts = new ArrayList<>();
        for (Edge edge : getNeighbors(location)) parts.add(edge.to() + " (" + edge.weight() + ")");
        return String.join(", ", parts);
    }

    //number of locations/vertices
    public int locationCount() {
        return graphMap.size();
    }

    //number of connections/edges
    public int connectionCount() {
        return connectionCount;
    }

    //helper method for addconnection
    private static String cleanName(String name) {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Location name must not be blank.");
        return name.trim();
    }
}