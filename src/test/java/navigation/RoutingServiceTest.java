package navigation;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RoutingServiceTest {

    // loads the actual hospital map
    private RoutingService actualMap() throws IOException {
        return new RoutingService(GraphLoader.load("data/hospital-layout.csv", new ArrayList<>()));
    }

    // Valid reachable route
    @Test
    void entranceToWardShortestRouteIs18() throws IOException {
        RoutingService.RouteResult result = actualMap().shortestPath("Entrance", "Ward");
        assertTrue(result.success());
        assertEquals(List.of("Entrance", "Registration", "WaitingRoom", "Triage", "Radiology", "Ward"), result.route());
        assertEquals(18, result.totalWeight());
    }

    // Start equals destination
    @Test
    void sameStartAndGoalReturnsOneLocation() throws IOException {
        RoutingService.RouteResult result = actualMap().shortestPath("Lab", "Lab");
        assertTrue(result.success());
        assertEquals(List.of("Lab"), result.route());
        assertEquals(0, result.totalWeight());
    }

    // Unreachable destination
    @Test
    void unreachableGoalReturnsNoRoute() throws IOException {
        RoutingService.RouteResult result = actualMap().shortestPath("Entrance", "Storage");
        assertFalse(result.success());
        assertTrue(result.route().isEmpty());
        assertTrue(result.errorMessage().contains("No route"));
    }

    // Invalid location
    @Test
    void unknownLocationNamesTheInput() throws IOException {
        RoutingService.RouteResult result = actualMap().shortestPath("Moon", "Ward");
        assertFalse(result.success());
        assertTrue(result.errorMessage().contains("Moon"));
    }

    // Zero or negative weight
    @Test
    void zeroOrNegativeWeightIsRejected() {
        HospitalGraph graph = new HospitalGraph();
        assertThrows(IllegalArgumentException.class, () -> graph.addConnection("A", "B", 0));
        assertThrows(IllegalArgumentException.class, () -> graph.addConnection("A", "B", -3));
        assertEquals(0, graph.connectionCount());
    }

    // Equal-cost routes
    @Test
    void equalCostRoutesReturnSameRouteEveryTime() {
        HospitalGraph graph = new HospitalGraph();
        graph.addConnection("A", "B", 1);
        graph.addConnection("B", "D", 1);
        graph.addConnection("A", "C", 1);
        graph.addConnection("C", "D", 1);
        RoutingService routing = new RoutingService(graph);
        List<String> first = routing.shortestPath("A", "D").route();
        for (int i = 0; i < 5; i++) assertEquals(first, routing.shortestPath("A", "D").route());
        assertEquals(2, routing.shortestPath("A", "D").totalWeight());
    }

    // Second valid graph ------ (A-C-B-D (1+2+1=4) beats A-B-D (4+1=5))
    @Test
    void handBuiltGraphFindsShortestRoute() {
        HospitalGraph graph = new HospitalGraph();
        graph.addConnection("A", "B", 4);
        graph.addConnection("A", "C", 1);
        graph.addConnection("C", "B", 2);
        graph.addConnection("B", "D", 1);
        RoutingService.RouteResult result = new RoutingService(graph).shortestPath("A", "D");
        assertEquals(List.of("A", "C", "B", "D"), result.route());
        assertEquals(4, result.totalWeight());
    }
}