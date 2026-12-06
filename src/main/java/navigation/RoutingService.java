package navigation;

import java.util.*;

public class RoutingService {

    private final HospitalGraph graph;

    public RoutingService(HospitalGraph graph) {
        this.graph = graph;
    }

    public record RouteResult(boolean success, List<String> route, int totalWeight, String errorMessage) { }
    private record Estimate(String name, String from, int distance) { }

    public RouteResult shortestPath(String start, String goal) {

        //checks to make sure that the start and the destination are real locations
        if (!graph.hasLocation(start)) return new RouteResult(false, List.of(), 0, "Unknown location: " + start);
        if (!graph.hasLocation(goal)) return new RouteResult(false, List.of(), 0, "Unknown location: " + goal);

        //catches accidental spaces
        start = start.trim();
        goal = goal.trim();

        //search state stuff
        Map<String, Integer> finalizedDistance = new HashMap<>(); //shortest distance to each finalized location
        Map<String, String> finalizedPredecessors = new HashMap<>(); //predecessor
        Set<String> finalizedLocations = new HashSet<>(); //location with finalized distance estimate
        PriorityQueue<Estimate> unfinalizedLocations = new PriorityQueue<>(Comparator.comparingInt(Estimate::distance)); // locations waiting to be explored, smallest estimate first

        //the start is the first location, it has no predecessor and costs 0 (youre already at it)
        unfinalizedLocations.add(new Estimate(start, null, 0));



        // keep going until the priority queue is empty (there's nothing left to explore)
        while (!unfinalizedLocations.isEmpty()) {
            Estimate current = unfinalizedLocations.poll(); // grabs the location with the smallest estimate
            if (finalizedLocations.contains(current.name())) continue; // if true go to next pass of while loop because this location has already been finalized

            //you can finalize immediately because once it comes out of the priority queue that means it was the best choice so nothing will beat it
            //finalize: name, predecessor, distance
            finalizedLocations.add(current.name());
            finalizedDistance.put(current.name(), current.distance());
            finalizedPredecessors.put(current.name(), current.from());

            if (current.name().equals(goal)) break; //goal was finalized: break the while loop

            //update neighbors estimates
            for (HospitalGraph.Edge edge : graph.getNeighbors(current.name())) { //for each edge of the current location
                //if the neighbor has not been finalized it is added to the priority queue
                if (!finalizedLocations.contains(edge.to())) unfinalizedLocations.add(new Estimate(edge.to(), current.name(), current.distance() + edge.weight()));
            }
        }

        //if the goal isnt in finalizedlocations return that it failed
        if (!finalizedLocations.contains(goal)) return new RouteResult(false, List.of(), 0, "No route from " + start + " to " + goal);

        //it was successful:

        //go backwards from the goal to create the route
        List<String> route = new ArrayList<>();
        //starting at goal, go until i is null, add i to the route, i = its predecessor
        for (String i = goal; i != null; i = finalizedPredecessors.get(i)) route.add(i);
        Collections.reverse(route); //it starts from the end so you need to flip it
        return new RouteResult(true, route, finalizedDistance.get(goal), "Route found");
    }
}
