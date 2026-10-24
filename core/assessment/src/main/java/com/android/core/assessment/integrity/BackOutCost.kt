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
        // The server locks once the count reaches the limit, and answers remainingWarnings = limit - count.
        fun of(strict: Boolean, appSwitchLimit: Int, appSwitchCount: Int): BackOutCost = when {
            !strict -> Free
            appSwitchLimit <= 0 -> Counted(warningsLeft = null)
            appSwitchCount + 1 >= appSwitchLimit -> Locks
            else -> Counted(warningsLeft = appSwitchLimit - appSwitchCount - 1)
        }
    }
}

/** The leave dialog's body; [noun] is "kuis" or "ujian", [freeText] what the screen said before SG-273. */
fun BackOutCost.dialogText(noun: String, freeText: String): String = when (this) {
    BackOutCost.Free -> freeText
    BackOutCost.Locks ->
        "Keluar dihitung sebagai pelanggaran dan ini kesempatan terakhirmu: $noun akan langsung terkunci."
    is BackOutCost.Counted -> {
        val left = warningsLeft?.let { " Sisa peringatan setelah ini: $it." }.orEmpty()
        "Keluar dihitung sebagai pelanggaran.$left $freeText"
    }
}

/** Only a dropped connection keeps the student on the attempt: airplane mode must not be a free way out. */
fun backOutFailedMessage(noun: String): String = "Gagal keluar dari $noun. Periksa koneksi internet lalu coba lagi."
