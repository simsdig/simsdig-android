package com.android.feature.attendance.ui.components

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Error16
import com.android.core.designsystem.theme.Error8
import com.android.core.designsystem.theme.ErrorDark
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.attendance.R
import com.android.feature.attendance.data.local.AttendanceFailedPunch
import com.android.feature.attendance.ui.AttendanceUiState
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.TimeZone

// ============================================================================
// PRESENSI GAGAL TERKIRIM — the one screen element that exists because a punch
// did NOT happen.
//
// A punch queued offline is sent later with no timestamp of its own; the server
// stamps it on arrival and re-checks the window against that, so a check-in
// made at 06:50 with no signal can be refused once the window has closed. That
// refusal used to be dropped on the floor — photo deleted, entry removed, no
// message anywhere — leaving someone who believed they had clocked in to be
// filed as Alpa by the day-close job. This card is what says otherwise, and it
// stays until it is dismissed.
// ============================================================================

@Composable
fun FailedPunchCard(
    uiState: AttendanceUiState,
    onDismiss: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (uiState.failedPunches.isEmpty()) return

    val zoneId = remember(uiState.config?.timeZone) {
        runCatching { ZoneId.of(uiState.config?.timeZone.orEmpty()) }
            .getOrElse { ZoneId.of(TimeZone.getDefault().id) }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        uiState.failedPunches.forEach { failure ->
            FailureRow(
                failure = failure,
                zoneId = zoneId,
                onDismiss = { onDismiss(failure.clientRequestId) }
            )
        }
    }
}

@Composable
private fun FailureRow(
    failure: AttendanceFailedPunch,
    zoneId: ZoneId,
    onDismiss: () -> Unit
) {
    val gate = if (failure.isCheckIn) "masuk" else "keluar"
    // The time the reader actually punched — the only timestamp that means anything to them here,
    // and precisely the one the server never received.
    val attemptedAt = remember(failure.queuedAtEpochMillis, zoneId) {
        runCatching {
            Instant.ofEpochMilli(failure.queuedAtEpochMillis)
                .atZone(zoneId)
                .format(DateTimeFormatter.ofPattern("HH:mm, d MMM", Locale("id", "ID")))
        }.getOrNull()
    }
    // A path whose file is gone is treated as no photo rather than rendered as a broken tile —
    // same rule as the evidence card.
    val photoPath = failure.photoFilePath?.takeIf { File(it).exists() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Error8)
            .border(1.dp, Error16, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(
                painter = painterResource(R.drawable.ic_error_24),
                contentDescription = null,
                tint = ErrorDark,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Presensi $gate belum tercatat",
                    fontFamily = CustomFontFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = ErrorDark
                )
                Text(
                    text = failure.message?.takeIf { it.isNotBlank() }
                        ?: "Server menolak presensi ini saat dikirim ulang.",
                    fontFamily = CustomFontFamily,
                    fontSize = 12.sp,
                    color = TextPrimaryLight,
                    lineHeight = 17.sp
                )
                Text(
                    text = buildString {
                        append("Disimpan offline")
                        if (attemptedAt != null) append(" pukul $attemptedAt")
                        append(". Hubungi wali kelas atau bagian kepegawaian agar hari ini tidak tercatat Alpa.")
                    },
                    fontFamily = CustomFontFamily,
                    fontSize = 11.5.sp,
                    color = TextSecondaryLight,
                    lineHeight = 16.sp
                )
            }
        }

        if (photoPath != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                ) {
                    AsyncImage(
                        model = Uri.fromFile(File(photoPath)),
                        contentDescription = "Foto presensi yang gagal terkirim",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Foto masih tersimpan di perangkat sebagai bukti.",
                    modifier = Modifier.weight(1f),
                    fontFamily = CustomFontFamily,
                    fontSize = 11.5.sp,
                    color = TextSecondaryLight,
                    lineHeight = 16.sp
                )
            }
        }

        // Dismissal is the acknowledgement: it is what finally deletes the photo, so it is worded as
        // a decision ("Saya mengerti") rather than a close button someone taps past.
        Text(
            text = "Saya mengerti",
            modifier = Modifier
                .align(Alignment.End)
                .clip(RoundedCornerShape(10.dp))
                .clickable { onDismiss() }
                .padding(horizontal = 12.dp, vertical = 6.dp),
            fontFamily = CustomFontFamily,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = ErrorDark
        )
    }
}
