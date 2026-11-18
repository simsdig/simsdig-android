# CLAUDE.md

**SIMSDIG Android** (`com.simsdig.app`, Google Play) is the phone client of the Core web API
(`akhmadqasim/core`): the parts of the school system that are easier to do from a phone — presensi,
surat, kalender, LMS, CBT — for students, teachers and staff. The user picks a school, then signs in
through the system browser. The platform article is
[SG-A-9](https://reebel.youtrack.cloud/articles/SG-A-9).

Stack as the build files state it: Kotlin, Jetpack Compose with Material 3, Navigation Compose, Koin,
Retrofit + OkHttp + Gson, DataStore, WorkManager, Firebase Messaging, Kover. Versions live in
`gradle/libs.versions.toml`, SDK levels in
`build-logic/convention/src/main/kotlin/com/android/coreapp/convention/KotlinAndroid.kt`, the module
list in `settings.gradle.kts`: `:app` (shell, Beranda, notifications, the navigation graph and Koin
startup), `:core:*` and `:feature:*`, all built by the convention plugins in `build-logic/`.

This file is an index. The process lives in the YouTrack knowledge base and is read live; what is true
only of this repository lives in `CONTRIBUTING.md` and in `.claude/rules/*.md`, which load when you
touch a matching path. **Fetch, never recall.** Where `CONTRIBUTING.md` and a KB article disagree, the
article wins on the process and `CONTRIBUTING.md` on this repository's files, tasks and pipeline — the
split the KB itself makes (SG-A-13 overview, SG-A-14 section 5).

## Hard rules

- **Never push to `develop` or `main`.** Issue first, then branch `SG-xxx` from `develop`, commit, open
  a PR to `develop`, squash merge — format per [SG-A-3](https://reebel.youtrack.cloud/articles/SG-A-3),
  stage per [SG-A-7](https://reebel.youtrack.cloud/articles/SG-A-7). `develop` takes PRs only
  (SG-A-7 section 5) and `main` takes only the release merge (SG-A-14 section 3; `CONTRIBUTING.md`,
  "`main` never takes a direct commit"); `gh api repos/akhmadqasim/core-android/rulesets` shows what
  GitHub enforces, and
  `git config core.hooksPath .githooks` once per clone refuses the push before it leaves the machine.
  A push to `develop` uploads the bundle to Play alpha and a push to `main` promotes it to production.
- **No AI watermark anywhere**: no `Co-Authored-By`, no "Generated with …" — not in commits, PR
  bodies, issues or the CHANGELOG.
- UI strings in Indonesian. Code, comments, commits, PRs, issues and the CHANGELOG in English.
- **Every PR adds its line to the top CHANGELOG block**, named after the upcoming `versionName`, and
  leaves `build_info.gradle.kts` alone: `appVersionName` moves only in a release cut, and Play picks
  the `versionCode` at upload. Format and why: `CONTRIBUTING.md`, "Every PR writes its CHANGELOG
  line"; the release side: [SG-A-14](https://reebel.youtrack.cloud/articles/SG-A-14) sections 5 and
  7. `build_info.gradle.kts` is the only file that carries a version, and Jenkins owns
  `BUILD_HISTORY.md`.
- **Done is moved by hand here.** The `.github/workflows/youtrack.yml` automation SG-A-7 describes
  cannot run in this repository, because GitHub Actions is off by decision (`CONTRIBUTING.md`, "GitHub
  setup"). After the squash merge, set Stage Done yourself and delete the branch.
- A change to a feature starts from its KB article (the children of
  [SG-A-5](https://reebel.youtrack.cloud/articles/SG-A-5)): the article is the agreed behaviour and
  links the Figma frames, and its "Perilaku per platform" table says what Android already has. Today
  that is [SG-A-6](https://reebel.youtrack.cloud/articles/SG-A-6) for sign-in,
  [SG-A-12](https://reebel.youtrack.cloud/articles/SG-A-12) for Presensi and
  [SG-A-17](https://reebel.youtrack.cloud/articles/SG-A-17) for Kalender.
- Before writing an issue read [SG-A-2](https://reebel.youtrack.cloud/articles/SG-A-2) (`write-issue`
  skill); before filing a bug read [SG-A-1](https://reebel.youtrack.cloud/articles/SG-A-1)
  (`report-bug` skill); before committing or opening a PR read
  [SG-A-3](https://reebel.youtrack.cloud/articles/SG-A-3); stage moves per
  [SG-A-7](https://reebel.youtrack.cloud/articles/SG-A-7); a release per
  [SG-A-14](https://reebel.youtrack.cloud/articles/SG-A-14).

## Gates

The `Jenkinsfile` runs, on every PR and every push to `develop` and `main`, in this order:
`./gradlew :koverXmlReportCoverage` (the JVM unit tests of every module in the root
`kover(project(…))` list; coverage is reported, never enforced,
[SG-A-13](https://reebel.youtrack.cloud/articles/SG-A-13)), on a `Production` build
`./gradlew testProductionDebugUnitTest`, `./gradlew lint lint<Flavor>Debug`,
`./gradlew assemble<Flavor>Debug`, `./gradlew assemble<Flavor>Release`, and on a PR only
`./gradlew -q printChangelogSection` against the target's CHANGELOG, which fails when the top block
gains no line. `<Flavor>` follows the **target**
branch: `Development` for a PR into `develop`, `Production` for `main`. Red means no merge. The same,
locally, before a PR opens:

```bash
./gradlew :koverXmlReportCoverage lint lintDevelopmentDebug assembleDevelopmentDebug assembleDevelopmentRelease
./gradlew -q printChangelogSection
```

Compose is outside every unit test, so run the app before asking for review. Stages, flavors,
credentials and how QA gets the PR build: `CONTRIBUTING.md`, "CI stages", and SG-A-7, Waiting for Test.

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
| Android research notes, e.g. the analysis for lowering minSdk | [SG-A-15](https://reebel.youtrack.cloud/articles/SG-A-15), [SG-A-16](https://reebel.youtrack.cloud/articles/SG-A-16) |
| Per-PR version, pre-push guard, CI stages, Gradle commands, pipeline credentials | `CONTRIBUTING.md` |

## Rules that load themselves

`.claude/rules/*.md` auto-load when you edit a matching path:

| Rule | Loads for | Carries |
|---|---|---|
| `module-layout.md` | Kotlin sources and string resources in `app`, `core/*`, `feature/*` | layers, Koin, `Resource`, error codes, Screen / Content / ViewModel, design tokens |
| `build-logic.md` | `build-logic/`, every Gradle build file, the version catalog | convention plugins, flavors, Kover, registering a module |
| `tests.md` | `src/test` | the unit test stack, task names per module, the Channel-effect recipe, coverage |
