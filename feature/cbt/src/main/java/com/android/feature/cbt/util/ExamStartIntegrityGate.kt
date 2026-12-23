package com.android.feature.cbt.util

import com.android.core.assessment.integrity.PlayIntegrityProvider
import com.android.feature.cbt.domain.model.ExamIntegrityFinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Shared by both start paths so they cannot drift. Findings are sent even when `enforceIntegrity` is off, and non-blocking ones always; only the refusal is withheld. */
class ExamStartIntegrityGate(
    private val checker: DeviceIntegrityChecker,
    private val playIntegrity: PlayIntegrityProvider,
) {

    sealed interface Clearance {
        data class Blocked(val findings: List<ExamIntegrityFinding>) : Clearance {
            val message: String get() = findings.joinToString("\n\n") { it.message }

            /** "Cek ulang" only when every finding is one the student can clear. */
            val recheckable: Boolean get() = findings.all { it.recoverable }

            val opensDeveloperOptions: Boolean get() = findings.any { it.opensDeveloperOptions }
        }

        data class Cleared(val signals: List<String>, val integrityToken: String?) : Clearance
    }

    suspend fun clear(examId: String, deviceId: String, enforceIntegrity: Boolean): Clearance {
        val local = clearOnDevice(enforceIntegrity)
        if (local !is Clearance.Cleared || !enforceIntegrity) return local
        return local.copy(integrityToken = playIntegrity.requestToken("$examId:$deviceId"))
    }

    /** [clear] without a Play Integrity token, for a check that sends no start: the token is single-use. */
    suspend fun clearOnDevice(enforceIntegrity: Boolean): Clearance {
        val findings = withContext(Dispatchers.IO) { checker.check() }
        val blocking = findings.filter { it.blocking }
        if (enforceIntegrity && blocking.isNotEmpty()) return Clearance.Blocked(blocking)

        return Clearance.Cleared(signals = findings.map { it.signal.name }.distinct(), integrityToken = null)
    }
}
