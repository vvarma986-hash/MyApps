# Development workflow

## Branch policy

- `main` is the shared stable branch.
- Do not commit or push feature work directly to `main`.
- Keep one working branch, `feature/app-improvements`, alongside `main`; do not create extra permanent branches.
- Push that branch and open a pull request (PR) with `main` as its base.
- Wait for the unit-test check and review before merging. Merge the PR on GitHub, then update local `main`.

The initial project import and documentation changes are already in `main`. The old `existing-work` branch was retired; use `feature/app-improvements` for ongoing work.

Configure GitHub branch protection for `main` (Repository **Settings → Rules → Rulesets** or **Branches**, depending on the GitHub UI): require pull requests and require the `Android validation / android-validation` status check before merging. Without this repository setting, CI reports failures but GitHub may still allow a merge.

## For every change

Once, create the working branch from the latest `main` if it does not already exist:

```powershell
git checkout main
git pull --ff-only origin main
git checkout -b feature/app-improvements
```

For each task, fetch and sync the existing feature branch from `main`:

```powershell
git fetch origin
git checkout feature/app-improvements
git merge origin/main
```

Make the change and add or update focused tests for behavior that could regress. Run the tests before pushing:

```powershell
.\gradlew.bat testDebugUnitTest
```

For user-facing changes, update the relevant README or guide and keep [the UI design reference](ui-design.md) and its linked mockup consistent with the implemented behavior.

Then stage only the intended files, commit, push, and create or update a PR:

```powershell
git status --short
git add <file-or-folder-you-changed>
git commit -m "Describe the change"
git push origin feature/app-improvements
gh pr create --base main --head feature/app-improvements --fill
```

Replace the `git add` placeholder with actual changed paths. On GitHub, review the PR, confirm the automated unit-test check passed, and merge it. Continue using the same feature branch; after the merge, sync it from the updated `main` before the next task.

## What protects the code

The GitHub Actions workflow runs JVM unit tests and assembles the debug app and instrumentation tests on pushes to `feature/**` and on PRs targeting `main`. Successful runs retain an installable debug APK for 7 days. A failing check should be fixed before merging; configure `main` branch protection as described above so it is enforced. Compilation does not replace running the migration test or testing UI and backup/restore on a device. See [the testing report](testing-report.md).
