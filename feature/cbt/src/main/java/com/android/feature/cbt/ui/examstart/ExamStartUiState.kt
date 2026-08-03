package com.android.feature.cbt.ui.examstart

data class ExamStartUiState(
    val passcode: String = "",
    val submitting: Boolean = false,
    /** Inline error under the passcode field, cleared as the user retypes. */
    val submitError: String? = null,
    /** True specifically when [submitError] is `CbtErrors.LOCATION_UNAVAILABLE` (AND-53) — a GPS
     *  fix couldn't be obtained even though permission was granted. Drives whether
     *  [com.android.feature.cbt.ui.components.LocationSettingsButton] shows alongside the error. */
    val locationUnavailable: Boolean = false,
    /** True when [submitError] is a device-integrity refusal the student can act on (AND-64/AND-65).
     *  Drives the "Cek ulang" button, which re-runs the check without restarting the app. */
    val integrityRecheckable: Boolean = false,
)

/** One-off UI effects. User intents are plain public functions on the ViewModel. */
sealed interface ExamStartEffect {
    data class NavigateToRunner(val examId: String, val attemptId: String) : ExamStartEffect

    /** Fired by `submit()` when the exam's `requireLocation` is true (AND-53); the screen
     *  triggers `rememberLocationPermissionRequester` in response and reports the outcome back
     *  via `onLocationPermissionGranted`/`onLocationPermissionDenied`. */
    data object RequestLocationPermission : ExamStartEffect
}
