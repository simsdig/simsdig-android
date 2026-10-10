---
paths:
  - '**/src/test/**'
---

# Unit tests

JVM tests only, under `src/test`. A module's `testImplementation` line says what it has: almost all
take `libs.bundles.unit.test` (JUnit 4, MockK, `kotlinx-coroutines-test`, Turbine and the real
`org.json`, whose reason is the comment beside it in `gradle/libs.versions.toml`); `:core:question` and
`:core:designsystem` have JUnit only.

| Command | What it runs |
|---|---|
| `./gradlew :feature:<name>:testDebugUnitTest`, `./gradlew :core:<name>:testDebugUnitTest` | one flavor-less module |
| `./gradlew :app:testDevelopmentDebugUnitTest` (likewise `:core:network`, `:feature:auth`) | one of the three modules with the `environment` dimension |
| `./gradlew :koverXmlReportCoverage` | the tests of every module in the root `kover(project(…))` list plus the merged report Jenkins reads: the CI gate. A module missing from that list is silent in CI (`build-logic.md`, step 3) |

What a PR is expected to test, per layer, with a file to copy from for each, is
[SG-A-13](https://reebel.youtrack.cloud/articles/SG-A-13) section 4. The two that have bitten this
codebase: a mapper **always** ships a test against a real payload, and a repository ships its failure
path (error code, empty body, terminal refusal). `@Composable` functions are excluded from coverage by
annotation and have no unit test, so run the app; a plain helper beside them is counted and is tested
as logic.

## How the existing tests are written

- Test names are sentences in backticks:
  `` fun `an unbuffered shared flow drops the event once someone is collecting`() ``.
- One test class per behaviour, not per class under test: `AttendanceViewModelPunchTest`,
  `…GateTest`, `…PhotoTest`, `AttendanceRepositoryFailureTest`.
- Fixtures live in one `<Module>TestData.kt` at the module's test root (`AttendanceTestData.kt`,
  `AppTestData.kt`), not scattered per test.
- **Effects on a `Channel` must be collected before you act**, in `backgroundScope` with
  `UnconfinedTestDispatcher(testScheduler)`; otherwise the effect list stays empty and the test passes
  without testing anything. `core/common/src/test/java/com/android/core/common/SessionExpiredEventTest.kt`
  shows the shape, including why `runCurrent()` rather than `advanceUntilIdle()` drives a collector
  that lives in `backgroundScope`.
- Coverage counts the debug variant only (`developmentDebug` where the flavor exists), so a test that
  only matters for the production flavor runs in CI only when the target branch is `main`
  (`testProductionDebugUnitTest`).
