package com.android.feature.attendance.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Info
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Success
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.WarningDark
import com.android.core.designsystem.theme.WhiteNeutral
import com.android.feature.attendance.R
import com.android.feature.attendance.domain.model.SlotState
import com.android.feature.attendance.ui.AttendanceUiState
import com.android.feature.attendance.ui.LocationFetchState

// ============================================================================
// ACTION BAR — the primary action, pinned where a thumb already is.
//
// Two rules the old button broke:
//
//  1. The label says what tapping does, and nothing else. It used to become
//     "Di Luar Jam Masuk" — a status message impersonating a button, restating
//     what the card above already said. Status now lives in the card; the reason
//     the action can't run lives in one line directly above the button.
//
//  2. Grey means "not you, not now". When something IS missing but the reader can
//     fix it right here — a reason, a photo — the button stays live and becomes
//     that next step, because that is genuinely what tapping it will do. It only
//     greys out when no tap on this screen would help: the window isn't open, it
//     already closed, the location can't be trusted, or the reader is outside the
//     fence at the check-out gate, which no reason substitutes for any more.
//
// It also used to sit at the bottom of a scrolling column, below a 100dp note
// field and a 200dp photo box, so the main action of the screen was off-screen
// on arrival. Now it can't be.
// ============================================================================

/** Where a tap goes. Keeps the decision table below free of lambdas. */
private enum class ActionTarget { CHECK_IN, CHECK_OUT, REASON, CAMERA, NONE }

private data class ActionPlan(
    val label: String,
    /** Why the action can't run, or what it still needs. Null when the button speaks for itself. */
    val note: String?,
    val noteTone: Color?,
    val enabled: Boolean,
    val target: ActionTarget,
    val background: Color,
    val isBusy: Boolean = false
)

@Composable
fun AttendanceActionBar(
    uiState: AttendanceUiState,
    onClockIn: () -> Unit,
    onClockOut: () -> Unit,
    onOpenReasonPicker: () -> Unit,
    onCapturePhoto: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(BackgroundPaperLight)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(DividerLight)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp)
                // The bar's paper surface and its hairline stay full-bleed, because that is what
                // separates the bar from the page. What sits on it does not: a 1240dp-wide primary
                // button is a target the eye has to travel, and the note above it would run to a
                // line nobody reads to the end of.
                .contentWidth()
        ) {
            if (uiState.isDayComplete) {
                FinishedStrip()
                return@Column
            }

            val plan = actionPlan(uiState)

            AnimatedVisibility(visible = plan.note != null) {
                plan.note?.let { note ->
                    NoteLine(text = note, tone = plan.noteTone ?: TextSecondaryLight)
                }
            }

            ButtonCustom(
                text = plan.label,
                onClick = {
                    when (plan.target) {
                        ActionTarget.CHECK_IN -> onClockIn()
                        ActionTarget.CHECK_OUT -> onClockOut()
                        ActionTarget.REASON -> onOpenReasonPicker()
                        ActionTarget.CAMERA -> onCapturePhoto()
                        ActionTarget.NONE -> Unit
                    }
                },
                enabled = plan.enabled,
                isFullWidth = true,
                backgroundColor = plan.background,
                textColor = WhiteNeutral,
                animatedText = true,
                icon = if (plan.isBusy) {
                    {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = WhiteNeutral,
                            strokeWidth = 2.5.dp
                        )
                    }
                } else {
                    null
                },
                modifier = Modifier.height(54.dp)
            )
        }
    }
}

/**
 * The decision table. Ordered by what would mislead the reader most if it were reported second:
 * a location that can't be trusted outranks a window that isn't open, which outranks a missing photo.
 */
@Composable
private fun actionPlan(uiState: AttendanceUiState): ActionPlan {
    val role = uiState.role
    val slot = uiState.activeSlot
    val isCheckOut = uiState.isCheckOutMode
    val eventualLabel = if (isCheckOut) role.checkOutAction else "Presensi masuk"
    val eventualColour = if (isCheckOut) Primary else Success

    // The semantic tokens are @Composable getters, so they're resolved here in composable scope —
    // the local helper below is a plain function and can't read them itself.
    val warningInk = WarningDark
    val errorInk = Error
    val infoInk = Info
    val mutedInk = TextSecondaryLight

    fun blocked(note: String, tone: Color = warningInk) = ActionPlan(
        label = eventualLabel,
        note = note,
        noteTone = tone,
        enabled = false,
        target = ActionTarget.NONE,
        background = eventualColour
    )

    return when {
        uiState.isSubmitting -> ActionPlan(
            label = "Mengirim presensi…",
            note = null,
            noteTone = null,
            enabled = false,
            target = ActionTarget.NONE,
            background = eventualColour,
            isBusy = true
        )

        uiState.isMockLocationDetected ->
            blocked("Matikan aplikasi lokasi palsu, lalu muat ulang lokasi.", errorInk)

        uiState.locationState == LocationFetchState.Error ->
            blocked("Lokasi belum terbaca. Ketuk baris lokasi di kartu untuk mencoba lagi.", errorInk)

        uiState.locationState != LocationFetchState.Success ->
            blocked("Menunggu lokasi…", mutedInk)

        slot == null ->
            blocked("Tidak ada jadwal presensi untuk hari ini.", mutedInk)

        slot.state == SlotState.NOT_OPEN -> {
            val opensAt = if (isCheckOut) slot.window.checkOutOpenAt else slot.window.checkInOpenAt
            val what = if (isCheckOut) "Presensi ${role.checkOutNoun}" else "Presensi masuk"
            blocked(if (opensAt != null) "$what dibuka pukul $opensAt." else "$what belum dibuka.")
        }

        slot.state == SlotState.CLOSED -> {
            val what = if (isCheckOut) "presensi ${role.checkOutNoun}" else "presensi masuk"
            blocked("Waktu $what hari ini sudah ditutup.", errorInk)
        }

        // Neither gate is actually on offer — typically a punch that landed while the server still
        // reports the old slot state. This has to outrank the requirement rows below it: those ask
        // for a reason or a photo to unlock a button that no branch would hand a target anyway, so
        // the reader would fill them in and *then* meet a dead button. The `!hasClockedIn` guard on
        // the check-in branch further down only holds if nothing jumps the queue ahead of it.
        !(isCheckOut && slot.state == SlotState.CHECK_OUT) &&
            !(!isCheckOut && slot.state == SlotState.CHECK_IN) ->
            blocked("Presensi belum bisa dilakukan sekarang.", mutedInk)

        // A departure from outside the fence is a dead end, not a step (CR-611): a check-out takes no
        // reason at all, so nothing on this screen unlocks it. It has to outrank the photo row below
        // — a selfie would be collected for a punch that still cannot be sent. The button greys out
        // and the note says where the punch has to happen, plus the part that matters most: the
        // morning already made the day count, and the missing departure is a flag on the report.
        uiState.isCheckOutBlockedByZone -> blocked(
            buildString {
                append("Presensi ${role.checkOutNoun} harus dilakukan dari dalam area sekolah.")
                if (uiState.hasClockedIn) append(" Kehadiran hari ini tetap tercatat.")
            },
            if (role.outsideZoneIsRoutine) infoInk else warningInk
        )

        // A declared status is the first thing an *arrival* from outside the zone needs, and the
        // button becomes the step that provides it rather than greying out and waiting for a toast to
        // explain. Only one thing can be missing now that the keterangan is optional, so the label
        // no longer has to choose between two.
        !uiState.isReasonSatisfied -> ActionPlan(
            label = "Pilih status",
            note = if (role.outsideZoneIsRoutine) {
                "Presensi dari luar area perlu alasan agar bisa diverifikasi."
            } else {
                "Kamu di luar area sekolah. Presensi perlu alasan dulu."
            },
            noteTone = if (role.outsideZoneIsRoutine) infoInk else warningInk,
            enabled = true,
            target = ActionTarget.REASON,
            background = Primary
        )

        // A photo this device can't take is not a step the reader can complete, so it reads as a
        // block with its real cause rather than a dead "Ambil foto" button.
        !uiState.isPhotoSatisfied && !uiState.isCameraAvailable ->
            blocked("Kamera tidak tersedia, dan presensi ini wajib berfoto. Hubungi admin sekolah.", errorInk)

        !uiState.isPhotoSatisfied -> ActionPlan(
            label = "Ambil foto",
            note = "Presensi ini wajib disertai foto.",
            noteTone = errorInk,
            enabled = true,
            target = ActionTarget.CAMERA,
            background = Primary
        )

        isCheckOut && slot.state == SlotState.CHECK_OUT -> ActionPlan(
            label = eventualLabel,
            note = null,
            noteTone = null,
            enabled = true,
            target = ActionTarget.CHECK_OUT,
            background = eventualColour
        )

        // `!hasClockedIn` restates what the gate guard above already established, and stays as the
        // local statement of the rule: after a punch lands, `isCheckOutMode` flips and the label
        // becomes "Presensi pulang" — handing that label a check-in target here would submit a
        // duplicate punch.
        slot.state == SlotState.CHECK_IN && !uiState.hasClockedIn -> ActionPlan(
            label = eventualLabel,
            note = null,
            noteTone = null,
            enabled = true,
            target = ActionTarget.CHECK_IN,
            background = eventualColour
        )

        // The server put the slot in a state that offers neither gate. Saying so beats a live button
        // that would be rejected.
        else -> blocked("Presensi belum bisa dilakukan sekarang.", mutedInk)
    }
}

@Composable
private fun NoteLine(text: String, tone: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp, start = 2.dp, end = 2.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_warning_24),
            contentDescription = null,
            tint = tone,
            modifier = Modifier.size(14.dp).padding(top = 1.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            fontFamily = CustomFontFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = tone,
            lineHeight = 16.sp
        )
    }
}

/** Today is complete. A confirmation where the button was, so the last place tapped answers back. */
@Composable
private fun FinishedStrip() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 14.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_check_circle_24),
            contentDescription = null,
            tint = Success,
            modifier = Modifier.size(17.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "Presensi hari ini sudah lengkap",
            fontFamily = CustomFontFamily,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextSecondaryLight
        )
    }
}
