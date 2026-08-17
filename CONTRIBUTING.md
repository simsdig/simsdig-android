# Contributing — from Ticket to Play Store

This is the only reference for the process: branch names, commits, PRs, merges, versions, cutting a
release, and publishing. If another document disagrees with this file, this file is right.

Ticket fields (Type, Priority, Stage, Description, closing comment) follow the YouTrack ticket
standard in [AND-A-2](https://reebel.youtrack.cloud/articles/AND-A-2) — follow it, do not invent
your own format.

---

## Flow map

```
  ticket AND-nn (YouTrack)
        │
        ▼
  branch AND-nn  ← from develop
        │   commit: type(scope): description
        │   versionCode +1  +  one new block on top of CHANGELOG
        ▼
  PR to develop ──[ CI: build + version-and-changelog ]──► SQUASH merge ──► delete branch
        │
        ▼
  push develop ──[ CI: build → Play track alpha ]──► closed testing
        │                                     └──► recordBuild → BUILD_HISTORY.md
        ▼
  cut release  (versionName + versionCode + one CHANGELOG block, one commit)
        │
        ▼
  PR develop → main ──[ CI: build + version-and-changelog ]──► MERGE COMMIT (--no-ff)
        │
        ▼
  push main ──[ CI: PROMOTE the alpha artifact → production ]──► users
                                          └──► tag vX.Y.Z + GitHub Release
```

> `main` never uploads a bundle. It promotes the one `develop` already sent to `alpha`, because
> Play refuses a `versionCode` it has seen — and because users should receive the build the
> testers actually ran. Between cutting a release and merging it into `main`, **nothing may be
> merged into `develop`**: the promotion takes whatever sits on `alpha` last.

---

## File map

| File | What it holds | Written by |
|---|---|---|
| `build_info.gradle.kts` | `appVersionName` + `appVersionCode` — the only source of the version | by hand, every PR (`versionCode` +1) |
| `CHANGELOG` | release notes, one block per `versionCode`; the GitHub Release body is read from here | by hand, every PR |
| `BUILD_HISTORY.md` | history of every published build | **automatic** (`recordBuild`) — do not edit |
| `app/src/main/play/release-notes/id-ID/default.txt` | the "What's new" text testers and users read in Play, in Indonesian, max 500 characters | by hand, when you cut a release |

> The old `.docs/RELEASE_NOTES.md` was deleted; its content (releases 2.0.0–2.1.0) moved into
> `CHANGELOG`. Do not create it again — release notes live in one place only.

---

## 1. Take a ticket

All work starts from a ticket in the **`AND`** project (YouTrack).

- One Task should be one PR. If you must split it, write why in a ticket comment.
- Small work without a ticket (documentation, CI tweaks, cleanup) may run without a ticket. That
  changes the branch name and the PR title — see steps 2 and 5.

### Workflow Stage

```
To Do → In Progress → Code Review → Waiting for Test → Testing by QA → Need Approval
      → Ready to Merge → Done                        (or Canceled, from any stage)
```

Who holds the ticket in each stage, and what has to be true to enter and to leave it, is described in
the [Workflow Stage](https://reebel.youtrack.cloud/articles/AND-A-3) article. What matters here:

| Stage | Move the ticket here when |
|---|---|
| `To Do` | the ticket is written. No branch yet. |
| `In Progress` | you start coding — branch `AND-<n>` exists (step 2). Not when the ticket is created. |
| the five middle stages | the PR is open: under review, waiting to be tested, being tested, waiting for sign-off, or cleared and waiting only for the merge. |
| `Done` | merged into `develop` and published to track `alpha` (step 7). Close it with the comment format in [AND-A-2](https://reebel.youtrack.cloud/articles/AND-A-2). |
| `Canceled` | the work is abandoned or no longer wanted. Say why in a comment. |

- Move the stage yourself, as it happens. A ticket sitting in a stage that is no longer true is worse
  than no stage at all.
- Going back is normal. If review or testing finds a problem, move the ticket back to `In Progress`
  and say why in a comment.
- While the PR is open the ticket is never `Done`. `Done` means merged, not released to users: which
  release carried it is answered by `CHANGELOG` and the `vX.Y.Z` tag, not by the ticket stage.

---

## 2. Branch naming

| Case | Branch name | Branched from |
|---|---|---|
| Has a ticket | `AND-<n>` — e.g. `AND-95` | `develop` |
| No ticket | `chore/<kebab-case>` — e.g. `chore/bump-agp` | `develop` |

```bash
git switch develop && git pull
git switch -c AND-95
```

The rule is: **ticket number only**. No type prefix, no description. This is the convention used by
almost the whole history of this repo.

> Two old branches on the remote — `fix/extracurricular-advisor-list` and `fix/session-scope-cache` —
> break this pattern. They are leftovers, not a precedent. Do not copy them.

---

## 3. Development

Read the architecture rules (module topology, forbidden dependencies, feature folder structure, MVVM
style, Koin, navigation) **before** you build a new feature.

Required build check before you open a PR:

```bash
./gradlew :feature:<name>:assembleDevelopmentDebug
```

If the change touches `:app` or more than one module, also run `:app:assembleDevelopmentDebug`.
Green here is the minimum. It does not replace running the app yourself.

---

## 4. Commit

Use **Conventional Commits**:

```
type(scope): description
```

| Type | Used for |
|---|---|
| `feat` | new feature |
| `fix` | bug fix |
| `docs` | documentation change |
| `style` | formatting/whitespace, no behavior change |
| `refactor` | code change that adds no feature and fixes no bug |
| `test` | add or fix tests |
| `chore` | build, dependencies, tooling, release |

**Scope** = module/feature name, lowercase. Scopes already in use:

`attendance` · `cbt` · `lms` · `letter` · `home` · `profile` · `auth` · `directory` · `qrscan` ·
`notification` · `extracurricular` · `achievement` · `jadwal` · `roombooking` · `designsystem` ·
`network` · `error` · `api` · `access` · `upload` · `core` · `release`

Reuse an existing scope when it fits. Add a new scope only when there really is a new module or area.

**Subject rules**

- lowercase, imperative, no period at the end;
- describe the result the user sees, not the files you touched;
- one commit = one logical change (atomic).

```
✅ feat(attendance): rebuild the requirement checklist around one action card
✅ fix(attendance): trust the punch response for the gate it just stamped
✅ chore(release): cut release 2.1.0 (137)
❌ fix(attendance): update AttendanceMapper.kt        ← the code change, not the result
❌ Fix bug.                                            ← no type/scope, not clear
```

Write subjects in English, like most of the existing history.

**The ticket number is not required in a commit** — it belongs in the PR title. The ticket number
still shows up in the `develop` history, because a squash merge uses the PR title as the commit
subject and appends the PR number:

```
fix(cbt): adopt the exam attempt reset change #AND-96 (#87)
```

---

## 5. Pull request

**Title** — same as a commit, plus the ticket number at the end:

```
type(scope): description #AND-ID
```

```
feat(cbt): adopt the exam attempt reset change #AND-96
```

Work without a ticket is the only exception: its title has no `#AND-ID`.

**PR body** — use [`.github/PULL_REQUEST_TEMPLATE.md`](.github/PULL_REQUEST_TEMPLATE.md). It fills in
automatically when you open the PR. Fill in every section. Do not delete them.

**Required: raise the version and add a CHANGELOG block.** Every merged PR uploads a bundle to Play,
and Play rejects an upload whose `versionCode` is not higher than the last one. So every PR carries
its own version — two edits on top of your code change:

1. In `build_info.gradle.kts`, raise **`appVersionCode` by 1**. Leave `appVersionName` alone; it only
   moves when you cut a release (step 8).
2. At the **top** of `CHANGELOG`, add a block for that new code, with the `versionName` that is in
   `build_info.gradle.kts` right now. A line of `=` separates it from the block below:

```
Version Code : 138
Version Name : 2.1.0

- AND-96 Return to the exam page instead of retrying when a teacher resets an attempt

========================================================
```

How to write the lines:

- One line per ticket, **ticket id first**, then the description. The ids make a column down the left
  edge that you can scan against YouTrack.
- A range is fine when one change really spans several tickets — `AND-47..AND-54` — and so is a comma
  list: `AND-56, AND-69`.
- Work without a ticket uses the PR number instead: `#88`. Work with neither just starts with the
  description.
- Describe the outcome the user sees, not the code change. One sentence per line.
- `Version Code : <n>` and `Version Name : <x.y.z>` are parsed by Gradle. Keep exactly that spelling
  and spacing, or the block will not be found.

Check it before you push — `./gradlew -q printChangelogSection` must print your lines. CI runs the
same task, plus the versionCode check, on every PR (job `version-and-changelog`). There is no
exemption label: every PR publishes, so every PR needs both edits.

**Expect a coverage comment.** Every PR gets one comment titled **Code Coverage**, edited in place on
each push, with two numbers: coverage of the whole project and coverage of the lines this PR changed.
It is a note, not a gate — nothing about it can turn the `build` job red. See
[Code coverage](#code-coverage) for what the numbers mean and how to move them.

Before you ask for review: run the app yourself, read your own diff again, and make sure the branch
has no conflict with `develop`. The debug APK from the PR build is attached to the run as the
artifact `app-development-debug` (kept 5 days) if a reviewer wants to try it.

---

## 6. Merge into `develop`

| Rule | Why |
|---|---|
| **Squash merge**, always | One ticket = one commit on `develop`. WIP history ("fix typo", "try again") stays out, and reverting one feature is one revert. |
| **Delete the branch** after the merge | A squashed branch already exists inside `develop` in another shape. Keeping it only fills the branch list with junk. |
| **No direct push** to `develop` | Everything goes through a PR, so the build and the version-and-changelog check cannot be skipped. |

Right now 13 stale `AND-*` branches sit in local checkouts, because this delete step was never done.
Clean up from time to time:

```bash
git switch develop && git pull --prune
git branch -d AND-95            # local branch that is already merged
```

### Install the pre-push guard

Nothing on GitHub enforces "no direct push". Branch protection and rulesets need GitHub Pro on a
private repository, and this one is private on a personal account — the API answers `403 Upgrade
to GitHub Pro` and every branch reports `protected = false`. So the rule is enforced locally, by
`.githooks/pre-push`, which refuses a push whose destination is `develop` or `main`.

The hook is committed, but the setting that activates it is per-clone and cannot be. **Run this
once after cloning:**

```bash
git config core.hooksPath .githooks
```

Check it took — this must be refused, not pushed:

```bash
git push --dry-run origin HEAD:develop
```

Be honest about what this is: a guard on the clone it is installed in. A machine that skipped the
setup line has no protection at all, and neither does anything pushing from outside this checkout.
It catches the push you did not mean to make, which is the failure that actually happens here —
it does not make the rule unbreakable. If a real guarantee is ever needed, that means GitHub Pro
or a public repository, nothing else.

When a push genuinely has to bypass it, say so out loud rather than quietly:

```bash
ALLOW_DIRECT_PUSH=1 git push origin develop
```

Never reach for `--no-verify` instead. That switches off every hook, not this one.

---

## 7. Automatic publish to closed testing

Every push to `develop` (that is, every merged PR) is built and uploaded to Play Store track
**`alpha`** — closed testing. There is no manual step.

How to confirm it really shipped:

1. **GitHub → Actions** → the run for that push. Job `build` green, then job `release` green.
2. **Play Console → Testing → Closed testing** → track alpha. The new release appears as
   `<versionName> (<versionCode>)`, e.g. `2.1.0 (137)`.
3. **`BUILD_HISTORY.md`** on `develop` gets one more row (written by job `record-build`).

If the publish job ever fails with a versionCode complaint, a PR reached `develop` without raising
`appVersionCode` — see step 5.

---

## 8. Cut a release

Do this on its own branch, off `develop`, when what is on `develop` is good enough for production. It
is an ordinary PR with one extra move: `versionName` changes too.

1. **Raise both versions** in `build_info.gradle.kts` — `appVersionCode` +1 like in any other PR
   (step 5), **and** `appVersionName` to the new release version (SemVer). This is the only step that
   touches `appVersionName`.
2. **Add one block** at the top of `CHANGELOG` for that pair. Its lines summarise what the whole
   release contains, not just this commit. That block becomes the body of the GitHub Release, so
   write it as the release note people will read.
3. **Rewrite the Play "What's new" text** in `app/src/main/play/release-notes/id-ID/default.txt`.
   This one is **in Indonesian**, because the people reading it are Indonesian users and testers,
   and Play cuts it off past **500 characters**. Gradle Play Publisher uploads it with the bundle,
   so there is nothing to paste into the Play Console by hand. Two audiences, two texts: the
   CHANGELOG block is for developers, this file is for users.
4. **Verify locally** before you push:

   ```bash
   ./gradlew -q printAppVersion          # must print "2.2.0 145"
   ./gradlew -q printChangelogSection    # must print the block you just wrote
   ```
5. **One dedicated commit**, with no other change mixed in:

   ```
   chore(release): cut release 2.2.0 (145)
   ```
6. Land it on `develop` through a normal PR (squash merge), like any other PR.

---

## 9. PR `develop` → `main`

Once the release-cut commit is on `develop`, open a PR from `develop` to `main`.

- Title: `chore(release): release 2.2.0 (145)`.
- The **`version-and-changelog`** check must be green — the same job as on every other PR, only here
  it compares against `main` (see [CI jobs](#ci-jobs)).
- **Merge with a merge commit (`--no-ff`), NOT a squash.**

Why is this different from a feature PR? A squash creates a new commit with a new sha. If `main` is
squashed, its history becomes a different branch from `develop`, and every later release has to fight
conflicts that do not really exist. A merge commit makes every sha on `develop` exist on `main` as
well — `main` is always a superset of `develop`, and "what is already live in production" can be
answered with `git merge-base` instead of guesswork.

---

## 10. Publish to users, tag & GitHub Release

A merge into `main` **promotes** the artifact that already sits on `alpha` to **`production`**; see
[Branch, flavor, and track](#branch-flavor-and-track). Nothing is uploaded: the bundle the testers
have been running is the one that moves. After a successful promotion, CI automatically:

1. creates an **annotated tag** `vX.Y.Z` (e.g. `v2.1.0`) on that merge commit;
2. creates a **GitHub Release** for that tag — title `<versionName> (<versionCode>)`, body taken from
   `./gradlew -q printChangelogSection` (the `CHANGELOG` block of that version, as is), with the
   R8 `mapping.txt` attached so crash stack traces from that version stay readable later.

The run on `main` does still compile the bundle, for one reason only: that `mapping.txt`. Play
already has the mapping from the `alpha` upload, but the GitHub Release attachment needs a local
copy, and there is no bundle on `main` to take it from once the upload is gone. Same commit, same
tree, same pinned toolchain as the `develop` run, so the mapping describes the artifact being
promoted. The bundle itself is thrown away — it is never sent anywhere.

**No tag is ever created by hand.** If you need a tag, fix the flow. Do not run `git tag` yourself —
a manual tag will differ from the one job `tag-and-release` uses. That job is safe to re-run: if the
tag already exists, it stops without overwriting anything.

How to confirm:

| Check | Where |
|---|---|
| Promotion & tag green | GitHub → Actions, the run for the push to `main` |
| Tag & release appear | GitHub → Releases, `v2.1.0` with the CHANGELOG content |
| Bundle reached production | Play Console → Production, the release named `<versionName> (<versionCode>)` — the same pair `./gradlew -q printAppVersion` prints |

### Rollout: full for testers, staged for the public

Tester tracks upload as `COMPLETED` — full rollout, because testers need everything. That is the
only thing the `play {}` block in `app/build.gradle.kts` decides, and it applies to the `alpha`
upload from `develop`.

The rollout to the public is decided by the **release job**, on the promotion, not here:

```
--release-status inProgress --user-fraction 0.2
```

The release goes to 20% of users first, and the rest is **raised by hand in Play Console**
(20% → 50% → 100%) once you are sure there is no crash spike. This is the last brake before a build
reaches every school. If something is wrong in the first 20%, halt the rollout in Play Console and
fix it the normal way — branch off `develop` → PR → cut a new release → PR to `main`. Play still
reviews the bundle before it really goes live, so "published" on GitHub is not the same as
"downloadable".

> **The first release to production has no brake.** Play Console: *"Staged rollouts can only be used
> for app updates, not when publishing an app for the first time."* Until `production` holds a
> release, the job passes `--release-status completed` and the release goes out in full. Changing it
> to the staged form above is the first thing to do after the first release lands — the line in
> `.github/workflows/android-ci.yml` says so too.

---

## Versions: `versionName` & `versionCode`

Both live **only** in `build_info.gradle.kts`. `app/build.gradle.kts` only reads them from
`rootProject.extra` — never write a version number there.

**The rule: `versionCode` +1 on every pull request, `versionName` only when you cut a release.**
Several versionCodes therefore share one versionName — `2.1.0` may ship as 137, 138 and 139 before
`2.2.0` starts. That is normal, not a mistake. It has to work this way because every merge into
`develop` publishes to Play, and Play rejects an upload whose versionCode is not higher than the last
one: if the number only moved at release time, the second PR merged after a release would fail to
publish.

| | `versionName` | `versionCode` |
|---|---|---|
| Shape | SemVer, e.g. `2.1.0` | integer, e.g. `137` |
| Seen by users | yes (Play Store, About page) | no, only Play and the system |
| Goes up when | you cut a release | **+1 on every pull request** |
| May go down / repeat | no | no — Play rejects it |

SemVer in this project:

| Part | Goes up when |
|---|---|
| **MAJOR** (`3`.0.0) | large rework |
| **MINOR** (2.`2`.0) | new feature |
| **PATCH** (2.1.`1`) | fixes |

Job `version-and-changelog` enforces both halves on every PR — see [CI jobs](#ci-jobs). The two files
must never disagree.

---

## Branch, flavor, and track

| Branch | How code gets in | How it reaches Play | Play track | Audience |
|---|---|---|---|---|
| `develop` | squash merge from `AND-<n>` | uploads a new bundle | `alpha` | closed testing |
| `main` | merge commit from `develop` | **promotes** the `alpha` artifact | `production` | all users |

**Why `main` promotes instead of uploading.** It cannot upload. The `versionCode` on `main` reached
`alpha` from the `develop` run of the same commit, and Play refuses a `versionCode` it has already
seen; Gradle Play Publisher fails the build rather than guessing. Promotion turns that constraint
into the right behaviour anyway — users get the artifact the testers ran, not a recompilation.

There is no open-testing (`beta`) step. It existed only while the `production` track could not
accept releases; open testing would now add a public install door to an app that carries pupil data,
without adding a single tester who is not already on `alpha`.

### Naming trap: "Production" ≠ the production track

The upload task is called **`publishProductionReleaseBundle`** and the promotion task
**`promoteProductionReleaseArtifact`**. The word **"Production" in both is the *flavor* name, not the
Play Store track.** The track is set separately through the environment variable **`PLAY_TRACK`**
(default `alpha` when unset).

Use the per-variant task name, never the bare `promoteArtifact`: that one is documented as
"Promotes a release for all variants" and would drag the `development` flavor along —
`com.simsdig.app.dev` is not an app on Play. Run `./gradlew :app:tasks --group publishing` to see
the real list.

The two flavors:

| Flavor | applicationId | versionName | Server | Built by | Used for |
|---|---|---|---|---|---|
| `development` | `com.simsdig.app.dev` | `2.1.0-dev` | staging, always | `develop` | daily builds / local testing |
| `production` | `com.simsdig.app` | `2.1.0` | whichever school is picked | `main` | everything uploaded to Play (alpha **and** production) |

### Each branch compiles its own flavor

The `build` job derives its variants from the branch — `github.base_ref` on a pull request (the
**target**, not the source), `github.ref_name` on a push:

| Branch | assembled | linted | extra tests |
|---|---|---|---|
| `develop` | `developmentDebug`, `developmentRelease` | `lintDevelopmentDebug` + whole-project `lint` | — |
| `main` | `productionDebug`, `productionRelease` | `lintProductionDebug` + whole-project `lint` | `testProductionDebugUnitTest` |

Three things follow from that, and each of them is the point:

- The pull-request APK carries the flavor of the branch it is going into, and its artifact name says
  which (`app-development-debug` / `app-production-debug`). It used to be hardcoded to development,
  so a reviewer on a PR into `main` downloaded the wrong app.
- The release variant is compiled on every push and pull request, not only inside the publish job.
  R8 and resource shrinking break builds that assemble cleanly in debug; no keystore is needed
  because `:app` attaches a `signingConfig` only when `KEYSTORE_FILE` and friends are set, so the
  artifact comes out unsigned instead of the build failing.
- `lint<Flavor>Debug` is run **alongside** plain `lint`, never instead of it: that task exists only
  in the three modules with the `environment` dimension, and running it alone would silently stop
  linting the other eighteen.

Coverage is the exception: `:koverXmlReportCoverage` measures `developmentDebug` on both branches,
because a report that changes units between branches cannot be compared. `main` therefore also runs
`testProductionDebugUnitTest`, so the production half of the flavor-dependent auth tests is executed
by the branch that ships it.

Publishing does **not** follow the branch. `develop` uploads the `productionRelease` bundle to alpha
and `main` promotes that same artifact, because `com.simsdig.app.dev` is not an app on Play.

---

## Invariant: `main` never takes a direct commit

The only way into `main` is a merge from `develop`. No direct commits, no hotfix pasted onto `main`,
no manual tags. Even an emergency fix goes: branch off `develop` → PR → `develop` → cut a release →
PR to `main`.

Because of that, `BUILD_HISTORY.md` is only ever written on `develop`: job `record-build` always
checks out `develop` and commits there, **including for builds that came from `main`** (the row still
records the release track used, and the sha that was really built — CI passes it with `-Pcommit`,
because `develop`'s HEAD is a different commit). `main` picks those rows up later, with the next
release merge. The build history on `main` is one release behind on purpose. That is not a bug.

---

## CI jobs

All five live in `.github/workflows/android-ci.yml`.

| Job | Runs on | What it does |
|---|---|---|
| `build` | every PR and push | unit tests, coverage, lint, and the debug **and** release APK of the branch's flavor — see [Each branch compiles its own flavor](#each-branch-compiles-its-own-flavor). On a PR it also comments the coverage numbers and uploads `app-<flavor>-debug`. |
| `version-and-changelog` | every PR, to `develop` and `main` alike | two checks. **1.** `appVersionCode` is higher than on the base branch — read from `build_info.gradle.kts` with a regex, and a base branch without that file counts as 0. **2.** `./gradlew -q printChangelogSection` succeeds — it fails when there is no `Version Code : <n>` block for the current version, or the `Version Name` line next to it disagrees with `build_info.gradle.kts`. |
| `release` | push to `develop` / `main` | on `develop`, builds and uploads the bundle to `alpha`. On `main`, uploads nothing: it builds the bundle only to keep its R8 `mapping.txt`, then promotes the artifact already on `alpha` to `production`. |
| `record-build` | after `release` | runs `recordBuild` and commits one row to `BUILD_HISTORY.md` on `develop`. |
| `tag-and-release` | after `release`, `main` only | creates the annotated tag `vX.Y.Z` and the GitHub Release, with `mapping.txt` attached. |

---

## Code coverage

Coverage is **measured and reported, never enforced**. Nothing here can fail a build.

### What happens on every PR

The `build` job runs one command:

```bash
./gradlew :koverXmlReportCoverage
```

That task depends on the unit tests, so the tests still run inside it — a failing test still fails
the job, exactly as `./gradlew test` used to. What it adds is a single merged report covering all 21
modules, written to `build/reports/kover/reportCoverage.xml` in Kover's JaCoCo-compatible format.
`madrapps/jacoco-report` then reads that file and leaves **one** comment on the PR, titled
**Code Coverage**, updated in place on every push instead of piling up one comment per push. The same
numbers are copied into the workflow summary.

**The comment and the HTML report count different things.** `madrapps/jacoco-report@v1.8.0` can only
report **instruction** coverage; Kover's HTML report, and the per-module baseline on the issue, count
**lines**. The two track each other but are not the same number, and neither is reliably the higher
one: 4.67% against 5.64% at `versionCode` 141, 11.02% against 10.94% at 142. Same report, two units.
The counter is selectable only on the action's unreleased main branch, so this stays until a release
carries `coverage-counter-type`.

Both minimums are set to `0`, and the step is `continue-on-error`. So a low number, or a reporter
outage, or an organisation policy that takes write access away from `GITHUB_TOKEN`, all end the same
way: no comment, green build. Read the comment, do not obey it.

### Why there is no threshold

The first measured baseline was **5.64%** of lines (2,012 of 35,686, `versionCode` 141). It reads
**10.94%** today (2,012 of 18,389, `versionCode` 142) — not one test later, only a denominator that
stopped counting Compose. A threshold picked before a baseline exists only teaches everyone to lower
the threshold. Writing the missing tests is tracked as its own tickets, off the back of that
baseline — not as a number in this file.

The denominator is still not 100% reachable, so do not read a shortfall as neglect. `:core:designsystem`
keeps 630 lines of design tokens — colours, the type scale, spacing — that a test can only restate;
`@Preview` fixtures, permission helpers and thin wrappers over Android framework APIs sit at zero for
the same reason. That residue is small enough to ignore now, which it was not before.

### What counts

Measured: `domain/**`, `data/mapper/**`, `data/repository/**`, `ui/*ViewModel` + `ui/*UiState`, and
the plain helpers that happen to live in a Compose file — the formatters, status mappers and section
builders a JVM unit test can reach even though the file next to them draws a screen.

Excluded, in the root `build.gradle.kts`:

| What | How it is excluded |
|---|---|
| Compose UI | `annotatedBy("androidx.compose.runtime.Composable")` |
| holders the Compose compiler generates for composable lambdas | `*ComposableSingletons*` |
| Koin modules | `*.di.*Module*` |
| navigation | `*.navigation.*Routes*`, `*NavGraph*` |
| DTOs | `*.remote.dto.*`, `*.data.dto.*` |
| everything AGP generates | `androidGeneratedClasses()` — `BuildConfig`, `R`, `R$*`, `Manifest` |

**Compose is excluded by annotation, not by file name, and the difference is not stylistic.** Kover
matches `annotatedBy` against the bytecode, so it reaches every `@Composable` whatever its file is
called, and it works per function: a composable is dropped while the plain function beside it in the
same file stays counted. Name patterns get both halves wrong. `*ScreenKt*` and `*ContentKt*`, the
patterns this repo started with, matched almost nothing — the cards, sheets, dialogs, rows and
headers that make up most of the UI are named none of those — and what they did match, they took
whole: 260 lines of ordinary logic went missing with them, `describeAnswer` and `chosenOptions` in
`ExamResultContent.kt`, `mapStatus` and `formatDate` in `LetterDetailContent.kt`.

Two things still worth knowing before you edit that list. `*ComposableSingletons*` is not redundant —
those classes carry no annotation of their own, and dropping the pattern puts 111 of them (317 lines)
straight back in. And a pattern wide enough to feel comfortable is usually too wide: bare `*Content*`
would swallow `QuestionRichContent`, plain logic with a test of its own that sits at 100%, and a
name-based sweep of `*Sections*` would have taken `DirectoryDetailSections.kt` — 225 lines of
`buildDetailSections`, not one of them Compose.

**Verify an exclusion by the class list, never by the percentage.** The percentage moves whether you
excluded the right thing or the wrong thing. Diff the classes in `build/reports/kover/reportCoverage.xml`
before and after, and check that the covered-line total did not fall; if it did, you excluded
something a test was reaching.

Only the debug variant is measured — `developmentDebug` in the three modules that carry the
`environment` flavor dimension (`:app`, `:core:network`, `:feature:auth`), plain `debug` in the other
eighteen. That does not follow the branch, even though the assembles do: `main` runs
`testProductionDebugUnitTest` as a separate step so the production flavor is still tested there, but
the reported numbers stay measured on one variant so they remain comparable.

### If you add a module

Kover comes with the `coreapp.android.library` / `coreapp.android.application` conventions, so a new
module is instrumented the moment it uses one of them. One line is still manual:

```kotlin
// build.gradle.kts, root project
dependencies {
    kover(project(":feature:<name>"))
}
```

Forget it and the module simply is not in the report — no error, no warning, and the overall
percentage even goes *up*, because its uncovered lines left the denominator.

### Running it yourself

`./gradlew :koverXmlReportCoverage` writes the XML; `./gradlew :koverHtmlReportCoverage` writes a
browsable report at `build/reports/kover/htmlCoverage/index.html` — line by line, green covered, red
missed. Neither is committed and neither is uploaded as a build artifact; the artifact quota ran out
once already and stopped every publish to Play for a week.

> One setting keeps all of this honest and belongs nowhere else: `kover.android.excludes.disable` in
> `gradle.properties`. Kover refuses to instrument `android.*` and `com.android.*` by default, so
> that a unit test never loads an instrumented Android SDK stub. Every module in this repo is
> namespaced `com.android.*`. Without that property the whole app measures 0% and nothing says why.
> The half of the rule that was protecting something — `android.*`, `com.android.internal.*` — is put
> back per module in `build-logic/`.

---

## Gradle commands to remember

| Command | What it is for |
|---|---|
| `./gradlew :feature:<name>:assembleDevelopmentDebug` | required build check before a PR |
| `./gradlew :koverXmlReportCoverage` | run the unit tests and write the merged coverage report CI reads |
| `./gradlew :koverHtmlReportCoverage` | the same run, as a browsable line-by-line HTML report |
| `./gradlew -q printAppVersion` | print the active `<versionName> <versionCode>` |
| `./gradlew -q printChangelogSection` | print the CHANGELOG block of the active version; fails hard if the block is missing or its `Version Name` differs |
| `./gradlew recordBuild -Ptrack=local` | add one row to `BUILD_HISTORY.md` for a local build |

---

## GitHub setup (manual, once, in the web UI)

This part **cannot** be set from a file in the repo. Open **Settings → Branches / Rules** and set it
yourself:

| Setting | `develop` | `main` |
|---|---|---|
| Require a pull request before merging | yes | yes |
| Require status check for job `build` | yes | yes |
| Require status check for job `version-and-changelog` | yes | yes |
| Require branches to be up to date before merging | yes | yes |
| Allow force push | **no** | **no** |
| Allow deletions | **no** | **no** |

The required status check list shows the **display name** of a job (its `name:` field in
`android-ci.yml`), not its id — match them by reading the workflow file. Only require checks that
actually run on that branch: requiring a job that never starts makes a PR hang forever, waiting for
a check that will never report.

In **Settings → General → Pull Requests**, keep both **"Allow merge commits"** and **"Allow squash
merging"** enabled — the method is chosen per PR (squash for feature PRs, merge commit for the
release PR).

> **Warning — do not lock CI out.** The rules above must still let `GITHUB_TOKEN` (GitHub Actions) do
> two things: **push the build-history commit to `develop`** and **push `v*` tags**. If it cannot,
> jobs `record-build` and `tag-and-release` run all the way to their last step and then fail — and
> because the publish already succeeded, you only see the failure after the bundle is uploaded to
> Play. Make sure that:
>
> - `github-actions[bot]` / a repository admin is on the **bypass list** of the `develop` ruleset (if
>   you use Rulesets), or the `develop` protection does not apply to that actor. A "require a pull
>   request" rule without a bypass rejects the build-history push.
> - There is no **tag protection rule** that blocks the `v*` pattern.
> - The workflow already declares `permissions: contents: write`, so **Settings → Actions → General →
>   Workflow permissions** needs no change — as long as no organization policy stops a workflow from
>   raising its token permissions.

---

## One-screen summary

1. Ticket `AND-nn` in YouTrack → `In Progress`.
2. `git switch -c AND-nn` off `develop`.
3. Code to the architecture rules; `assembleDevelopmentDebug` green.
4. Commit `type(scope): description`.
5. PR `type(scope): description #AND-nn` + `appVersionCode` +1 + a new CHANGELOG block on top.
6. Squash merge into `develop`, delete the branch.
7. Automatic publish to track `alpha`.
8. Cut a release: raise `versionName` and `versionCode`, add the release block, refresh the Play
   "What's new" text → `chore(release): cut release x.y.z (N)`.
9. PR `develop` → `main`, merge commit, `version-and-changelog` green.
10. Automatic promotion of the `alpha` artifact to `production` + tag `vX.Y.Z` + GitHub Release.

Three things that are easy to miss: keep commits atomic (one commit = one logical change), run the
app yourself before you ask for review, and sync your branch with **`develop`** — not `main` — before
you open the PR. A feature branch always starts from `develop` and goes back to `develop`; `main`
only takes release merges.
