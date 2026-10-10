# CLAUDE.md

**SIMSDIG Android** (`com.simsdig.app`, Google Play) is the phone client of the Core web API
(`akhmadqasim/core`): the parts of the school system that are easier to do from a phone — presensi,
surat, kalender, LMS, CBT — for students, teachers and staff. The user picks a school, then signs in
through the system browser. The platform article is
[SG-A-9](https://reebel.youtrack.cloud/articles/SG-A-9).

Stack as the build files state it: Kotlin, Jetpack Compose with Material 3, Navigation Compose, Koin,
Retrofit + OkHttp + Gson, DataStore, WorkManager, Firebase Messaging, Kover. Versions live in
`gradle/libs.versions.toml`; SDK levels in
`build-logic/convention/src/main/kotlin/com/android/coreapp/convention/KotlinAndroid.kt` (minSdk 29,
compileSdk 36, Java 11). Modules per `settings.gradle.kts`: `:app` (shell, Beranda, notifications, the
navigation graph and Koin startup), five `:core:*` and sixteen `:feature:*`, all built by the convention
plugins in `build-logic/`. CI builds on JDK 17 (`Jenkinsfile`).

This file is an index. The process lives in the YouTrack knowledge base and is read live; what is true
only of this repository lives in `CONTRIBUTING.md` and in `.claude/rules/*.md`, which load when you
touch a matching path. **Fetch, never recall.** Where `CONTRIBUTING.md` and a KB article disagree, the
article wins.

## Hard rules

- **Never push to `develop` or `main`.** Issue first, then branch `SG-xxx` from `develop`, commit, open
  a PR to `develop`, squash merge — format per [SG-A-3](https://reebel.youtrack.cloud/articles/SG-A-3),
  stage per [SG-A-7](https://reebel.youtrack.cloud/articles/SG-A-7). GitHub rulesets require a PR on
  both branches and a green Jenkins check on `develop`; install the local guard once per clone with
  `git config core.hooksPath .githooks`. A push to `develop` uploads the bundle to Play alpha and a
  push to `main` promotes it to production (`Jenkinsfile`).
- **No AI watermark anywhere**: no `Co-Authored-By`, no "Generated with …" — not in commits, PR
  bodies, issues or the CHANGELOG.
- UI strings in Indonesian. Code, comments, commits, PRs, issues and the CHANGELOG in English.
- **Every PR raises `appVersionCode` by 1 in `build_info.gradle.kts` and adds its CHANGELOG block on
  top**, or the *Version and CHANGELOG* stage fails the PR. `appVersionName` moves only in a release
  cut. Format and why: `CONTRIBUTING.md`, "Every PR carries its own version"; the release side:
  [SG-A-14](https://reebel.youtrack.cloud/articles/SG-A-14) section 5, Android. Never write a version
  in `app/build.gradle.kts`; never edit `BUILD_HISTORY.md`, Jenkins writes it.
- **Done is moved by hand here.** SG-A-7 says the card moves to Done when the PR merges, through
  `.github/workflows/youtrack.yml`; this repository has no `.github/` (Actions is off), so nothing
  moves it. After the squash merge, set Stage Done yourself and delete the branch.
- A change to a feature starts from its KB article (the children of
  [SG-A-5](https://reebel.youtrack.cloud/articles/SG-A-5)): the article is the agreed behaviour and
  links the Figma frames, and its "Perilaku per platform" table says what Android already has. Read
  [SG-A-6](https://reebel.youtrack.cloud/articles/SG-A-6) before touching sign-in,
  [SG-A-12](https://reebel.youtrack.cloud/articles/SG-A-12) before Presensi,
  [SG-A-17](https://reebel.youtrack.cloud/articles/SG-A-17) before Kalender.
- Before writing an issue read [SG-A-2](https://reebel.youtrack.cloud/articles/SG-A-2) (`write-issue`
  skill); before filing a bug read [SG-A-1](https://reebel.youtrack.cloud/articles/SG-A-1)
  (`report-bug` skill); before committing or opening a PR read
  [SG-A-3](https://reebel.youtrack.cloud/articles/SG-A-3); stage moves per
  [SG-A-7](https://reebel.youtrack.cloud/articles/SG-A-7); a release per
  [SG-A-14](https://reebel.youtrack.cloud/articles/SG-A-14).

## Gates

Jenkins (`Jenkinsfile`, a Multibranch Pipeline) runs these on every PR and every push to `develop` and
`main`, in this order, and red means no merge:

1. `./gradlew :koverXmlReportCoverage` — runs every JVM unit test; a failing test fails the build. The
   coverage number is reported, never enforced ([SG-A-13](https://reebel.youtrack.cloud/articles/SG-A-13)).
2. `./gradlew lint lint<Flavor>Debug` — both tasks on purpose; the Jenkinsfile comment says why.
3. `./gradlew assemble<Flavor>Debug` and `./gradlew assemble<Flavor>Release` — the release variant
   runs R8, which breaks builds that assemble cleanly in debug.
4. PR only: `appVersionCode` higher than on the target branch, and `./gradlew -q printChangelogSection`
   succeeds.

`<Flavor>` follows the **target** branch: `Development` for a PR into `develop`, `Production` for
`main`, where `./gradlew testProductionDebugUnitTest` runs as well. Run the same locally before opening
a PR:

```bash
./gradlew :koverXmlReportCoverage lint lintDevelopmentDebug assembleDevelopmentDebug assembleDevelopmentRelease
./gradlew -q printAppVersion printChangelogSection
```

Then run the app yourself: Compose is outside every unit test. The PR's debug APK is archived on the
Jenkins build page, and QA installs it from there until SG-116 brings Firebase App Distribution
(SG-A-7, Waiting for Test). Stages, flavors and credentials: `CONTRIBUTING.md`, "CI stages".

## Where things are decided

| Topic | Read |
|---|---|
| Bug report shape, Priority ladder, why Android has no hotfix branch | [SG-A-1](https://reebel.youtrack.cloud/articles/SG-A-1) |
| Feature / Task issue shape | [SG-A-2](https://reebel.youtrack.cloud/articles/SG-A-2) |
| Commit, branch, PR title and body, squash merge, the release branch exception | [SG-A-3](https://reebel.youtrack.cloud/articles/SG-A-3) |
| Developer onboarding, Android machine setup | [SG-A-4](https://reebel.youtrack.cloud/articles/SG-A-4) |
| Feature list, feature articles, when an issue may be created | [SG-A-5](https://reebel.youtrack.cloud/articles/SG-A-5) |
| Issue stages, who moves them, the QA build per platform, `develop` branch rules | [SG-A-7](https://reebel.youtrack.cloud/articles/SG-A-7) |
| Platforms and their repositories | [SG-A-8](https://reebel.youtrack.cloud/articles/SG-A-8) |
| This app: overview, package, current version, minimum and target Android | [SG-A-9](https://reebel.youtrack.cloud/articles/SG-A-9) |
| Code coverage: what Kover measures, what a PR is expected to test | [SG-A-13](https://reebel.youtrack.cloud/articles/SG-A-13) |
| Cutting a release: versionName, CHANGELOG, What's new, Play alpha to production, rollback | [SG-A-14](https://reebel.youtrack.cloud/articles/SG-A-14) |
| Android research notes, e.g. the minSdk 29 to 26 analysis | [SG-A-15](https://reebel.youtrack.cloud/articles/SG-A-15), [SG-A-16](https://reebel.youtrack.cloud/articles/SG-A-16) |
| Autentikasi · Presensi Harian · Kalender Sekolah | [SG-A-6](https://reebel.youtrack.cloud/articles/SG-A-6) · [SG-A-12](https://reebel.youtrack.cloud/articles/SG-A-12) · [SG-A-17](https://reebel.youtrack.cloud/articles/SG-A-17) |
| Per-PR version, pre-push guard, CI stages, Gradle commands, pipeline credentials | `CONTRIBUTING.md` |
| Writing a Feature or Task issue · filing a bug | `write-issue` skill · `report-bug` skill |

## Rules that load themselves

`.claude/rules/*.md` auto-load when you edit a matching path:

| Rule | Scope |
|---|---|
| `module-layout.md` | `app/src/**`, `core/*/src/**`, `feature/*/src/**` — layers, Koin, `Resource`, error codes, Screen / Content / ViewModel, design tokens |
| `build-logic.md` | `build-logic/**`, every `build.gradle.kts`, `settings.gradle.kts`, `gradle/libs.versions.toml`, `gradle.properties` — convention plugins, flavors, Kover, registering a module |
| `tests.md` | `**/src/test/**` — the unit test stack, task names per module, the Channel-effect recipe, coverage |
