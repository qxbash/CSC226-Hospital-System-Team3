package navigation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// Tests that GraphLoader reads the hospital layout CSV into a HospitalGraph.
// No GUI needed: this is the "service called without the GUI" from the handout.
class GraphLoaderTest {

    // The real sample layout has 12 locations and 15 connections.
    @Test
    void loadsSampleLayoutCounts() throws IOException {
        List<String> warnings = new ArrayList<>();
        HospitalGraph graph = GraphLoader.load("data/hospital-layout.csv", warnings);

        assertEquals(12, graph.locationCount());
        assertEquals(15, graph.connectionCount());
        assertTrue(warnings.isEmpty(), "the sample file should have no bad lines");
    }

    // Connections go both ways, and Storage is not connected to the main hospital.
    @Test
    void connectionsGoBothWays() throws IOException {
        HospitalGraph graph = GraphLoader.load("data/hospital-layout.csv", new ArrayList<>());

        assertTrue(graph.hasConnection("Entrance", "Registration"));
        assertTrue(graph.hasConnection("Registration", "Entrance"));
        assertFalse(graph.hasConnection("Entrance", "Storage"));
    }

    // Bad lines are skipped with a warning instead of stopping the load.
    @Test
    void skipsBadLinesWithWarnings(@TempDir Path folder) throws IOException {
        Path file = folder.resolve("bad-layout.csv");
        // one good line, then: missing weight, weight not a number, negative weight
        Files.writeString(file, "from,to,weight\nA,B,3\nA,B\nB,C,abc\nC,D,-2\n");

        List<String> warnings = new ArrayList<>();
        HospitalGraph graph = GraphLoader.load(file.toString(), warnings);

        assertEquals(1, graph.connectionCount());
        assertEquals(3, warnings.size());
    }

    // A missing file gives a clear IOException instead of crashing.
    @Test
    void missingFileThrowsIOException() {
        assertThrows(IOException.class,
                () -> GraphLoader.load("data/does-not-exist.csv", new ArrayList<>()));
    }

    // neighborCount gives how many connections a location has
    @Test
    void neighborCountMatchesConnections() throws IOException {
        HospitalGraph graph = GraphLoader.load("data/hospital-layout.csv", new ArrayList<>());
        assertEquals(2, graph.neighborCount("Entrance"));
        assertEquals(4, graph.neighborCount("Triage"));
        assertEquals(1, graph.neighborCount("Storage"));
    }

    // describeNeighbors gives the display text for the Navigation tab
    @Test
    void describeNeighborsGivesDisplayText() throws IOException {
        HospitalGraph graph = GraphLoader.load("data/hospital-layout.csv", new ArrayList<>());
        assertEquals("Registration (3), WaitingRoom (6)", graph.describeNeighbors("Entrance"));
        assertEquals("MaintenanceRoom (2)", graph.describeNeighbors("Storage"));
    }

    // both methods reject a location that isn't in the graph
    @Test
    void neighborMethodsRejectUnknownLocation() throws IOException {
        HospitalGraph graph = GraphLoader.load("data/hospital-layout.csv", new ArrayList<>());
        assertThrows(IllegalArgumentException.class, () -> graph.neighborCount("Moon"));
        assertThrows(IllegalArgumentException.class, () -> graph.describeNeighbors("Moon"));
    }
}