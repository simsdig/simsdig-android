package com.android.feature.attendance.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Info
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Success
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.WarningDark
import com.android.core.designsystem.theme.WhiteNeutral
import com.android.feature.attendance.R
import com.android.feature.attendance.domain.model.AttendanceSchedule
import com.android.feature.attendance.domain.usecase.PeriodicTapSchedule
import com.android.feature.attendance.ui.AttendanceUiState
import com.android.feature.attendance.ui.LocationFetchState

// ============================================================================
// The parts of the v2 day (SG-108) the arc does not show: a day that owes
// nothing, a day with more than one shift, the periodic tap, and the way out for
// someone who cannot come. Functional only — SG-127 builds them to the Figma
// frames.
// ============================================================================

/**
 * A day the reader owes no attendance on (KB SG-A-12 rule 12): no schedule for their group today,
 * or no group at all. It replaces the whole punch flow, like [HolidayCard], because there is no
 * button to press — and a disabled one would only invite a tap.
 */
@Composable
fun NoScheduleCard(dateLabel: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(BackgroundPaperLight)
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(Info.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_calendar_24),
                contentDescription = null,
                tint = Info,
                modifier = Modifier.size(26.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Tidak ada jadwal presensi",
            fontFamily = CustomFontFamily,
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
            color = TextPrimaryLight,
            textAlign = TextAlign.Center
        )
        if (dateLabel.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = dateLabel,
                fontFamily = CustomFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = TextSecondaryLight,
                textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Kelompok presensimu tidak punya jadwal hari ini, jadi tidak ada presensi yang perlu dilakukan.",
            fontFamily = CustomFontFamily,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            color = TextSecondaryLight,
            textAlign = TextAlign.Center,
            lineHeight = 18.sp
        )
    }
}

/**
 * Every shift of the day, when there is more than one (KB SG-A-12 rule 10). The arc shows the one in
 * force; this says which others exist, so a reader on the evening shift is not left wondering why
 * the morning's range is the one on screen. [activeScheduleId] is the schedule in force.
 */
@Composable
fun TodaySchedulesCard(
    schedules: List<AttendanceSchedule>,
    activeScheduleId: String,
    modifier: Modifier = Modifier
) {
    if (schedules.size < 2) return

    Column(modifier = modifier.fillMaxWidth()) {
        SectionTitle("Jadwal hari ini")
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(BackgroundPaperLight)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            schedules.forEachIndexed { index, schedule ->
                val isActive = schedule.scheduleId == activeScheduleId
                val window = schedule.window
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (isActive) Primary else TextSecondaryLight.copy(alpha = 0.35f))
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Jadwal ${index + 1} · ${window.startAt.orDash()}–${window.endAt.orDash()}" +
                                if (isActive) " (berlaku sekarang)" else "",
                            fontFamily = CustomFontFamily,
                            fontSize = 12.5.sp,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                            color = TextPrimaryLight
                        )
                        Text(
                            text = buildString {
                                append("Masuk ${window.checkInOpenAt.orDash()}–${window.checkInCloseAt.orDash()}")
                                if (window.checkOutOpenAt != null) {
                                    append(" · Pulang ${window.checkOutOpenAt}–${window.checkOutCloseAt.orDash()}")
                                }
                            },
                            fontFamily = CustomFontFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = TextSecondaryLight
                        )
                    }
                }
            }
        }
    }
}

/**
 * The periodic tap (KB SG-A-12 rules 17, 18 and 90): shown while the schedule asks for one and the
 * school day runs, asking for a tap in every period until this one has it. A missed period changes
 * nothing about the day, so this never reads as a warning — only as a request.
 *
 * Held to the punch's own rules, so it shares the screen's location and photo: a schedule that wants
 * a photo turns the button into "Ambil foto" first, like the action bar does.
 */
@Composable
fun PeriodicTapCard(
    uiState: AttendanceUiState,
    onTap: () -> Unit,
    onCapturePhoto: () -> Unit,
    modifier: Modifier = Modifier
) {
    val schedule = uiState.periodicSchedule ?: return
    val period = uiState.currentPeriod ?: return

    val range = "${PeriodicTapSchedule.formatMinutes(period.startMinute)}–" +
        PeriodicTapSchedule.formatMinutes(period.endMinute)
    val tapped = uiState.isCurrentPeriodTapped
    val needsPhoto = uiState.isPhotoRequired && uiState.capturedPhotoUri == null
    val hasLocation = uiState.locationState == LocationFetchState.Success && !uiState.isMockLocationDetected

    Column(modifier = modifier.fillMaxWidth()) {
        SectionTitle("Tap berkala")
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(BackgroundPaperLight)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Text(
                text = "Tiap ${schedule.intervalMinutes} menit · periode ${period.index + 1} dari ${period.count} ($range)",
                fontFamily = CustomFontFamily,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimaryLight,
                lineHeight = 17.sp
            )
            val coverage = uiState.periodicRequired?.takeIf { it > 0 }?.let { required ->
                "${uiState.periodicMet ?: 0} dari $required periode sudah tercatat hari ini."
            }
            Text(
                text = when {
                    // The last period runs on to the end of the school day; nothing opens after it.
                    tapped && period.index == period.count - 1 ->
                        "Periode terakhir sudah tercatat. Tidak ada tap berkala lagi hari ini."
                    tapped -> "Periode ini sudah tercatat. Tap berikutnya dibuka pukul " +
                        "${PeriodicTapSchedule.formatMinutes(period.endMinute)}."
                    !uiState.isUserInsideZone && hasLocation -> "Tap berkala harus dilakukan dari dalam area sekolah."
                    else -> "Lakukan satu tap di periode ini. Tap yang terlewat tidak mengubah status hari ini."
                } + (coverage?.let { " $it" } ?: ""),
                fontFamily = CustomFontFamily,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                color = if (!tapped && !uiState.isUserInsideZone && hasLocation) WarningDark else TextSecondaryLight,
                lineHeight = 16.sp,
                modifier = Modifier.padding(top = 4.dp)
            )

            if (!tapped) {
                Spacer(Modifier.height(12.dp))
                val enabled = !uiState.isPeriodicSubmitting && !uiState.isSubmitting && hasLocation &&
                    uiState.isUserInsideZone && (!needsPhoto || uiState.isCameraAvailable)
                ButtonCustom(
                    text = when {
                        uiState.isPeriodicSubmitting -> "Mengirim tap…"
                        needsPhoto -> "Ambil foto"
                        else -> "Tap sekarang"
                    },
                    onClick = { if (needsPhoto) onCapturePhoto() else onTap() },
                    enabled = enabled,
                    isFullWidth = true,
                    backgroundColor = Primary,
                    textColor = WhiteNeutral,
                    icon = if (uiState.isPeriodicSubmitting) {
                        {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = WhiteNeutral,
                                strokeWidth = 2.dp
                            )
                        }
                    } else {
                        null
                    },
                    modifier = Modifier.height(46.dp)
                )
            } else {
                Row(
                    modifier = Modifier.padding(top = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_check_circle_24),
                        contentDescription = null,
                        tint = Success,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Sudah tap",
                        fontFamily = CustomFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Success
                    )
                }
            }
        }
    }
}

/**
 * The way out for someone who cannot come: Izin, Sakit and — for a teacher or staff member — Dinas
 * Luar and Cuti (KB SG-A-12 rules 26 to 30). Shown only when `/me/config` offers the reader
 * something to file.
 */
@Composable
fun ReportAbsenceLink(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(BackgroundPaperLight)
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_description_24),
            contentDescription = null,
            tint = Primary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Tidak bisa hadir?",
                fontFamily = CustomFontFamily,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimaryLight
            )
            Text(
                text = "Ajukan izin, sakit, atau lihat dan batalkan pengajuanmu",
                fontFamily = CustomFontFamily,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                color = TextSecondaryLight,
                lineHeight = 16.sp
            )
        }
        Icon(
            painter = painterResource(R.drawable.ic_arrow_forward_24),
            contentDescription = null,
            tint = Primary,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text.uppercase(),
        fontFamily = CustomFontFamily,
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.2.sp,
        color = TextSecondaryLight,
        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
    )
}

private fun String?.orDash(): String = this?.takeIf { it.isNotBlank() } ?: "–"
