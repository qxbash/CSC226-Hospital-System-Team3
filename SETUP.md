# Setup Guide

How to get the CSC226 Hospital System building, testing and running on a fresh machine.
All data in this project is fictional.

## 1. Prerequisites

| Tool | Version | Notes |
|------|---------|-------|
| JDK | **25** (LTS) | Any vendor works, e.g. Eclipse Temurin 25 (https://adoptium.net) or Oracle OpenJDK 25 |
| Maven | not required | Use the included Maven Wrapper (`mvnw` / `mvnw.cmd`), which downloads the right Maven automatically |
| IDE | optional | IntelliJ IDEA, VS Code, or Eclipse.  |

JavaFX is downloaded automatically through `pom.xml`; nothing to install separately.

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

The app starts on the Dashboard; use the buttons along the top to switch between the
Dashboard, Patient, Visit and Navigation screens.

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



## 6. Troubleshooting

| Problem | Fix |
|---------|-----|
| Build stops with "This project needs JDK 25" | Install JDK 25 and make sure `JAVA_HOME` and `PATH` point to it; reopen the terminal |
| `mvnw.cmd` / `mvnw` is not recognized | Run the command from the folder containing `pom.xml`. In PowerShell, include the `.\` prefix |
| `permission denied: ./mvnw` (macOS/Linux) | Run `chmod +x mvnw` once |
| `mvn` is not recognized | Use the wrapper (`.\mvnw.cmd` or `./mvnw`) instead of `mvn` |
| `package ... does not exist` | Check the file's `package` line matches its folder under `src/main/java` |
| `FileNotFoundException` for a CSV | Run from the project root, and check the path starts with `data/` |
| IntelliJ shows no colors / folders are grey | Right-click `pom.xml` → Add as Maven Project||

