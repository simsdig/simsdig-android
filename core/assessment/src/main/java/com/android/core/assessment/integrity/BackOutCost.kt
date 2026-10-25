package com.android.core.assessment.integrity

/**
 * What confirming a back-out of an attempt costs (SG-273). Backing out lifts the lockdown and nothing
 * watches the app outside the attempt screen, so on a strict attempt it is reported as a leave.
 */
sealed interface BackOutCost {
    data object Free : BackOutCost

    /** [warningsLeft] is null when the limit is unknown: a missing `appSwitchLimit` maps to 0. */
    data class Counted(val warningsLeft: Int?) : BackOutCost

    data object Locks : BackOutCost

    companion object {
        // Core locks once the count reaches the limit and answers remainingWarnings = limit - count, 0 only
        // with the lock (POST .../app-switch), so the count left after this back-out is limit - count - 1.
        fun of(strict: Boolean, appSwitchLimit: Int, appSwitchCount: Int): BackOutCost = when {
            !strict -> Free
            appSwitchLimit <= 0 -> Counted(warningsLeft = null)
            appSwitchCount + 1 >= appSwitchLimit -> Locks
            else -> Counted(warningsLeft = appSwitchLimit - appSwitchCount - 1)
        }
    }
}

/** The leave dialog's body; [noun] is "kuis" or "ujian", [freeText] the body when backing out is free. */
fun BackOutCost.dialogText(noun: String, freeText: String): String = when (this) {
    BackOutCost.Free -> freeText
    BackOutCost.Locks ->
        "Keluar dihitung sebagai pelanggaran dan ini kesempatan terakhirmu: $noun akan langsung terkunci."
    is BackOutCost.Counted -> {
        val left = warningsLeft?.let { " Sisa peringatan setelah ini: $it." }.orEmpty()
        "Keluar dihitung sebagai pelanggaran.$left $freeText"
    }
}

/**
 * Only Core's refusal lets an unreported back-out go: airplane mode or a blocked endpoint is no way out.
 * Only a dropped connection is put on the student's line; anything else may be Core's own fault.
 */
fun backOutFailedMessage(noun: String, offline: Boolean): String = if (offline) {
    "Gagal keluar dari $noun. Periksa koneksi internet lalu coba lagi."
} else {
    "Gagal keluar dari $noun karena belum tercatat. Coba lagi sebentar lagi."
}

/** The toast after a counted leave; with one warning left the next leave locks (see [BackOutCost.of]). */
fun appSwitchWarningText(noun: String, remainingWarnings: Int): String = if (remainingWarnings > 1) {
    "Pelanggaran terdeteksi! Sisa peringatan: $remainingWarnings."
} else {
    "Pelanggaran terakhir! ${noun.replaceFirstChar { it.uppercase() }} otomatis terkunci jika terulang."
}
