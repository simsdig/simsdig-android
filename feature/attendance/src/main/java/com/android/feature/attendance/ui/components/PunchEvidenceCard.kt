package com.android.feature.attendance.ui.components

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Info
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.TrackLight
import com.android.feature.attendance.R
import com.android.feature.attendance.data.local.AttendancePunchEvidence
import com.android.feature.attendance.ui.AttendanceUiState
import java.io.File

// ============================================================================
// BUKTI PRESENSI — what was actually sent with today's punches, shown back.
//
// The photo and the note used to be write-only: captured, uploaded, and then
// gone from the screen the moment the punch landed. The note has a server-side
// source (the record's own `note`) and survives a refresh through it; the photo
// has none — no self-service attendance payload returns one — so it is read from
// copy this device kept. A row therefore renders whatever it has and never
// claims evidence is missing just because this phone isn't the one that sent it.
// ============================================================================

@Composable
fun PunchEvidenceCard(
    uiState: AttendanceUiState,
    modifier: Modifier = Modifier
) {
    if (!uiState.hasPunchEvidence) return

    var previewPhotoPath by remember { mutableStateOf<String?>(null) }

    // Shown once for the day rather than on a gate: both punches write to the same `note` field
    // server-side. Suppressed when a gate row is already showing that exact text.
    val gateNotes = listOfNotNull(
        uiState.checkInEvidence?.note?.takeIf { it.isNotBlank() },
        uiState.checkOutEvidence?.note?.takeIf { it.isNotBlank() }
    )
    val dayNote = uiState.todayNote?.takeIf { it !in gateNotes }

    Column(modifier = modifier.fillMaxWidth()) {
        SectionLabel("Bukti presensi hari ini")

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(BackgroundPaperLight)
        ) {
            var isFirst = true

            if (uiState.hasClockedIn) {
                EvidenceRow(
                    label = "Masuk",
                    time = uiState.clockInTime,
                    evidence = uiState.checkInEvidence,
                    // The first row carries the day's declared status (a letter's Dinas Luar or
                    // Dispensasi stands even over a punch); repeating it under Pulang would read as
                    // a second declaration.
                    fallbackStatus = uiState.todayStatusLabel,
                    onPhotoClick = { previewPhotoPath = it }
                )
                isFirst = false
            }

            if (uiState.hasClockedOut) {
                if (!isFirst) HorizontalDivider(color = DividerLight, thickness = 0.6.dp)
                EvidenceRow(
                    label = "Pulang",
                    time = uiState.clockOutTime,
                    evidence = uiState.checkOutEvidence,
                    // A day with a departure and no arrival has no Masuk row to carry the status.
                    fallbackStatus = uiState.todayStatusLabel.takeIf { !uiState.hasClockedIn },
                    onPhotoClick = { previewPhotoPath = it }
                )
                isFirst = false
            }

            if (dayNote != null) {
                if (!isFirst) HorizontalDivider(color = DividerLight, thickness = 0.6.dp)
                DayNoteRow(note = dayNote)
            }
        }
    }

    previewPhotoPath?.let { path ->
        PhotoPreviewDialog(path = path, onDismiss = { previewPhotoPath = null })
    }
}

@Composable
private fun EvidenceRow(
    label: String,
    time: String?,
    evidence: AttendancePunchEvidence?,
    fallbackStatus: String?,
    onPhotoClick: (String) -> Unit
) {
    // A path whose file is gone (cleared storage, an app reinstall) is treated as no photo rather
    // than rendered as a broken tile.
    val photoPath = evidence?.photoFilePath?.takeIf { File(it).exists() }
    val status = fallbackStatus
    val note = evidence?.note?.takeIf { it.isNotBlank() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(TrackLight)
                .then(if (photoPath != null) Modifier.clickable { onPhotoClick(photoPath) } else Modifier),
            contentAlignment = Alignment.Center
        ) {
            if (photoPath != null) {
                AsyncImage(
                    model = Uri.fromFile(File(photoPath)),
                    contentDescription = "Foto presensi $label",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    painter = painterResource(R.drawable.ic_check_circle_24),
                    contentDescription = null,
                    tint = TextSecondaryLight,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(Modifier.width(12.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = if (time != null) "$label · $time" else label,
                fontFamily = CustomFontFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimaryLight
            )

            if (status != null) {
                Text(
                    text = status,
                    fontFamily = CustomFontFamily,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = Info
                )
            }

            Text(
                text = note ?: if (photoPath != null) "Foto terkirim" else "Tanpa catatan",
                fontFamily = CustomFontFamily,
                fontSize = 12.sp,
                color = TextSecondaryLight,
                lineHeight = 17.sp
            )
        }

        if (photoPath != null) {
            Icon(
                painter = painterResource(R.drawable.ic_arrow_forward_24),
                contentDescription = null,
                tint = Primary,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun DayNoteRow(note: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = "Catatan tersimpan",
            fontFamily = CustomFontFamily,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextSecondaryLight
        )
        Text(
            text = note,
            fontFamily = CustomFontFamily,
            fontSize = 12.5.sp,
            color = TextPrimaryLight,
            lineHeight = 18.sp
        )
    }
}

@Composable
private fun PhotoPreviewDialog(path: String, onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.92f))
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = Uri.fromFile(File(path)),
                contentDescription = "Foto presensi",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            )
            Text(
                text = "Ketuk untuk menutup",
                fontFamily = CustomFontFamily,
                fontSize = 12.sp,
                color = Color.White.copy(alpha = 0.75f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 36.dp)
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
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
