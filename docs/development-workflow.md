# Development workflow

## Branch policy

- `main` is the shared stable branch.
- Do not commit or push feature work directly to `main`.
- Make a separate short-lived `feature/<description>` branch from the latest `main` for each task.
- Push that branch and open a pull request (PR) with `main` as its base.
- Wait for the unit-test check and review before merging. Merge the PR on GitHub, then update local `main`.

The initial project import from `existing-work` has been merged into `main`; `existing-work` served as the feature branch for that import. Do not use it as a permanent work branch. Create a new feature branch from the latest `main` for each task.

Configure GitHub branch protection for `main` (Repository **Settings → Rules → Rulesets** or **Branches**, depending on the GitHub UI): require pull requests and require the `unit-tests` status check before merging. Without this repository setting, CI reports failures but GitHub may still allow a merge.

## For every change

Start from an up-to-date `main` and choose a new descriptive branch name:

```powershell
git switch main
git pull --ff-only origin main
git switch -c feature/short-description
```

Make the change and add or update focused tests for behavior that could regress. Run the tests before pushing:

```powershell
.\gradlew.bat testDebugUnitTest
```

Then stage only the intended files, commit, push, and create a PR:

```powershell
git status --short
git add <file-or-folder-you-changed>
git commit -m "Describe the change"
git push -u origin feature/short-description
gh pr create --base main --head feature/short-description --fill
```

Replace `short-description` consistently with the same branch suffix; replace the `git add` placeholder with actual changed paths. On GitHub, review the PR, confirm the automated unit-test check passed, and merge it. For the next task, return to the updated `main` and create another new feature branch. Do not reuse the previous feature branch.

## What protects the code

The GitHub Actions workflow runs the JVM unit tests on pushes to `feature/**` and on PRs targeting `main`. A failing check should be fixed before merging; configure `main` branch protection as described above so it is enforced. The current unit tests cover financial calculator behavior only; they do not replace device, UI, database migration, or backup/restore tests. See [the testing report](testing-report.md).
