# Contributing — the Android side of the process

The process itself lives in the YouTrack **`SG`** knowledge base and is the same for web, Android
and iOS. Read it there; this file does not repeat it.

| Article | What it settles |
|---|---|
| [SG-A-2](https://reebel.youtrack.cloud/articles/SG-A-2) | Writing an issue: title, Type, Platform, Priority, description template |
| [SG-A-3](https://reebel.youtrack.cloud/articles/SG-A-3) | Commit format, branch name, PR title and body, squash merge |
| [SG-A-7](https://reebel.youtrack.cloud/articles/SG-A-7) | The six stages, who moves a ticket, what has to be true to leave one |
| [SG-A-1](https://reebel.youtrack.cloud/articles/SG-A-1) | Reporting a bug, and why Android has no hotfix branch |
| [SG-A-12](https://reebel.youtrack.cloud/articles/SG-A-12) | Release to Play Store: versions, CHANGELOG, alpha publish, cutting a release, promotion, tag |
| [SG-A-13](https://reebel.youtrack.cloud/articles/SG-A-13) | Code coverage: what is measured, what is excluded, what a PR is expected to test |

**What this file is for:** the things that are true of *this repository* and are written nowhere
else — which file holds what, which commands to run, what the pipeline does, and the one-time local
setup. On a question about the process the knowledge base is right; on a question about this
repository's files, tasks and pipeline, this file is right.

> Tickets opened in the old **`AND`** project before the move keep their id all the way through:
> branch `AND-<n>`, PR title `#AND-<n>`, CHANGELOG line `AND-<n>`. New tickets are opened in `SG`
> with `Platform: Android`.

---

## The loop, in ten lines

 1. Ticket `SG-nn` (Platform Android) assigned to you → `Development`.
 2. `git switch -c SG-nn` off `develop`.
 3. Code to the architecture rules; the build check below is green.
 4. Commit `type(scope): description #SG-nn` — every commit, no `wip`.
 5. PR `type(scope): description #SG-nn`, plus its line in the top CHANGELOG block
    → ticket to `Code Review`.
 6. Review (a self-review with `/code-review` counts), then QA installs the PR's staging build from
    Firebase App Tester and approves, **squash** merge, delete the branch, and move the ticket to
    `Done` by hand: no automation does it in this repository.
 7. The merge reaches Play only with the next release: `develop` uploads nothing.
 8. Cut a release: branch `release/x.y.z` off `develop`, set `appVersionName` to the top CHANGELOG
    block's version, add the release overview to that block, refresh the Play "What's new" text
    → `chore(release): cut release x.y.z`. Every push to the branch uploads to Play track `alpha`.
 9. PR `release/x.y.z` → `main`, then back-merge `main` → `develop`, both a **merge commit**,
    never a squash.
10. `main` promotes the `alpha` artifact to `production` and CI tags `vX.Y.Z-N`, `N` being the
    versionCode Play holds.

Three things that are easy to miss: keep commits atomic, run the app yourself before you ask for
review, and sync your branch with **`develop`** rather than `main`.

---

## Every PR writes its CHANGELOG line

This is the one rule the pipeline enforces and the knowledge base cannot: the *CHANGELOG must have
a new line* stage fails a PR that adds no line to the top block of `CHANGELOG`.

Write your line under the **top** block. It is named after the version being prepared, the next
release, which is newer than the `appVersionName` in `build_info.gradle` until the cut:

```
Version Name : 2.4.0

- SG-112 Return to the exam page instead of retrying when a teacher resets an attempt
- SG-165 Play picks each build's version code at upload, so two pull requests open at the same time no longer fail CI on the same code

========================================================
```

- One line per ticket, **ticket id first**, then the description. The ids make a column down the
  left edge that you can scan against YouTrack.
- A range is fine when one change really spans several tickets (`SG-47..SG-54`), and so is a comma
  list (`SG-56, SG-69`). A line with no ticket behind it uses the PR number: `#88`.
- Describe the outcome the user sees, not the code change. One sentence per line.
- `Version Name : <x.y.z>` is parsed by Gradle. Keep exactly that spelling and spacing, or the block
  will not be found. A new block has no `Version Code` line. The older blocks below that carry one
  stay as they are.
- Once the top block's version is cut, start a new block on top for the version after it. Gradle
  refuses a top block older than `appVersionName`, and CI one whose version already has a tag.

Leave `build_info.gradle` alone. `appVersionName` moves only in the release cut.
`appVersionCode` is only a floor: every upload asks Play for the next free code
(`resolutionStrategy` AUTO in `app/build.gradle.kts`), so pull requests open at the same time
never compete for a number. That accepted code is what the Play Console release name,
the Discord message and the tag show. The release side is
[SG-A-14](https://reebel.youtrack.cloud/articles/SG-A-14), sections 5 and 7.

---

## Before you open the PR

```bash
./gradlew :feature:<name>:assembleDevelopmentDebug   # required
./gradlew :app:assembleDevelopmentDebug              # if :app or several modules are touched
./gradlew -q printChangelogSection                   # must print the top block, your line in it
```

- [ ] your line added to the top CHANGELOG block
- [ ] every commit reads `type(scope): description #SG-<n>`
- [ ] the app was run and the change was seen working
- [ ] your own diff re-read, branch in sync with `develop`, no conflicts
- [ ] PR title carries `#SG-<n>`

A green build is the minimum, not the test. The debug APK of the PR's flavor is an artifact of the
pull request's CI run, `app-<flavor>-debug`, kept five days. The build QA tests is a different one:
every push to the PR also uploads a signed `developmentRelease` APK to Firebase App Distribution, see
[QA builds](#qa-builds-firebase-app-distribution).

The coverage figure is a notice on the run page and a table in the `gates` job summary, never a PR
comment. It is a note, not a gate.

---

## Comments and docs

A comment says why the code is written this way, never what it does or how it got here. Everything
else has a home of its own, or no home at all:

| What it is | Where it goes |
|---|---|
| A non-obvious constraint, workaround or invariant | a short comment at the line, with the issue id when one exists |
| The public API of a `core/*` module | a short KDoc on the declaration, one to three lines: the contract and the warning |
| Feature behaviour and business rules | the feature's KB article (the children of [SG-A-5](https://reebel.youtrack.cloud/articles/SG-A-5)), "Perilaku per platform" |
| Repository conventions: layers, Koin, `Resource`, error codes, build, tests | this file, or the matching `.claude/rules/*.md` |
| Why a change was made, what it replaced, which bug it fixed | the commit message and the PR body, nowhere else |
| Anything else | nowhere: it is not important, so it is deleted, not moved |

So no comment restates the next line, narrates history ("used to", "before SG-xxx"), or repeats what
an article or this file already says. A comment in `consumer-rules.pro` or `proguard-rules.pro` that
explains why a keep rule exists stays. Conventions and best practice:
[Kotlin documentation comments](https://kotlinlang.org/docs/coding-conventions.html#documentation-comments)
and the [Android Kotlin style guide](https://developer.android.com/kotlin/style-guide).

---

## Commit scopes already in use

The format is [SG-A-3](https://reebel.youtrack.cloud/articles/SG-A-3); the vocabulary is this repo's:

`attendance` · `cbt` · `lms` · `letter` · `home` · `profile` · `auth` · `directory` · `qrscan` ·
`notification` · `extracurricular` · `achievement` · `jadwal` · `roombooking` · `studentcard` ·
`designsystem` · `network` · `error` · `api` · `access` · `upload` · `core` · `release` · `build` ·
`contributing`

Reuse one when it fits. Add a new scope only when there really is a new module or area.

---

## File map

| File | What it holds | Written by |
|---|---|---|
| `build_info.gradle` | `appVersionName`, and `appVersionCode` as the floor Play counts up from — the only source of the version | by hand, at the release cut |
| `CHANGELOG` | release notes, one block per `versionName`; the GitHub Release body is read from here | by hand, every PR |
| `app/src/main/play/release-notes/id-ID/default.txt` | the Play "What's new" text, in Indonesian, max 500 characters | by hand, when cutting a release |
| `.github/workflows/ci.yml` | the whole pipeline — every gate, publish and tag step | by hand, when the process changes |
| `.github/scripts/` | what the workflow runs that is more than a line: `pipeline.py` (App Tester notes, Discord notices), `ship.sh` (an upload that tolerates a failed Crashlytics mapping) | by hand, with the workflow |
| `.githooks/pre-push` | the guard that refuses a direct push to `develop` or `main` | by hand |

`app/build.gradle.kts` only reads the version from `rootProject.extra`. Never write a version number
there. The old `.docs/RELEASE_NOTES.md` was deleted and must not come back: release notes live in
`CHANGELOG` only.

---

## Install the pre-push guard

Nothing on GitHub enforces "no direct push". Branch protection and rulesets need GitHub Pro on a
private repository, and this one is private on a personal free account: the API answers `403 Upgrade
to GitHub Pro` and every branch reports `protected = false`. So the rule is enforced locally, on the
way out.

The hook is committed; the setting that activates it is per-clone and cannot be. **Run this once
after cloning:**

```bash
git config core.hooksPath .githooks
```

Check it took — this must be refused, not pushed:

```bash
git push --dry-run origin HEAD:develop
```

Be honest about what this is: a guard on the clone it is installed in. A machine that skipped the
setup line has no protection at all. It catches the push you did not mean to make, which is the
failure that actually happens here; it does not make the rule unbreakable. When a push genuinely has
to bypass it, say so out loud rather than quietly:

```bash
ALLOW_DIRECT_PUSH=1 git push origin develop
```

Never reach for `--no-verify` instead. That switches off every hook, not this one.

---

## CI stages

All of them live in `.github/workflows/ci.yml`, on GitHub-hosted `ubuntu-latest` runners with
the newest Temurin JDK 17 (`check-latest`, not the runner image's copy) and the Gradle cache of
`gradle/actions/setup-gradle`. The cache is written from `develop` only and read everywhere, and it
keeps the configuration cache too, encrypted with `GRADLE_ENCRYPTION_KEY`. The workflow runs on
every pull request, every push to `develop`, `release/*` and `main`, and on demand (**Actions → CI
→ Run workflow**). It is one workflow of five jobs; every job
after `gates` needs `gates` green.

| Job | Runs on | What it does |
|---|---|---|
| `gates` | every run | the steps below, in this order. This is the check a pull request needs to merge. |
| `distribute` | every PR from this repository, and a manual run on any branch but `main` | signs `developmentRelease` with the release keystore and uploads it to App Distribution group `qa`, then posts the QA notice. Always the development flavor, whatever the target branch. |
| `play-alpha` | push to `release/*` | signs and uploads the bundle to `alpha` with the versionCode Play picks (`PLAY_TRACK` turns on `resolutionStrategy` AUTO), reads that code from the plugin's `available-version-codes.txt`, then names the release `<versionName> (<code>)` with `promoteProductionReleaseArtifact --update alpha`. |
| `promote` | push to `main` | uploads nothing: builds the bundle only to keep its R8 `mapping.txt`, promotes what alpha already holds and reads its versionCode off the promotion's log. Then the annotated tag `vX.Y.Z-N` and the GitHub Release `vX.Y.Z (N)`, `N` being the versionCode on production, with the CHANGELOG block of that `versionName` as its body and `mapping.txt` attached. Safe to re-run: any existing tag of that version ends it without overwriting. |
| `notify` | every run, last | the build notice in the Android channel. |

The steps of `gates`:

| Step | Runs on | What it does |
|---|---|---|
| `Decide the flavor` | every run | derives the flavor from the **target** branch (`github.base_ref`, else the pushed branch). |
| `Unit tests and coverage` | every run | `./gradlew :koverXmlReportCoverage`. The task depends on the unit tests, so a failing test fails the step. |
| `Production-flavor unit tests` | flavor production | `./gradlew testProductionDebugUnitTest`. Coverage measures `developmentDebug`, so on `main` this is the only thing running the production branch of the tests that switch on `IS_DEVELOPMENT`. |
| `Lint and assemble` | every run | `./gradlew --continue lint lint<Flavor>Debug assemble<Flavor>Debug assemble<Flavor>Release`, one Gradle call so modules are linted and compiled in parallel, and a lint failure still shows whether the build compiles. Both lint tasks deliberately: `lint<Flavor>Debug` exists only in the three modules with the `environment` dimension, so running it alone would stop linting the rest. The debug **and** release APK of the branch's flavor: the release variant runs R8, which breaks builds that assemble cleanly in debug. No keystore: the release APK here is unsigned. |
| `CHANGELOG must have a new line` | every PR, except a back-merge from `main` or a `backmerge/x.y.z` branch | `printChangelogSection -PchangelogBase=…` against the target's `CHANGELOG`: the top block must add at least one line, and its version must be neither older than `appVersionName` nor already tagged (`-PchangelogReleased`, read from the `v*` tags). Passing also proves the release notes can be read. |
| `Test report`, `Coverage`, `Upload debug APK`, `Upload lint reports` | every run (the APK on PRs only) | reporting, each with `continue-on-error` so it cannot turn a green run red: `.github/scripts/test_report.py` naming each failing test as an annotation on its line and in the job summary, the coverage notice and summary table, the artifacts `app-<flavor>-debug` and `lint-reports`, kept five days. |

`[skip ci]` anywhere in the head commit's message stops GitHub from starting the workflow at all, on
a push and on a pull request alike. A pull request so skipped has no `gates` check and cannot merge
until a later push runs one.

Everything that reaches Play is skipped on a pull request, so a PR never reaches Play and never
tags. Its only upload is the staging APK for QA.

**Cancelling.** A newer push to a pull request cancels the `gates` of the older run. A job that
publishes (`distribute`, `play-alpha`, `promote`) is never cancelled once it runs: it queues, and a
newer run waiting behind it replaces an older one still waiting. `play-alpha` and `promote` share
the group `play`, so two Play edits never run at once.

**Crashlytics.** Both uploads run Gradle through `.github/scripts/ship.sh` with `--continue`, so a
failed R8 mapping upload alone does not stop the APK or bundle from shipping (SG-316). The run stays
green with a *Crashlytics* warning, and the Discord notice carries it.

### Actions are pinned

The repository's Actions policy (**Settings → Actions → General**) refuses a workflow whose `uses:`
names a tag or a branch, and allows only actions owned by GitHub plus the one pattern below. A
workflow that breaks either rule does not start at all: the run ends in `startup_failure` with no
job and no log, as every run did after the policy was tightened on 2026-12-21 (SG-747).

- Every `uses:` names the full 40-character commit SHA, with the release in a comment:
  `actions/checkout@<sha> # v7.0.1`. Find the SHA of a release with
  `gh api repos/<owner>/<repo>/commits/<tag> --jq .sha`.
- The only action not owned by GitHub is `gradle/actions/setup-gradle`, kept because it saves the
  encrypted configuration cache. It stays on **v5** (SG-748): from v6 its caching is
  `gradle-actions-caching`, a proprietary component used under
  [Gradle's Terms of Use](https://gradle.com/legal/terms-of-use/), and v6 removes the configuration
  cache support. Moving to v6 needs the organization to accept those terms, so Dependabot ignores
  `gradle/actions` from v6 on. It is allowed as `gradle/actions/setup-gradle@<sha>`, the same SHA
  `ci.yml` uses, so moving it to another SHA needs the repository admin too. **Add, never swap**:
  before the PR can run, the new SHA goes into `patterns_allowed` as a second entry beside the old
  one. Remove the old one only after the PR is merged and no open `release/*` branch still names it.
  Swapping it at once leaves `develop`, every other open PR and the release branch on a SHA that is
  no longer allowed, so they all end in `startup_failure` and nothing reaches Play.
- Anything else, such as a test reporter, is a `run:` step or a script in `.github/scripts/`, not a
  marketplace action.

`.github/dependabot.yml` opens one grouped pull request a month into `develop` when a pinned action
has a newer release. Treat it as a notice: it has no `SG-xxx` and no CHANGELOG line, so its
CHANGELOG gate fails, and it never gets a QA build. Open a Task, apply the same change on its
`SG-xxx` branch, and close the Dependabot pull request.

### QA builds: Firebase App Distribution

QA tests a pull request before it is merged ([SG-A-7](https://reebel.youtrack.cloud/articles/SG-A-7),
Waiting for Test), and Play only ever sees a build after the merge, in the production flavor. So
every push to an open pull request uploads the **`developmentRelease`** APK (`com.simsdig.app.dev`,
staging) to Firebase App Distribution, group **`qa`**. Testers get a push from the **Firebase App
Tester** app and install from there. One flavor, one channel: production goes to Play, development
goes to App Tester, and neither goes to the other.

- **Release notes** are written for the tester, and built by `pipeline.py notes` in
  `.github/scripts/`:

  ```
  SG-117 Post the App Tester link to Discord

  What changed
  - SG-117 Every staging build sent to Firebase App Tester is announced ...

  Server: staging (STAGING - SMAN 1 Samarinda)
  Commit 1a2b3c4, PR #195 into develop
  https://github.com/simsdig/simsdig-android/pull/195
  ```

  The heading is the ticket and the PR title without its `type(scope):` prefix. *What changed* is
  the lines your PR adds to the top CHANGELOG block, word for word, which is one more reason to
  write them as the outcome a user sees. A manual run heads with `Branch <name>` and ends with the
  commit only. The QA channel message shows the same heading and lines.
- **On demand.** **Actions → CI → Run workflow**, pick the branch: the gates run, then the same
  upload. Useful on a branch with no pull request yet. A release branch is run this way, because
  QA's full regression runs on that build
  ([SG-A-14](https://reebel.youtrack.cloud/articles/SG-A-14) section 4); a manual run uploads
  nothing to Play, which only a push to `release/*` does. `main` never distributes: it promotes to
  production.
- **Installs over the previous build.** The APK is signed with the release keystore, the same
  certificate every time, so a newer push installs on top without uninstalling. Every one carries
  the same `appVersionCode`, so a build of one PR also installs over a build of another.
- **The Discord message.** Every upload posts to the QA channel (secret `DISCORD_WEBHOOK_QA`), also
  a green PR run after a green one: the ticket (or the branch on a manual run), the version, and an
  **Install from App Tester** link to that exact build. The Android channel keeps its
  quiet-when-green rule (a pull request is announced only when it breaks or stops being broken) and
  shows the same link in a *Distributed to App Tester* field when it does send. The link is read
  from the upload's output; when it cannot be, the run stays green and the message says so. Nobody
  is mentioned: tagging QA stays the developer's job, as SG-A-7 says, and the link is what to send
  them.
- **A pull request from a fork** gets no secrets, so it runs the gates and is not distributed.
- **The Gradle side** is the `firebaseAppDistribution` block in the `development` flavor of
  `app/build.gradle.kts`. It reads `FIREBASE_APP_DISTRIBUTION_CREDENTIALS` (the path of the service
  account key) and `FIREBASE_RELEASE_NOTES` from the environment or `local.properties`, so an upload
  from your own machine is
  `./gradlew appDistributionUploadDevelopmentRelease` (it assembles first) with both set and
  the keystore variables present.

One-time setup in the Firebase console, by the project owner: a JSON key of a service account
that lives in the Firebase project `simsdig-core` itself, stored as the secret
`FIREBASE_APP_DISTRIBUTION_JSON` (today the `firebase-adminsdk-fbsvc` key from Project settings,
Service accounts), and the tester group `qa` with the testers' e-mail addresses invited. A key
from another Google Cloud project is refused with `[403] The caller does not have permission`
even when it holds the role: the API call is billed to the key's own project. The Firebase app
`com.simsdig.app.dev` already exists, and the plugin reads its `appId` from
`app/google-services.json`.

### Each branch compiles its own flavor

| Branch | assembled | linted | extra tests |
|---|---|---|---|
| `develop`, `release/*` | `developmentDebug`, `developmentRelease` | `lintDevelopmentDebug` + whole-project `lint` | — |
| `main` | `productionDebug`, `productionRelease` | `lintProductionDebug` + whole-project `lint` | `testProductionDebugUnitTest` |

The pull-request APK therefore carries the flavor of the branch it is going into, and its name says
which. Publishing does **not** follow the branch: `release/*` uploads the `productionRelease`
bundle to alpha and `main` promotes that same artifact, because `com.simsdig.app.dev` is not an app
on Play.

### `main` never takes a direct commit

The only way in is a merge from a release branch. No direct commits, no hotfix pasted on, no manual
tags. The pipeline itself pushes no commit to any branch: the only thing it writes to GitHub is the
`vX.Y.Z-N` tag and its Release. Which versionCode each version reached is read off those tags and
Play Console.

### Credentials the pipeline needs

Repository secrets of `simsdig/simsdig-android` (**Settings → Secrets and variables → Actions**),
never in the repository. Each job reads only its own, and none is printed: keys reach Gradle as a
file path, the rest through the environment. If one is missing or wrong, the job that uses it fails
at the step that needs it; a missing Discord webhook only skips that notice.

| Secret | Used by | What it is |
|---|---|---|
| `ANDROID_KEYSTORE_BASE64` | `distribute`, `play-alpha`, `promote` | the upload keystore, base64 on one line; the job decodes it to a file for `KEYSTORE_FILE`. Certificate SHA-256 `A9:0A:6F:2F:…:50:91:D6:BA`, also listed for `com.simsdig.app.dev` in `assetlinks.json` |
| `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` | the same three | its passwords and alias |
| `PLAY_SERVICE_ACCOUNT_JSON` | `play-alpha`, `promote` | the JSON key of the Play service account, read by Gradle Play Publisher as `ANDROID_PUBLISHER_CREDENTIALS` |
| `FIREBASE_APP_DISTRIBUTION_JSON` | `distribute` | the JSON key of a service account in the Firebase project `simsdig-core` |
| `DISCORD_WEBHOOK_BUILD` | `notify` | the build notice in the Android channel |
| `DISCORD_WEBHOOK_QA` | `distribute` | the App Tester link in the QA channel |
| `GRADLE_ENCRYPTION_KEY` | every job | encrypts the configuration cache `setup-gradle` saves; any 16 random bytes, base64 (`openssl rand -base64 16`). A new key only costs one cold configuration |

No GitHub token is stored: the CHANGELOG gate reads the target branch and the `v*` tags, and
`promote` pushes the tag and creates the Release, with the run's own `GITHUB_TOKEN`
(`contents: write` in `promote` only).

To set one from a file, so the value never reaches your shell history or the screen:

```bash
base64 -w0 upload.jks | gh secret set ANDROID_KEYSTORE_BASE64 --repo simsdig/simsdig-android
gh secret set PLAY_SERVICE_ACCOUNT_JSON --repo simsdig/simsdig-android < play-key.json
gh secret set KEYSTORE_PASSWORD --repo simsdig/simsdig-android      # prompts for the value
gh secret list --repo simsdig/simsdig-android                       # names only
```

### Actions minutes

Private repository, so every run counts against the organization's monthly minutes (plan
`enterprise`). A typical month, 21 November – 21 December 2026: 33 pull requests with 76 commits
between them. Each PR push runs `gates` and `distribute`, each merge runs `gates` on `develop`, and
a release adds `play-alpha` and `promote`. At an estimated 20 minutes for `gates` and 12 for
`distribute` on `ubuntu-latest`, that is about 76 × 32 + 33 × 20 + a few releases ≈ **3,300
minutes a month**. Replace the two estimates with the durations of the first real runs.

### Debug builds share one key

Every `debug` build is signed with `app/debug-shared.jks` (alias `androiddebugkey`, passwords
`android`), not with the `~/.android/debug.keystore` each machine makes for itself. Sign-in returns
to the app through the App Link `https://simsdig.janjianaja.net/callback`, and Android hands it to
`com.simsdig.app.dev` only when the signing certificate's SHA-256 is listed for that package in the
central host's `assetlinks.json` (repo `akhmadqasim/simsdig-core`). One committed key means one
listed fingerprint for every machine:

```
65:98:8A:44:0B:0C:F2:90:1F:34:5F:02:83:E2:60:A7:BF:20:C3:4B:28:F1:1B:3A:D1:45:8E:50:A1:DF:7B:18
```

The key is not a secret and signs nothing that ships: release builds use the release keystore
secrets above and never fall back to it. A debug build installed before the switch was signed
by another key, so uninstall it once (`adb uninstall com.simsdig.app.dev`) before the next install.

---

## Baseline profile

Every release carries a baseline profile, so ART compiles the code the main journeys run before the
first launch instead of interpreting it. The profile is
`app/src/main/generated/baselineProfiles/baseline-prof.txt`, committed, and merged into both flavors.
It is generated by hand, never by CI, from `:baselineprofile`'s `BaselineProfileGenerator`:

- on the production flavor, the signed-out journey: cold start, the splash, picking a school (SG-486);
- on the development flavor, the signed-in journeys against staging: cold start into Beranda, scrolling
  Beranda, opening Presensi (SG-516). It signs in once per run through the real browser sign-in page
  and every later iteration reuses that session; the run uninstalls the app at the end. It opens Presensi only and never
  presses the check-in or check-out button, so it writes no attendance record.

Regenerate it in the PR that changes what those journeys run: startup (`CoreApplication`,
`MainActivity`, Koin startup), the splash, the school picker, Beranda or Presensi, or a Compose or AGP
upgrade.

1. Put the staging test account in `local.properties` (never committed):

   ```properties
   benchmark.username=<staging student account>
   benchmark.password=<its password>
   ```

   Use the team's shared staging student account, which has Presensi on Beranda; never a real user's
   account. The build packs them into the test APK as an asset (`writeBenchmarkAccount`), not as
   instrumentation arguments, which adbd would write to logcat.
2. Start an emulator or connect a phone on Android 13 or newer, with Chrome; older ones must be rooted.
   It must be online: the school list comes from the central host and the sign-in from staging.
3. `./gradlew :app:generateBaselineProfile`. Uninstall a signed-in `com.simsdig.app` first, or the
   signed-out journey lands on Beranda and fails.
4. Commit the changed `baseline-prof.txt` and state the startup benchmark result in the PR.

`assemble*` never runs the generator (`automaticGenerationDuringBuild = false`), so an outdated profile
still builds; it just covers less.

---

## Gradle commands to remember

| Command | What it is for |
|---|---|
| `./gradlew :feature:<name>:assembleDevelopmentDebug` | required build check before a PR |
| `./gradlew :koverXmlReportCoverage` | run the unit tests and write the merged coverage report CI reads |
| `./gradlew :koverHtmlReportCoverage` | the same run, as a browsable line-by-line HTML report |
| `./gradlew -q printAppVersion` | print `<versionName> <versionCode>` from `build_info.gradle`; the code is the floor, not what Play holds |
| `./gradlew -q printChangelogSection` | print the top CHANGELOG block; fails hard if it carries a `Version Code` line or is older than `appVersionName`. `-PchangelogVersion=x.y.z` prints that version's block, `-PchangelogBase=<file>` prints only the lines added to that file and fails when there are none |
| `./gradlew :app:tasks --group publishing` | the real list of Play Publisher tasks |
| `./gradlew :app:generateBaselineProfile` | regenerate the baseline profile on a connected device or emulator; see "Baseline profile" |
| `./gradlew :baselineprofile:connectedProductionBenchmarkReleaseAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.android.coreapp.baselineprofile.StartupBenchmark` | signed-out cold start without a profile against cold start with it |
| `./gradlew :baselineprofile:connectedDevelopmentBenchmarkReleaseAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.android.coreapp.baselineprofile.StartupBenchmark` | the same, signed in to staging, splash to Beranda |

Two settings keep the coverage build honest and belong nowhere else: `kover.android.excludes.disable`
in `gradle.properties`, without which every module — all namespaced `com.android.*` — measures 0% and
nothing says why, and the manual `kover(project(":feature:<name>"))` line in the root
`build.gradle.kts` for each new module. Both are explained in
[SG-A-13](https://reebel.youtrack.cloud/articles/SG-A-13).

---

## GitHub setup (manual, once, in the web UI)

The repository is `simsdig/simsdig-android` (SG-746). Two rulesets are in force; check them before
you assume anything:

```bash
gh api repos/simsdig/simsdig-android/rulesets
```

| Setting | `develop` | `main` |
|---|---|---|
| Require a pull request before merging | yes, squash or merge | yes, merge only |
| Require the status check `gates` | **yes** | not yet |
| Allow force push | **no** | **no** |
| Allow deletions | **no** | **no** |

The required check is the name of the job in `ci.yml`, `gates`, as a real pull request shows it.
Requiring a check that never starts makes a PR hang forever, so rename it in the ruleset in the same
moment as the job. In **Settings → General → Pull Requests**, keep both **"Allow merge commits"**
and **"Allow squash merging"** enabled, because the method is chosen per PR.

**Actions is enabled** for this repository, with the default workflow permissions left at *read*:
`ci.yml` sets `permissions: {}` at the top and each job asks for its own. It requires actions pinned
to a SHA and allows GitHub-owned actions plus `gradle/actions/setup-gradle@<sha>` (see "Actions are
pinned").

```bash
gh api repos/simsdig/simsdig-android/actions/permissions                    # expect "enabled": true, "sha_pinning_required": true
gh api repos/simsdig/simsdig-android/actions/permissions/selected-actions   # expect the setup-gradle pattern
```

> **Do not lock CI out.** `promote` pushes the `v*` tag with the run's `GITHUB_TOKEN`, after the
> promotion already reached users. A rule that stops that token from creating `v*` tags makes the
> job fail at its last step, so you only find out after the bundle shipped. No tag ruleset may
> block `v*` without `github-actions` on its bypass list.
