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

Four convention plugins in `build-logic/convention/` carry everything the modules share; a module's
`build.gradle.kts` holds only its namespace, flavors, build types and dependencies.

| Plugin id | Applies |
|---|---|
| `coreapp.android.application` | AGP application + Kotlin, the shared config, `targetSdk = 36`, Kover (`:app` only) |
| `coreapp.android.library` | AGP library + Kotlin, the shared config, Kover |
| `coreapp.android.compose` | the Compose compiler plugin and `buildFeatures.compose`, on top of either |
| `coreapp.android.feature` | `library` + `compose`: the one line a feature module needs |

- **SDK levels live in one place.** `KotlinAndroid.kt` sets `compileSdk = 36`, `minSdk = 29` and
  Java / Kotlin JVM 11 for all 22 modules; a module never sets its own. `minSdk` stays 29 until the
  decision gate in [SG-A-16](https://reebel.youtrack.cloud/articles/SG-A-16) is passed.
- **Versions live in `gradle/libs.versions.toml` only**, consumed as `libs.*` and the bundles
  (`libs.bundles.compose`, `libs.bundles.retrofit`, `libs.bundles.koin`, `libs.bundles.unit.test`).
  `settings.gradle.kts` is `FAIL_ON_PROJECT_REPOS`, so a module declares no `repositories {}`. Gradle
  Play Publisher is pinned to 3.x because 4.x needs AGP 9.
- **The `environment` flavor dimension** (`development` = staging, `production`) exists in exactly
  three modules: `:app`, `:core:network`, `:feature:auth`. Everywhere else the variants are plain
  `debug` / `release`, which is why task names differ: `:app:assembleDevelopmentDebug` and
  `:app:testDevelopmentDebugUnitTest`, but `:feature:<name>:assembleDebug` and
  `:feature:<name>:testDebugUnitTest`.
- **Kover** is applied by the convention plugins (`Kover.kt`) under the custom report variant
  `coverage`; it cannot be named `debug`, because Kover matches a merged report by variant name *and*
  origin. `kover.android.excludes.disable=true` in `gradle.properties` is load-bearing: every module is
  namespaced `com.android.*`, which Kover skips by default and would report as 0%. The exclusion
  filters (Compose by annotation, DI, navigation, DTOs) sit in the root `build.gradle.kts`. The whole
  story is [SG-A-13](https://reebel.youtrack.cloud/articles/SG-A-13).
- **`build_info.gradle.kts` is the only source of the version** (`appVersionName`, `appVersionCode`)
  and defines `printAppVersion`, `printChangelogSection` and `recordBuild`; `app/build.gradle.kts`
  reads it from `rootProject.extra`. "Production" in `publishProductionReleaseBundle` is the flavor,
  not the Play track; the track is `PLAY_TRACK`, set by Jenkins.

## Registering a new module

1. `settings.gradle.kts`: `include(":feature:<name>")`.
2. `app/build.gradle.kts`: `implementation(project(":feature:<name>"))`.
3. Root `build.gradle.kts`: `kover(project(":feature:<name>"))`. Forgotten, nothing fails and nothing
   warns: the module is absent from the coverage report and the total goes *up*. `:feature:studentcard`
   is missing from that list today.
4. `app/src/main/java/com/android/coreapp/CoreApplication.kt`: its Koin module in
   `startKoin { modules(…) }`.
5. `app/src/main/java/com/android/coreapp/ui/navigation/NavigationGraph.kt`: its
   `<name>NavGraph(navController)`.
6. `app/src/main/java/com/android/coreapp/ui/navigation/Screen.kt`: a `Screen` object mirroring the
   feature's route string, when `:app` navigates to it (Beranda tiles, push routes).
