package com.android.feature.cbt.util

import com.android.feature.cbt.domain.model.ExamIntegrityFinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The single choke point every attempt start passes through (AND-64 action 6, AND-66 actions 2-3),
 * shared by `ExamDetailViewModel.attemptStart()` and `ExamStartViewModel.submit()` so the two paths
 * cannot drift apart.
 *
 * It does two things in one pass: refuse locally on a signal the exam's committee cares about, and
 * — when nothing local blocks — gather what the server needs to make its own decision, namely a
 * Play Integrity token plus the client's own findings.
 *
 * Blocking is gated on the exam's `enforceIntegrity` flag, matching how AND-51's app-switch report
 * and AND-59's lockdown are already no-ops when the committee has it off. With it off the findings
 * are still collected and sent, so the evidence trail exists either way; only the refusal is
 * withheld.
 */
class ExamStartIntegrityGate(
    private val checker: DeviceIntegrityChecker,
    private val playIntegrity: PlayIntegrityProvider,
) {

    sealed interface Clearance {
        /** Refused before `POST /exams/{examId}/attempts` was ever called. */
        data class Blocked(val findings: List<ExamIntegrityFinding>) : Clearance

        /**
         * Cleared to start. [signals] is sent even when empty — CR-539 stores an empty array as a
         * positive "client says clean" claim, which is what makes a patched build visible when
         * Google's verdict disagrees, whereas omitting the field would record "did not check".
         * [integrityToken] is null whenever a token couldn't be minted, which the server accepts and
         * records as unverified.
         */
        data class Cleared(val signals: List<String>, val integrityToken: String?) : Clearance
    }

    suspend fun clear(examId: String, deviceId: String, enforceIntegrity: Boolean): Clearance {
        // Off the caller's Main dispatcher: the check stats a dozen paths and hits the package
        // manager, and this runs on the tap that starts an exam.
        val findings = withContext(Dispatchers.IO) { checker.check() }
        if (enforceIntegrity && findings.isNotEmpty()) return Clearance.Blocked(findings)

        return Clearance.Cleared(
            signals = findings.map { it.signal.name }.distinct(),
            // Bound to this exam and device so a token captured from one start can't vouch for
            // another. Skipped entirely when the exam doesn't enforce integrity: the server would
            // not verify it anyway, and the warm-up isn't worth the delay before a start.
            integrityToken = if (enforceIntegrity) playIntegrity.requestToken("$examId:$deviceId") else null,
        )
    }
}
