package navigation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

// Known-route test: our Phase 1 predicted route from Entrance to Ward
class RoutingServiceTest {

    @Test
    void entranceToWardShortestRouteIs18() throws IOException {
        // load the real hospital map
        HospitalGraph graph = GraphLoader.load("data/hospital-layout.csv", new ArrayList<>());
        RoutingService routing = new RoutingService(graph);
        RoutingService.RouteResult result = routing.shortestPath("Entrance", "Ward");
        assertTrue(result.success());
        assertEquals(List.of("Entrance", "Registration", "WaitingRoom", "Triage", "Radiology", "Ward"), result.route());
        assertEquals(18, result.totalWeight());
    }
}