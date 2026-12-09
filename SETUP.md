# Setup Guide

How to get the CSC226 Hospital System building, testing and running on a fresh machine.
All data in this project is fictional.

## 1. Prerequisites

| Tool | Version | Notes |
|------|---------|-------|
| JDK | **25** (LTS) | Any vendor works, e.g. Eclipse Temurin 25 (https://adoptium.net) or Oracle OpenJDK 25 |
| Maven | not required | Use the included Maven Wrapper (`mvnw` / `mvnw.cmd`), which downloads the right Maven automatically |
| IDE | optional | IntelliJ IDEA, VS Code, or Eclipse. The project does not depend on any IDE settings |

JavaFX (GUI) and JUnit 5 (tests) and Apache Commons CSV (reading the hospital layout file) are downloaded automatically through `pom.xml` the first time you build,
so nothing else needs to be installed. The first build needs an internet connection.

## 2. Check your Java version

```text
java -version
```

The output must show **25**. If it shows a different version, see Troubleshooting below.
The build checks this automatically and stops with a message if the wrong JDK is used.

## 3. Clone the repository

```text
git clone https://github.com/qxbash/CSC226-Hospital-System-Team3.git
cd CSC226-Hospital-System-Team3
```

All commands below are run from this folder (the one containing `pom.xml`).

## 4. Build, test and run

| Task | Windows (PowerShell) | macOS / Linux |
|------|----------------------|---------------|
| Clean build | `.\mvnw.cmd clean compile` | `./mvnw clean compile` |
| Run all tests | `.\mvnw.cmd test` | `./mvnw test` |
| Launch the app | `.\mvnw.cmd javafx:run` | `./mvnw javafx:run` |

When the app opens it loads the sample data from `data/` and shows how many patients, staff,
locations and connections were loaded (or an error if a file is missing). Use the tabs along the top
to switch between the Dashboard, Patient, Visit and Navigation screens.

The GUI needs a computer with a screen. It will not open in a terminal-only environment
such as GitHub Codespaces (building and testing still work there).

## 5. Project layout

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



## 6. Files, paths and line endings

- All data files are loaded by **relative path** (for example `data/hospital-layout.csv`), so the project
  works from any folder on any computer. Never use paths like `C:\Users\...` or `/Users/...`.
- Source and data files are **UTF-8**.
- `.gitattributes` keeps `mvnw` on Unix (LF) line endings and `mvnw.cmd` on Windows (CRLF) line endings,
  so the wrapper works on every operating system.

## 7. Troubleshooting

| Problem | Fix |
|---------|-----|
| Build stops with "This project needs JDK 25" | Install JDK 25 and make sure `JAVA_HOME` and `PATH` point to it; reopen the terminal |
| `mvnw.cmd` / `mvnw` is not recognized | Run the command from the folder containing `pom.xml`. In PowerShell, include the `.\` prefix |
| `permission denied: ./mvnw` (macOS/Linux) | Run `chmod +x mvnw` once |
| `mvn` is not recognized | Use the wrapper (`.\mvnw.cmd` or `./mvnw`) instead of `mvn` |
| `package ... does not exist` | Check the file's `package` line matches its folder under `src/main/java` |
| "File not found" / "Hospital layout file not found" | Run the app from the project folder (the one with `pom.xml`); data paths are relative, like `data/patients.csv` |
| IntelliJ shows no colors / folders are grey | Right-click `pom.xml` → Add as Maven Project, then set the Project SDK to 25 |
| Window does not open in Codespaces / a remote terminal | The GUI needs a screen; run it on your own computer |
| IntelliJ shows red `org.apache.commons` or `junit` imports ("Cannot resolve symbol") | Open the Maven tab and click Reload. If still red: File > Invalidate Caches > Invalidate and Restart. The command-line build is not affected |
| Maven sync fails with "Cannot run program ...jdk-27...java.exe" | Settings > Build Tools > Maven > Importing > JDK for importer = Project JDK (25), and Maven > Runner > JRE = Project JDK |


## 8. Checking a fresh clone

Before each deadline, clone the repository into a **new, empty folder** (not your usual working copy)
and follow only this guide: check `java -version`, run the tests, launch the app, and confirm the sample
data loads. Afterwards, `git status` should show no changes.
