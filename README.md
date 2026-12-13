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

For a comprehensive setup guide, refer to [SETUP.md](SETUP.md). This also contains common troubleshooting steps.

**Saving:** click **Save** in the status bar (closing the window also asks). This writes
`data/save/`, and the next launch loads it automatically. To start over with the sample
data, delete the `data/save` folder.

## Feature status

| Feature | Status |
|---------|--------|
| Patient intake and search | Working |
| Triage waiting room (four lanes, called in order) | Working |
| Staff assignment | Working |
| Treatment history | Working |
| Hospital map loaded from `data/hospital-layout.csv` | Working |
| Shortest route between locations (Dijkstra) | Working |
| Visit workflow (waiting → assigned → complete) | Working |
| Saving and reloading data | Working|

## Team

| Area | Owner | Reviewer |
|------|-------|----------|
| Patient and visit models, registry  | Jalen | Nolan|
| Queues, stack, and workflow state | Jalen| Quin |
| Staff roster and assignment service  | Nolan | Jalen |
| Graph loader, adjacency list, routing contract | Nolan | Quin |
| Testing, build, and documentation | Nolan | Quin |
| Persistence and reconstruction| Quin | Nolan |
| GUI shell and screen navigation | Quin | Jalen |

## Project layout

```text
CSC226-Hospital-System-Team3/
├── pom.xml                  build file (dependencies, Java version, plugins)
├── mvnw, mvnw.cmd           Maven Wrapper
├── README.md, SETUP.md      overview, setup and troubleshooting
├── CONTRIBUTING.md          branch, commit, review and design rules
├── IssuesTemplate.md        template for new issues
├── PullRequestTemplate.md   template for pull requests
├── data/                    fictional sample data, loaded by relative path
│   ├── hospital-layout.csv
│   ├── patients.csv
│   ├── staff.csv
│   └── save/                created by Save, loaded on startup (not in git)
├── docs/                    milestone documents and design decisions
└── src/
    ├── main/java/           production code
    ├── main/resources/      GUI stylesheet
    └── test/java/           JUnit 5 tests (mirrors the main packages)
```