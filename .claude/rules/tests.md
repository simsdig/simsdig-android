---
paths:
  - '**/src/test/**'
---

# Unit tests

JVM tests only, under `src/test`, with `testImplementation(libs.bundles.unit.test)`: JUnit 4, MockK,
`kotlinx-coroutines-test`, Turbine and the **real `org.json`**. Without that last one the classpath
picks up AGP's `android.jar` stub, whose `JSONObject` throws on every call, and any repository that
parses an error body fails for a reason unrelated to the test. `:core:question` and `:core:designsystem`
have JUnit only. Adding a test to an existing module needs no new dependency.

| Command | What it runs |
|---|---|
| `./gradlew :feature:<name>:testDebugUnitTest`, `./gradlew :core:<name>:testDebugUnitTest` | one flavor-less module |
| `./gradlew :app:testDevelopmentDebugUnitTest` (likewise `:core:network`, `:feature:auth`) | one of the three modules with the `environment` dimension |
| `./gradlew :koverXmlReportCoverage` | every module's tests plus the merged report Jenkins reads: the CI gate |
| `./gradlew :koverHtmlReportCoverage` | the same run, browsable at `build/reports/kover/htmlCoverage/index.html` |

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
  without testing anything. With a collector in `backgroundScope`, drive the scheduler with
  `runCurrent()`, not `advanceUntilIdle()`, which deliberately leaves `backgroundScope` coroutines
  unprocessed. `core/common/src/test/java/com/android/core/common/SessionExpiredEventTest.kt` shows both.
- Coverage counts the debug variant only (`developmentDebug` where the flavor exists), so a test that
  only matters for the production flavor runs in CI only on `main` (`testProductionDebugUnitTest`).
- A new module reports coverage only once it is in the root `build.gradle.kts` `kover(...)` list
  (`build-logic.md`).
