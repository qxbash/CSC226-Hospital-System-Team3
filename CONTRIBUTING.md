# Contributing

How our team works on this repository. Everyone follows these rules, including the team lead.

## The short version

1. Pick or create an **issue**.
2. Make a **branch** from the latest `main`.
3. Make small **commits** with clear messages.
4. Open a **pull request**, fill in the template, and ask a teammate to review.
5. The reviewer **approves** (Review changes → Approve) with a comment.
6. Update from `main`, rerun the tests, **merge**, and delete the branch.

## Issues

Every piece of work starts as a GitHub Issue. An issue describes **one** outcome and includes:

- **What "done" looks like** (acceptance checks)
- **Owner** (set as the assignee) and **reviewer**
- **Dependencies**: other issues that must be done first

Risks are also tracked as issues (label `risk`) with an owner, a mitigation task and a review date.
Blockers and dependencies stay visible in the Issues tab.

## Branches

- Never work directly on `main`.
- Branch from the latest `main`:
  ```
  git checkout main
  git pull
  git checkout -b feature/patient-intake
  ```
- Use readable names with a prefix:
  - `feature/...` new features (e.g. `feature/graph-loader`)
  - `fix/...` bug fixes (e.g. `fix/queue-reload-order`)
  - `test/...` tests only (e.g. `test/dijkstra-cases`)
  - `docs/...` documentation only
- Keep branches short-lived and merge them within a few days.

## Commits

- One coherent change per commit.
- Write a clear message that says what changed, with a prefix:
  - `feat: load weighted graph from CSV`
  - `fix: reject duplicate patient IDs`
  - `test: add GraphLoader count test`
  - `docs: update SETUP troubleshooting`
- Never commit passwords, tokens, IDE files, real patient data, generated files (`target/`) or absolute paths.

## Pull requests

- Keep pull requests small and focused. Don't mix unrelated GUI, storage, graph and documentation changes.
- Fill in the pull request template:
  - **What changed**
  - **How to run it**
  - **What you tested**
  - **Open concerns**
- Add **screenshots** for any change to the GUI.
- Before asking for review, check:
  - [ ] Branch is based on current `main`
  - [ ] `.\mvnw.cmd clean test` (or `./mvnw clean test`) passes
  - [ ] New behavior has tests, or the PR says why not yet
  - [ ] No generated files, secrets, real data or absolute paths
  - [ ] Docs updated if setup, data formats or method names changed

## Reviews

- Every pull request needs **one approval from a teammate** before it can be merged (`main` is protected).
- Use **Review changes → Approve** (or Request changes) and leave a comment. A plain comment is not an approval.
- The reviewer checks:
  - **Behavior**: does it do what the issue says?
  - **Design boundaries**: the GUI only calls services; file reading stays in persistence
  - **Tests**: present and passing
  - **Paths**: relative (`data/...`), never `C:\Users\...`
  - **Readability**: clear names and short comments
- Resolve all review comments before merging.

## Merging

1. Update your branch from `main`:
   ```
   git pull origin main
   ```
2. Rerun the full test suite: `.\mvnw.cmd clean test`
3. Merge the pull request on GitHub.
4. Delete the branch.

Never merge anything that fails to compile or breaks existing tests.

## Shared method names

If two people's work depends on the same class or method (for example the GUI calling the waiting room),
agree on the method names and parameters **first**, then build. If you need to change a shared method,
tell the people who use it before you open the pull request.

## Integration

At least **twice a week**, everyone pulls `main` and runs the full app together:

```
git checkout main
git pull
.\mvnw.cmd clean test
.\mvnw.cmd javafx:run
```

If `main` breaks, whoever merged the last change fixes it first, before starting anything new.