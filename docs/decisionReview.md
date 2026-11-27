# Phase 1 Decision Review

**Team 3:** Nolan, Quin, Jalen · **Reviewed:** November 25, 2026
**Phase 1 document:** [docs/milestone-1/CSC226_M1_Team3.pdf](milestone-1/CSC226_M1_Team3.pdf)

**Keep** (doing it as planned),
**Revise** (doing it, but changed),
**Defer** (still planned, moved to a later milestone).

## Decision table

| Phase 1 decision | Keep / Revise / Defer | Reason or evidence |
|---|---|---|
| Required feature scope | **Keep** (some features deferred) | All required features stay in scope. Patient registration, the four-lane waiting room, staff assignment, recent-action history and patient search already work. Dijkstra routing, the visit workflow and saving are deferred to the next milestone (classes exist). The optional visual floor map and no-qualified-staff alert are deferred and will only be built if time allows after the required features are done. |
| Wireframe navigation flow | **Keep** (some features deferred) | Still four main screens (Dashboard, Patient, Visit, Navigation) as tabs. For the prototype the Visit screen is a placeholder and Navigation shows the loaded map and counts instead of route finding. Staff and Treatment History have their own tabs. The first workflow we connected is intake → waiting room: a registered patient appears in the waiting-room list in call order. |
| Package and class organization | **Revise** | Kept our feature packages (`patient_intake`, `medical_action_tracking`, `staff_assignment`, `navigation`, `visit_workflow`, `persistence`, `triage_efficiency`) because the existing code and tests already use them. The planned `app/` and `ui/` packages became one `gui` package: `App` builds the tabs and `Launcher` starts it (for testing). `HospitalGraph` and `GraphLoader` are built; `RoutingService`, `RouteResult`, `Visit`, `VisitStatus` and `VisitService` are created for the next milestone. Old `Main` classes still exist and deletion is deferred to next milestone. |
| Storage approach and IDs | **Revise** | Kept CSV files in `data/`, linked by IDs (`P001`, staff `T1`/`N1`/`R1`/`A1`). For this milestone `patients.csv` and `staff.csv` are loaded, by `PersistenceService`, using relative paths. `patients.csv` uses one `name` column instead of separate first and last names. `visits.csv`, `waiting_queue.csv`, `treatment_history.csv` and saving (auto-save, Save button, temp-file writes) are deferred along with the visit workflow. The queue order approach (four FIFO lanes, Level 1 first) is kept. |
| Graph file format and route prediction | **Revise** | Same `from,to,weight` format and the same graph: 12 locations, 15 positive weighted, undirected connections, alternate routes, and Storage–MaintenanceRoom as the disconnected part. The file is now `data/hospital-layout.csv` (the handout's name) instead of `hospital_graph.csv`. We dropped `locations.csv` because every location appears in at least one connection. The predicted route **Entrance → Ward = 18** is kept and is a named test, disabled until Dijkstra is built. |
| Team responsibilities and major risks | **Revise** | Areas were rebalanced from Phase 1. Jalen keeps the core patient and visit models plus the queues, stack and history. Nolan keeps the graph and routing and takes over staff assignment and testing, build and documentation, which Phase 1 did not assign. Quin keeps the GUI and takes over saving and loading. Each area now has a different reviewer, an interface and a first checkpoint (see the roles table). The three Phase 1 risks are kept and moved into GitHub Issues with owners, mitigations and review dates.|

## Details

**Features working now**
- Patient intake through the GUI; duplicate IDs and bad ages are rejected with a message
- Waiting room: four `LinkedQueue` lanes, listed in the order patients will be called
- Staff assignment (least-loaded qualified staff) and undo
- Treatment history (`LinkedStack`, newest first)
- Patient search by ID (linear and binary)
- Hospital map loaded from `data/hospital-layout.csv`: 12 locations, 15 connections

**Deferred to the next milestone**
- `RoutingService.shortestPath` (Dijkstra) and the other Phase 1 route tests
  (Entrance → Pharmacy = 10, Entrance → Radiology = 13, Entrance → Storage = no route)
- Visit workflow: `Visit`, `VisitStatus` (WAITING, CALLED, IN_CARE, COMPLETED), `VisitService`
- Saving and reloading program state, including the lane-order reload test from the risk table
- Dashboard counts per triage level and free/busy staff

**Changed from the wireframes**
- The waiting-room list shows patient IDs, not visit IDs, until visits exist
- Navigation shows the graph's locations and connections; the Find Route controls come with Dijkstra
