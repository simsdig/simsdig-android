---
paths:
  - 'build-logic/**'
  - 'build.gradle.kts'
  - '*/build.gradle.kts'
  - '*/*/build.gradle.kts'
  - 'settings.gradle.kts'
  - 'gradle.properties'
  - 'gradle/libs.versions.toml'
  - 'build_info.gradle.kts'
---

# Build logic

Four convention plugins in `build-logic/convention/src/main/kotlin/` carry everything the modules
share; a module's `build.gradle.kts` holds only its namespace, flavors, build types and dependencies.

| Plugin id | Applies |
|---|---|
| `coreapp.android.application` | AGP application + Kotlin, the shared config, `targetSdk`, Kover (`:app` only) |
| `coreapp.android.library` | AGP library + Kotlin, the shared config, Kover |
| `coreapp.android.compose` | the Compose compiler plugin and `buildFeatures.compose`, on top of either |
| `coreapp.android.feature` | `library` + `compose`: the one line a feature module needs |
| `coreapp.android.test` | AGP test + Kotlin, the shared config, `targetSdk`; no Kover (`:baselineprofile` only) |

- **SDK levels live in one place.** `KotlinAndroid.kt` sets `compileSdk`, `minSdk` and the Java /
  Kotlin JVM target for every module; a module never sets its own.
- **Versions live in `gradle/libs.versions.toml` only**, consumed as `libs.*` and the bundles
  (`libs.bundles.compose`, `libs.bundles.retrofit`, `libs.bundles.koin`, `libs.bundles.unit.test`).
  `settings.gradle.kts` is `FAIL_ON_PROJECT_REPOS`, so a module declares no `repositories {}`. A pin
  or a non-obvious setting carries its reason as a comment where it is set; read it there.
- **The `environment` flavor dimension** (`development` = staging, `production`) exists only in the
  modules whose `build.gradle.kts` declares `flavorDimensions`: `:app`, `:core:network`,
  `:feature:auth`. Everywhere else the variants are plain `debug` / `release`, which is why task names
  differ: `:app:assembleDevelopmentDebug` and `:app:testDevelopmentDebugUnitTest`, but
  `:feature:<name>:assembleDebug` and `:feature:<name>:testDebugUnitTest`.
- **Kover** is applied by the convention plugins (`Kover.kt`) under the report variant `coverage`.
  The KDoc there and the comment on `kover.android.excludes.disable` in `gradle.properties` say why
  both are what they are; the exclusion filters sit in the root `build.gradle.kts`. The whole story
  is [SG-A-13](https://reebel.youtrack.cloud/articles/SG-A-13).
- **`build_info.gradle.kts` is the only source of the version** (`appVersionName`, `appVersionCode`)
  and defines `printAppVersion` and `printChangelogSection`; `app/build.gradle.kts`
  reads it from `rootProject.extra` (`CONTRIBUTING.md`, "File map").

## Registering a new module

Three build files, then the `:app` touch points, which the last added feature module shows:

1. `settings.gradle.kts`: `include(":feature:<name>")`.
2. `app/build.gradle.kts`: `implementation(project(":feature:<name>"))`.
3. Root `build.gradle.kts`: `kover(project(":feature:<name>"))`. Forgotten, nothing fails and nothing
   warns; the module is just absent from the coverage report and its unit tests stop running in CI.
   Check: every `include(` in `settings.gradle.kts` has a `kover(project(` line, except
   `:baselineprofile`, a device-only test module with no unit tests. The last added
   module, `:feature:studentcard`, skipped this step and still lacks the line (SG-A-13 section 8).
4. The Koin module, the nav graph, the `Screen` route and the Beranda tile in `:app`, as the last
   added module did them:
   `git show --stat $(git log --diff-filter=A --format=%h -1 -- 'feature/*/build.gradle.kts')`.
