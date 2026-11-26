# CSC226-Hospital-System-Team3
A Java desktop application that simulates hospital operations: patient intake,
a four-level triage waiting room, staff assignment, and navigation between
hospital locations.

**All patient, staff and location data in this project is fictional.**

## Quick start

Requires **JDK 25**. Maven is not required; the included Maven Wrapper downloads it.
Full setup steps and troubleshooting are in [SETUP.md](SETUP.md).

| Task | Windows (PowerShell) | macOS / Linux |
|------|----------------------|---------------|
| Build and run tests | `.\mvnw.cmd clean test` | `./mvnw clean test` |
| Launch the app | `.\mvnw.cmd javafx:run` | `./mvnw javafx:run` |

Run the commands from the project folder (the one containing `pom.xml`).
The GUI needs a machine with a screen; it will not open in a terminal-only
environment such as GitHub Codespaces.

## Current status (Milestone 2)

<!-- Update each line before submitting so it matches what actually works. -->

**Working**
- Maven build from the command line, with JDK 25 enforced
- Custom data structures: `LinkedQueue`, `LinkedStack`, four-lane `EmergencyWaitingRoom`, `TreatmentHistory`
- Patient registry with duplicate-ID rejection
- Staff roster and assignment (`StaffRoster`, least-loaded qualified staff)
- `HospitalGraph` (weighted, undirected adjacency list) loaded from `data/hospital-layout.csv`
  by `GraphLoader`: 12 locations, 15 connections
- JUnit tests for the data structures, registry, roster, search and graph loading

**Skeleton / in progress**
- GUI shell with Dashboard, Patient, Visit and Navigation screens
- Patient intake through the GUI and the waiting-room display
- Loading sample patients and staff from `data/` at startup
- Visit screen (placeholder)

**Not started (planned for later milestones)**
- Shortest-route finding with Dijkstra (`RoutingService`); the predicted
  Entrance → Ward route (weight 18) is a disabled placeholder test
- Visit workflow statuses (`Visit`, `VisitService`)
- Saving and reloading program state (`PersistenceService`)

## Project layout

```text
CSC226-Hospital-System-Team3/
├── pom.xml, mvnw, mvnw.cmd, .mvn/   build files (Maven Wrapper)
├── data/                            fictional sample data
│   ├── hospital-layout.csv          hospital map: from,to,weight
│   ├── patients.csv
│   └── staff.csv
├── docs/                            milestone documents and screenshots
└── src/
    ├── main/java/                   application code, one package per area
    └── test/java/                   JUnit tests, mirroring the main packages
```

The `Main` classes inside the lab packages (`patient_intake`, `triage_efficiency`,
`medical_action_tracking`, `staff_assignment`) are earlier weekly demos. The
application is launched with `javafx:run`.

## Team

| Member | Main responsibility |
|--------|---------------------|
| Nolan  | Hospital graph and layout loading, build setup, patient and staff models |
| Jalen  | Waiting room and intake logic, sample data loading |
| Quin   | GUI screens and documentation |

How we work (branches, commits, pull requests and reviews) is described in
[CONTRIBUTING.md](CONTRIBUTING.md).