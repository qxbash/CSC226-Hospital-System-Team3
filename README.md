# CSC226 Hospital System (Team 3)

A Java desktop application that simulates hospital operations: patient intake,
a four-level triage waiting room, staff assignment, treatment history, and
navigation between hospital locations.

**All patient, staff and location data in this project is fictional.**

## Getting started

You need **JDK 25**. You do not need to install Maven; the Maven Wrapper downloads it.
Run these from the project folder (the one with `pom.xml`):

| Task | Windows (PowerShell) | macOS / Linux |
|------|----------------------|---------------|
| Build and run tests | `.\mvnw.cmd clean test` | `./mvnw clean test` |
| Launch the app | `.\mvnw.cmd javafx:run` | `./mvnw javafx:run` |

Full setup steps and troubleshooting: [SETUP.md](SETUP.md)

## Feature status

| Feature | Status |
|---------|--------|
| Patient intake and search | Working |
| Triage waiting room (four lanes, called in order) | Working |
| Staff assignment | Working |
| Treatment history | Working |
| Hospital map loaded from `data/hospital-layout.csv` | Working |
| Shortest route between locations (Dijkstra) | Not started |
| Visit workflow (waiting → called → in care → completed) | Skeleton |
| Saving and reloading data | Not started |

## Project layout

```text
CSC226-Hospital-System-Team3/
├── pom.xml              build file (dependencies, Java version, plugins)
├── mvnw, mvnw.cmd       Maven Wrapper
├── README.md, SETUP.md  Markdown files
├── data/                fictional sample data, loaded by relative path
│   ├── hospital-layout.csv
│   ├── patients.csv
│   └── staff.csv
├── docs/                milestone documents and screenshots
└── src/
    ├── main/java/       production code
    └── test/java/       JUnit 5 tests (mirrors the main packages)
```

## Team

| Area | Owner | Reviewer |
|------|-------|----------|
| Patient and visit models, registry  | Jalen | Nolan|
| Staff roster and assignment service  | Nolan | Jalen |
| Graph loader, adjacency list, routing contract | Nolan | Quin |
| Queues, stack, and workflow state | Jalen| Quin |
| Persistence and reconstruction| Quin | Nolan |
| Testing, build, and documentation | Nolan | Quin |
| GUI shell and screen navigation | Quin | Jalen |

