# Git and GitHub rules for the team (put this file in `docs/CONTRIBUTING.md`)

## 0. What the endterm document requires (and what it costs)

| Rule from the document | Consequence |
|---|---|
| One Git repository, one Maven multi-module build | Everything in one repo (layout in the document, section 5) |
| All work through feature branches and pull requests into a protected `main`, at least 1 approval from another member | Nobody pushes to `main`; nobody approves their own PR |
| Each member writes at least 80% of their owned service, and reviews at least one PR from every other member with real comments | Keep ownership clear in `TEAM.md`; submit review comments and approvals from a different teammate |
| Commits spread across both weeks and own PRs merged | "Contribution evidence" is worth 1.0 point of the individual grade |
| Git history is used for the contribution factor (x1.0 / x0.75 / x0.5 on the team part) | Few commits in your owned service lowers your factor |
| A secret in the Git history | -0.5 on "Security" (deleting the file later does not help, history keeps it) |
| Reused code from your own SIS must be marked in the commit message | Write it in the message, for example `reused from SIS3` |
| Team conflicts are raised with the instructor before checkpoint 2 | Raise unresolved ownership or collaboration conflicts early |
| Tag `v1.0.0` pushed 24 hours before the defence slot, `mvn verify` green on that commit | No tag: the latest commit before the deadline is graded and -0.5 |
| Commits after the tag are not graded | Do not plan fixes after the tag |

## 1. One-time setup for every member (Windows, PowerShell)

1. Install Git for Windows and create a GitHub account (use your real account, commits are credited by e-mail).
2. Tell Git who you are. **The e-mail must be the one added to your GitHub account**, otherwise your commits are not linked to you and do not count as yours:
   ```
   git config --global user.name "Your Name"
   git config --global user.email "you@example.com"
   git config --global init.defaultBranch main
   git config --global core.autocrlf true
   git config --global pull.rebase false
   ```
3. Sign in to GitHub from Git: the simplest way is HTTPS. The first `git clone` or `git push` opens a browser window (Git Credential Manager) and you log in once. (SSH keys also work, but are not needed.)
4. Check: `git config --global --list`.

## 2. Creating the repository (one person, for example C)

1. GitHub, **New repository**. Name: `online-courses-platform`. **Private.** Do **not** add a README or `.gitignore` there (we add them ourselves).
2. **Settings, Collaborators:** add the three teammates with the **Write** role, and the instructor (ask for the GitHub username) with **Read**.
3. On your computer, create the folder and the very first files **before** anything else. The first commit contains only these:

   `.gitignore`
   ```
   .env
   *.pem
   *.key
   keys/
   compose.override.yaml
   target/
   .idea/
   *.iml
   .vscode/
   *.log
   ```
   `.gitattributes` (Windows line endings break shell scripts and Docker health checks inside Linux containers):
   ```
   * text=auto
   *.sh text eol=lf
   Dockerfile text eol=lf
   ```
   `.env.example` (fake placeholders only, never real values), `README.md` (a short start), `TEAM.md`, and the `docs/` folder.
4. Initialise and push:
   ```
   cd C:\path\to\online-courses-platform
   git init
   git add .gitignore .gitattributes .env.example README.md TEAM.md docs
   git status
   git commit -m "chore: repository skeleton, gitignore, TEAM.md and design docs"
   git branch -M main
   git remote add origin https://github.com/<owner>/online-courses-platform.git
   git push -u origin main
   ```
   This is the only commit that goes straight to `main` (the branch is not protected yet).
5. **Protect `main`** right after the first push. GitHub, Settings, Branches (or Rules, Rulesets), add a rule for `main`:
   - Require a pull request before merging
   - Required approvals: **1**
   - Require conversation resolution before merging
   - Do not allow bypassing the above settings (so that administrators are also covered)
   - Block force pushes and deletion of `main`

   **Check that it works:** try `git push` of a commit to `main` from a teammate's computer, it must be rejected. Note: on a free account, protected branches in a **private** repository may be unavailable ("upgrade" message). The GitHub Student Developer Pack gives GitHub Pro for free and removes this limit; apply for it with your university e-mail. If you cannot get it, tell the instructor and follow the rules by discipline (the pull request history is still visible).
6. Optional but useful: a file `.github/CODEOWNERS` that automatically asks the service owner to review changes in their service:
   ```
   /identity-service/    @github-user-of-A
   /enrollment-service/  @github-user-of-B
   /catalog-service/     @github-user-of-C
   /payment-service/     @github-user-of-D
   /docs/                @github-user-of-B
   ```

## 3. The secret guard (everyone installs it once)

The hook blocks a commit that contains `.env`, `*.pem`, `*.key`, or a line like `password: something`. Put this file into the repository as `infra/hooks/pre-commit` (commit it in a PR) and then every member runs once:
```
git config core.hooksPath infra/hooks
```
`infra/hooks/pre-commit`:
```sh
#!/bin/sh
bad=$(git diff --cached --name-only --diff-filter=ACM | grep -E '(^|/)\.env$|\.pem$|\.key$|(^|/)keys/')
if [ -n "$bad" ]; then
  echo "Blocked: secret-like files are staged:"
  echo "$bad"
  exit 1
fi
if git diff --cached -U0 | grep -E -i '^\+.*(password|secret|api[_-]?key)[a-z_]*[[:space:]]*[:=][[:space:]]*[^[:space:]$?]' | grep -v -i 'change-me' > /dev/null; then
  echo "Blocked: a hard-coded password or secret may be staged. Use an environment variable."
  exit 1
fi
exit 0
```
Values like `${DB_PASSWORD}` and placeholders containing `change-me` pass. Also always run `git status` and `git diff --staged` before committing and look at what you add.

## 4. Starting work: clone

Every other member:
```
git clone https://github.com/<owner>/online-courses-platform.git
cd online-courses-platform
git config core.hooksPath infra/hooks
```
(IntelliJ: File, New, Project from Version Control, paste the URL.)

## 5. The daily workflow (for every task)

```
git switch main
git pull
git switch -c feature/enrollment-create-endpoint

# ... write code, run the tests ...

git status
git add enrollment-service/src enrollment-service/pom.xml
git diff --staged
git commit -m "enrollment: add POST /enrollments with validation"
git push -u origin feature/enrollment-create-endpoint
```
Then on GitHub: **Compare & pull request**, a clear title, a short description (what and why, how you tested), **request a review from a teammate**.

**Branch names:** `feature/<service>-<what>`, `fix/<service>-<what>`, `docs/<what>`, `chore/<what>`.

**Commit messages:** a short subject in the imperative, with the service as prefix: `catalog: add seat reservation query`, `identity: add BCrypt password encoder (reused from SIS3)`, `fix(payment): reject refund of a failed payment`. Rules:
- One logical change per commit, commit **often** (several times a day). A single huge commit before the deadline looks like no work.
- Reused code from your own SIS or practice must say so in the message.
- Pair work: add the trailer line `Co-authored-by: Name <email>` at the end of the message.
- Do not use `git add .` blindly. Never commit `target/`, `.idea/`, `.env`, keys, logs.

**Keep your branch current** (do this before asking for a review, and whenever `main` moved):
```
git fetch origin
git merge origin/main
```
Resolve conflicts in IntelliJ (Git, Resolve Conflicts), run the build, commit the merge, push.

**Small pull requests.** One feature or fix per PR, ideally under 400 changed lines, merged within a day. This also keeps the history spread across both weeks.

## 6. Reviews (this is graded)

- The reviewer is **never** the author. A PR needs **1 approval** to merge. Rotate reviewers, everybody reviews everybody.
- A real review has comments, not only a click on Approve: use the **Files changed** tab, write inline comments (a question, a bug, a suggestion), then choose **Approve** or **Request changes**.
- The author answers every comment and pushes fixes to the same branch, then resolves the conversation.
- What to check: tests present and passing, no secrets, migrations are new files and old ones are never edited, errors use the shared format, no domain logic in `common`, the layers are respected (web, app, domain, infra), the change touches the author's own area.
- Merge with **Create a merge commit** (or **Rebase and merge**) so that the individual commits stay visible. Avoid **Squash and merge** for large PRs: the contribution factor uses the commit history. Then press **Delete branch**.
- After a merge, everybody: `git switch main` and `git pull`.

## 7. When something goes wrong

| Problem | What to do |
|---|---|
| `git push` to `main` is rejected | Correct, that is the protection. Create a branch and open a PR |
| You committed on `main` locally by mistake | `git switch -c feature/my-change` (keeps the commit), then `git switch main` and `git reset --hard origin/main`, then push the feature branch |
| Merge conflict | Fix in IntelliJ, `git add`, `git commit`, push. Ask the author of the other change if unclear |
| Wrong commit message (not pushed yet) | `git commit --amend` |
| Undo a pushed commit | `git revert <hash>`, never rewrite pushed history on shared branches |
| **A secret was committed** | Rotate it at once. If the repository is still young (first days), the cleanest fix is to delete the repository and create it again from a clean folder. Later: remove the file from all history with `git filter-repo` (`pip install git-filter-repo`, `git filter-repo --path .env --invert-paths`), temporarily allow the force push, `git push --force`, and everybody re-clones. Do it **before the tag**. Telling the instructor early is better than being found |
| A big file or `target/` was committed | Same as above for history; add it to `.gitignore` first |

Never use `git push --force` on `main` or on somebody else's branch.

## 8. Optional bonus: CI on every pull request (cheap bonus item)

File `.github/workflows/ci.yml`:
```yaml
name: CI
on:
  pull_request:
  push:
    branches: [main]
jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: 21
          cache: maven
      - run: mvn -B verify
```
GitHub runners have Docker, so Testcontainers tests work. After the first green run you can add this check as required in the branch rule (Require status checks to pass, select `build`). Add it only after `mvn verify` works locally.

## 9. Code freeze and the tag (Day 14, 24 hours before the defence slot)

1. All PRs are merged. Everybody stops pushing.
2. **Fresh-clone test** by one member, on a clean folder:
   ```
   cd $env:TEMP
   git clone https://github.com/<owner>/online-courses-platform.git fresh-check
   cd fresh-check
   copy .env.example .env
   docker compose up --build
   ```
   All containers must be healthy, and the demo scenario from `http/` must run. In another window: `mvn clean verify` must pass.
3. Create and push the tag on the verified `main` (the latest commit):
   ```
   git switch main
   git pull
   git tag -a v1.0.0 -m "Code freeze: endterm project"
   git push origin v1.0.0
   ```
4. Check on GitHub (the **Tags** list) that `v1.0.0` points to the right commit. If you must fix the tag **before the deadline**: `git tag -d v1.0.0`, `git push origin :refs/tags/v1.0.0`, then create it again.
5. After the tag nothing is graded, so do not push more work.

## 10. Submission checklist

- [ ] Repository link sent, instructor added as collaborator (Read)
- [ ] Layout as in the document: `common/`, `gateway/`, four services, `infra/`, `docs/` (`architecture.md`, `adr/` with at least 2 files, `flow.md`), `http/`, `docker-compose.yml`, `.env.example`, `TEAM.md`, `README.md`
- [ ] README: how to run, URLs, demo users and passwords
- [ ] No secret anywhere in the history (search: `git log -p | findstr /i "password secret"` and look)
- [ ] Every member has commits across both weeks and merged PRs and reviews
- [ ] Tag `v1.0.0` pushed, `mvn verify` green on it
- [ ] Slides (at most 10) and the private peer-evaluation forms, outside the repository
