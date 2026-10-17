package com.android.feature.attendance.ui.submission

import android.net.Uri
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.attendance.domain.model.AttendanceOutcome
import com.android.feature.attendance.domain.model.AttendanceRecord
import com.android.feature.attendance.domain.model.SubmittableStatus

/**
 * The "Tidak bisa hadir" screen: filing Izin for one day, or Sakit, Dinas Luar or Cuti over a range
 * (KB SG-A-12 rules 26 to 30), and cancelling what the reader filed before the date arrives
 * (rule 80).
 */
data class AttendanceSubmissionUiState(
    val isLoading: Boolean = true,
    /** The config never arrived, so there is nothing to offer — shown in place of the form. */
    val loadError: String? = null,
    /** What `/me/config` lets this reader file, already narrowed to their roles by the server. */
    val statuses: List<SubmittableStatus> = emptyList(),
    /** Today in the school's timezone, `yyyy-MM-dd` — the earliest date a submission may take (rule 77). */
    val today: String? = null,

    val selectedStatus: AttendanceOutcome? = null,
    val fromDate: String = "",
    val toDate: String = "",
    val note: String = "",
    /** What the reader picked, for the preview; the prepared bytes stay in the ViewModel. */
    val evidenceUri: Uri? = null,
    /** The attachment is a PDF, previewed as its glyph rather than as a picture. */
    val isEvidencePdf: Boolean = false,
    val isPreparingEvidence: Boolean = false,
    /** Which field the last submit attempt found wanting, named in its own words. */
    val dateError: String? = null,
    val evidenceError: String? = null,
    val isSubmitting: Boolean = false,

    /** The reader's own submissions from today on — the only ones they may still cancel. */
    val upcoming: List<AttendanceRecord> = emptyList(),
    val isLoadingUpcoming: Boolean = false,
    val upcomingError: String? = null,
    /** The date whose cancellation waits on the confirmation dialog. */
    val pendingCancelDate: String? = null,
    /** The date being cancelled right now. */
    val cancellingDate: String? = null
) {
    val selected: SubmittableStatus?
        get() = statuses.firstOrNull { it.status == selectedStatus }

    /** False for Izin, which is filed one day at a time (rule 26). */
    val allowsRange: Boolean
        get() = selected?.allowsRange == true

    /** The admin's evidence policy for the chosen status (rule 89). */
    val requiresEvidence: Boolean
        get() = selected?.requiresEvidence == true

    val hasEvidence: Boolean
        get() = evidenceUri != null

    /**
     * Whether "Kirim" can be tapped. A missing required attachment does not hold it: the form opens
     * filled in, so the attachment is said to be missing only once Kirim is tapped without one (iOS
     * `didAttempt`, Figma "Report sheet (validation)"), not the moment the sheet opens.
     */
    val canSubmit: Boolean
        get() = selected != null && fromDate.isNotBlank() && (!allowsRange || toDate.isNotBlank()) &&
            !isSubmitting && !isPreparingEvidence
}

sealed interface AttendanceSubmissionEffect {
    data class ShowToast(val message: String, val type: ToastType = ToastType.INFO) : AttendanceSubmissionEffect

    /** A submission was filed or cancelled, so the Presensi screen underneath reads a stale day. */
    data object StatusChanged : AttendanceSubmissionEffect
}
