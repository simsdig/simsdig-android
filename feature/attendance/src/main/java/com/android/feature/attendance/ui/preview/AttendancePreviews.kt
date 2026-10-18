package com.android.feature.attendance.ui.preview

import android.content.res.Configuration
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import com.android.core.designsystem.theme.BackgroundBodySolid
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.BlackNeutral
import com.android.core.designsystem.theme.BorderRadius
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.core.designsystem.theme.DarkAppColors
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.LocalAppColors
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Spacing
import com.android.core.designsystem.theme.Warning
import com.android.feature.attendance.R
import com.android.feature.attendance.domain.model.AttendanceOutcome
import com.android.feature.attendance.ui.AttendanceContent
import com.android.feature.attendance.ui.AttendancePresenter
import com.android.feature.attendance.ui.AttendanceUiState
import com.android.feature.attendance.ui.components.AttendanceDialogCard
import com.android.feature.attendance.ui.components.DialogAction
import com.android.feature.attendance.ui.components.PhotoCaptureContent
import com.android.feature.attendance.ui.components.ScheduleDayUi
import com.android.feature.attendance.ui.components.ScheduleGateUi
import com.android.feature.attendance.ui.components.ScheduleSheetContent
import com.android.feature.attendance.ui.components.SheetDragHandle
import com.android.feature.attendance.ui.periodic.PeriodicDetailContent
import com.android.feature.attendance.ui.periodic.PeriodicHistoryContent
import com.android.feature.attendance.ui.periodic.PeriodicTapUi
import com.android.feature.attendance.ui.submission.AttendanceSubmissionUiState
import com.android.feature.attendance.ui.submission.PhotoSourceContent
import com.android.feature.attendance.ui.submission.ReportSheetContent
import com.android.feature.attendance.domain.model.SubmittableStatus

/*
 * One preview per Figma state of the Presensi screen, each in light and dark. Sheets and dialogs
 * live in windows of their own, which a preview does not draw, so here they are laid over the
 * screen in place: the same content composables, over the same 32 % scrim.
 */

@Preview(name = "Light", widthDp = 412, heightDp = 915, showBackground = true)
@Preview(
    name = "Dark",
    widthDp = 412,
    heightDp = 915,
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL
)
internal annotation class StatePreviews

/** The app's theme over the body colour the root paints, as the running app has it. */
@Composable
internal fun PreviewFrame(content: @Composable BoxScope.() -> Unit) {
    CoreAppTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(BackgroundBodySolid),
            content = content
        )
    }
}

@Composable
private fun ScreenPreview(state: AttendanceUiState, overlay: (@Composable BoxScope.() -> Unit)? = null) {
    PreviewFrame {
        AttendanceContent(
            model = AttendancePresenter.present(state),
            memo = state.memo,
            isRefreshing = false,
            isDark = LocalAppColors.current == DarkAppColors,
            onBack = {},
            onOpenSchedule = {},
            onOpenHistory = {},
            onMemoChanged = {},
            onAction = {},
            onCancelLeave = {},
            onOpenEvidence = {},
            onRefresh = {}
        )
        overlay?.let { Scrim(it) }
    }
}

@Composable
internal fun Scrim(content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f)),
        content = content
    )
}

/** A bottom sheet drawn in place: top radius 32, the drag handle, then [content]. */
@Composable
internal fun BoxScope.PreviewSheet(color: Color, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = BorderRadius.xxl, topEnd = BorderRadius.xxl))
            .background(color)
    ) {
        SheetDragHandle()
        content()
    }
}

@Composable
private fun BoxScope.PreviewDialog(
    title: String,
    body: String,
    actions: List<String>,
    icon: Int? = null,
    iconTint: Color? = null
) {
    AttendanceDialogCard(
        title = title,
        body = body,
        actions = actions.map { DialogAction(it) {} },
        icon = icon,
        iconTint = iconTint ?: Primary,
        modifier = Modifier
            .align(Alignment.Center)
            .padding(horizontal = Spacing.xxxxl)
    )
}

@Composable
private fun CameraSheet(state: AttendanceUiState, title: String, button: String, preview: Boolean) {
    ScreenPreview(state) {
        PreviewSheet(BackgroundBodySolid) {
            PhotoCaptureContent(
                title = title,
                buttonLabel = button,
                photo = if (preview) "preview.jpg" else null,
                isBusy = false,
                viewfinder = { Box(Modifier.fillMaxSize().background(BlackNeutral)) },
                onShutter = {},
                onSwitchCamera = {},
                onRetake = {},
                onSubmit = {}
            )
        }
    }
}

// ---- Attendance / Android ------------------------------------------------------------------

@StatePreviews @Composable
private fun DefaultPreview() = ScreenPreview(AttendancePreviewData.default)

@StatePreviews @Composable
private fun DefaultPhotoRequiredPreview() =
    CameraSheet(AttendancePreviewData.photoRequired, "Presensi Masuk", "Masuk", preview = false)

@StatePreviews @Composable
private fun DefaultPhotoPreviewPreview() =
    CameraSheet(AttendancePreviewData.photoRequired, "Presensi Masuk", "Masuk", preview = true)

@StatePreviews @Composable
private fun CheckedInPreview() = ScreenPreview(AttendancePreviewData.checkedIn)

@StatePreviews @Composable
private fun CheckedInPhotoRequiredPreview() =
    CameraSheet(AttendancePreviewData.checkedIn, "Presensi Pulang", "Pulang", preview = false)

@StatePreviews @Composable
private fun CheckedInPhotoPreviewPreview() =
    CameraSheet(AttendancePreviewData.checkedIn, "Presensi Pulang", "Pulang", preview = true)

@StatePreviews @Composable
private fun DonePreview() = ScreenPreview(AttendancePreviewData.done)

@StatePreviews @Composable
private fun DoneLatePreview() = ScreenPreview(AttendancePreviewData.doneEarly)

@StatePreviews @Composable
private fun PeriodicTapPreview() = ScreenPreview(AttendancePreviewData.periodic)

@StatePreviews @Composable
private fun PeriodicTapPhotoRequiredPreview() =
    CameraSheet(AttendancePreviewData.periodicPhoto, "Kehadiran Berkala", "Konfirmasi Hadir", preview = false)

@StatePreviews @Composable
private fun PeriodicTapPhotoPreviewPreview() =
    CameraSheet(AttendancePreviewData.periodicPhoto, "Kehadiran Berkala", "Konfirmasi Hadir", preview = true)

private val periodicTaps = listOf(
    PeriodicTapUi("1", "07.30", isRecorded = true, photo = "preview.jpg"),
    PeriodicTapUi("2", "08.00", isRecorded = true, photo = "preview.jpg"),
    PeriodicTapUi("3", "08.30", isRecorded = false)
)

@StatePreviews @Composable
private fun PeriodicHistoryPreview() = PreviewFrame {
    PeriodicHistoryContent(taps = periodicTaps, onBack = {}, onOpen = {})
}

@StatePreviews @Composable
private fun PeriodicDetailPreview() = PreviewFrame {
    PeriodicDetailContent(
        tap = PeriodicTapUi(
            id = "2",
            time = "08.00",
            isRecorded = true,
            photo = "preview.jpg",
            note = "Sudah di ruang guru",
            stampTime = "20/09/2026 08.00",
            stampPlace = "-1.2654, 116.8312"
        ),
        onBack = {}
    )
}

private val week = listOf("Senin", "Selasa", "Rabu", "Kamis").map { day ->
    ScheduleDayUi(
        day = day,
        gates = listOf(
            ScheduleGateUi("Masuk", "Dibuka 06.00 – 10.00", "07.00"),
            ScheduleGateUi("Pulang", "Dibuka 14.00 – 18.00", "15.00")
        ),
        periodic = "Setiap 30 menit"
    )
}

@StatePreviews @Composable
private fun ScheduleSheetPreview() = ScreenPreview(AttendancePreviewData.default) {
    Box(Modifier.padding(top = Spacing.xxxxl + Spacing.xxl + Spacing.md)) {
        PreviewSheet(BackgroundBodySolid) { ScheduleSheetContent(week) }
    }
}

// ---- Attendance Exceptions / Android ---------------------------------------------------------

@StatePreviews @Composable
private fun LoadingPreview() = ScreenPreview(AttendancePreviewData.loading)

@StatePreviews @Composable
private fun LoadFailedPreview() = ScreenPreview(AttendancePreviewData.loadFailed) {
    PreviewDialog(
        title = "Gagal Memuat",
        body = "Jadwal presensi tidak dapat dimuat. Periksa koneksi internet, lalu coba lagi.",
        actions = listOf("Tutup", "Coba Lagi")
    )
}

@StatePreviews @Composable
private fun NotOpenYetPreview() = ScreenPreview(AttendancePreviewData.notOpenYet)

@StatePreviews @Composable
private fun BetweenWindowsPreview() = ScreenPreview(AttendancePreviewData.betweenWindows)

@StatePreviews @Composable
private fun MissedCheckInPreview() = ScreenPreview(AttendancePreviewData.missedCheckIn)

@StatePreviews @Composable
private fun LocationPermissionPreview() = ScreenPreview(AttendancePreviewData.locationMissing) {
    PreviewDialog(
        title = "Izinkan Akses Lokasi",
        body = "Lokasi dipakai untuk memastikan kamu presensi dari sekolah.",
        actions = listOf("Nanti", "Izinkan Lokasi"),
        icon = R.drawable.ic_ph_map_pin_simple_area
    )
}

@StatePreviews @Composable
private fun LocationPermissionDeniedPreview() = ScreenPreview(AttendancePreviewData.locationMissing) {
    PreviewDialog(
        title = "Izinkan Akses Lokasi",
        body = "Presensi butuh akses lokasi. Buka pengaturan, lalu pilih “Saat Aplikasi Digunakan”.",
        actions = listOf("Nanti", "Buka Pengaturan"),
        icon = R.drawable.ic_ph_map_pin_simple_area,
        iconTint = Warning
    )
}

@StatePreviews @Composable
private fun LocationPreciseOffPreview() = ScreenPreview(AttendancePreviewData.locationMissing) {
    PreviewDialog(
        title = "Izinkan Lokasi Akurat",
        body = "Presensi butuh lokasi akurat untuk memastikan kamu di dalam zona sekolah.",
        actions = listOf("Nanti", "Aktifkan Lokasi Akurat"),
        icon = R.drawable.ic_ph_map_pin_simple_area,
        iconTint = Error
    )
}

@StatePreviews @Composable
private fun OutsideZonePreview() = ScreenPreview(AttendancePreviewData.outsideZone)

@StatePreviews @Composable
private fun RejectedPreview() = ScreenPreview(AttendancePreviewData.default) {
    PreviewDialog(
        title = "Presensi Ditolak",
        body = "Presensi ditolak karena waktu presensi masuk sudah ditutup.",
        actions = listOf("OK")
    )
}

private val reportStatuses = listOf(
    SubmittableStatus(AttendanceOutcome.EXCUSED, "Izin", requiresEvidence = true, allowsRange = true),
    SubmittableStatus(AttendanceOutcome.SICK, "Sakit", requiresEvidence = true, allowsRange = true)
)

private val reportForm = AttendanceSubmissionUiState(
    isLoading = false,
    statuses = reportStatuses,
    today = "2026-09-18",
    selectedStatus = AttendanceOutcome.EXCUSED,
    fromDate = "2026-09-18",
    toDate = "2026-09-20"
)

@Composable
private fun ReportPreview(state: AttendanceSubmissionUiState, message: String? = null, withSource: Boolean = false) =
    ScreenPreview(AttendancePreviewData.outsideZone) {
        PreviewSheet(BackgroundPaperLight) {
            ReportSheetContent(
                uiState = state,
                message = message,
                onSelectStatus = {},
                onFromDateChanged = {},
                onToDateChanged = {},
                onNoteChanged = {},
                onPickAttachment = {},
                onRemoveAttachment = {},
                onSubmit = {},
                onRetry = {},
                onCancel = {}
            )
        }
        if (withSource) {
            Scrim {
                PreviewSheet(BackgroundPaperLight) { PhotoSourceContent(onCamera = {}, onGallery = {}, onFile = {}) }
            }
        }
    }

@StatePreviews @Composable
private fun ReportSheetPreview() = ReportPreview(reportForm)

@StatePreviews @Composable
private fun ReportSheetPhotoSourcePreview() = ReportPreview(reportForm, withSource = true)

@StatePreviews @Composable
private fun ReportSheetAttachmentPreview() = ReportPreview(reportForm.copy(evidenceUri = Uri.EMPTY))

@StatePreviews @Composable
private fun ReportSheetValidationPreview() = ReportPreview(
    reportForm.copy(
        fromDate = "2026-09-20",
        toDate = "2026-09-25",
        dateError = "Izin paling lama 3 hari berturut-turut.",
        evidenceError = "Lampiran wajib untuk Izin."
    )
)

@StatePreviews @Composable
private fun LeavePreview() = ScreenPreview(AttendancePreviewData.leave)

@StatePreviews @Composable
private fun LeaveCancelConfirmationPreview() = ScreenPreview(AttendancePreviewData.leave) {
    AttendanceDialogCard(
        title = "Batalkan Laporan?",
        body = "Hari ini dan tanggal berikutnya kembali kosong, dan presensi bisa dilakukan lagi.",
        actions = listOf(DialogAction("Kembali") {}, DialogAction("Batalkan", isDestructive = true) {}),
        modifier = Modifier
            .align(Alignment.Center)
            .padding(horizontal = Spacing.xxxxl)
    )
}

@StatePreviews @Composable
private fun LeaveFromLetterPreview() = ScreenPreview(AttendancePreviewData.leaveFromLetter)

@StatePreviews @Composable
private fun HolidayPreview() = ScreenPreview(AttendancePreviewData.holiday)

@StatePreviews @Composable
private fun OfflineQueuedPreview() = ScreenPreview(AttendancePreviewData.offline)
