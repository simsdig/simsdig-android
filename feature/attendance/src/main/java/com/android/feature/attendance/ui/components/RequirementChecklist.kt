package com.android.feature.attendance.ui.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Info
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Success
import com.android.core.designsystem.theme.TextDisabledLight
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.TrackLight
import com.android.core.designsystem.theme.WarningDark
import com.android.feature.attendance.R
import com.android.feature.attendance.ui.AttendanceUiState

// ============================================================================
// SYARAT PRESENSI — what today's punch still needs, as rows you can act on.
//
// Replaces a 100dp always-on textarea and a 200dp always-on photo dropzone that
// between them pushed the primary action below the fold on every single visit.
// Each requirement is now one row that states its own state, and tapping it goes
// straight to the thing that satisfies it. A row only exists when the server's
// config or the current zone status actually calls for it — nothing here is a
// client-invented rule.
// ============================================================================

@Composable
fun RequirementChecklist(
    uiState: AttendanceUiState,
    onCapturePhoto: () -> Unit,
    onRemovePhoto: () -> Unit,
    onOpenReasonPicker: () -> Unit,
    onMemoChanged: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val showReason = uiState.requiresReason
    // Once today is done there is nothing left to satisfy, so the whole group goes away rather than
    // lingering as a read-only form. Same predicate the action bar uses, so the bar can't be
    // reporting a finished day while these rows still ask for things.
    val showPhoto = !uiState.isDayComplete
    val showMemo = !uiState.isDayComplete && !showReason

    if (!showReason && !showPhoto && !showMemo) return

    Column(modifier = modifier.fillMaxWidth()) {
        SectionLabel(uiState.role.requirementsTitle(isOutsideZone = showReason))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(BackgroundPaperLight)
        ) {
            var isFirst = true

            if (showReason) {
                ReasonRow(uiState = uiState, onClick = onOpenReasonPicker)
                isFirst = false
            }

            if (showPhoto) {
                if (!isFirst) RowDivider()
                PhotoRow(
                    uiState = uiState,
                    onCapture = onCapturePhoto,
                    onRemove = onRemovePhoto
                )
                isFirst = false
            }

            if (showMemo) {
                if (!isFirst) RowDivider()
                MemoRow(value = uiState.memo, onValueChange = onMemoChanged)
            }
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

// ---- reason -----------------------------------------------------------------

@Composable
private fun ReasonRow(uiState: AttendanceUiState, onClick: () -> Unit) {
    val reason = uiState.selectedReason
    val tone = if (uiState.role.outsideZoneIsRoutine) Info else WarningDark

    RequirementRow(
        onClick = onClick,
        leading = { RowIcon(R.drawable.ic_location_24, tone) },
        label = if (uiState.role.outsideZoneIsRoutine) "Status dinas luar" else "Status di luar area",
        // The keterangan is optional, so it's shown when written and never reported as missing —
        // this row used to say "keterangan belum diisi" about a field nothing required.
        value = when {
            reason == null -> "Pilih status"
            uiState.reasonNote.isNotBlank() -> "${reason.label} · ${uiState.reasonNote}"
            else -> reason.label
        },
        valueColor = if (reason == null) tone else TextSecondaryLight,
        isSatisfied = uiState.isReasonSatisfied,
        isRequired = true
    )
}

// ---- photo ------------------------------------------------------------------

@Composable
private fun PhotoRow(
    uiState: AttendanceUiState,
    onCapture: () -> Unit,
    onRemove: () -> Unit
) {
    val required = uiState.isPhotoRequired
    val captured = uiState.capturedPhotoUri

    if (captured != null) {
        RequirementRow(
            // Retaking means removing first — one X, no second hidden gesture on the thumbnail.
            onClick = null,
            leading = {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(TrackLight)
                ) {
                    AsyncImage(
                        model = captured,
                        contentDescription = "Foto presensi",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (uiState.isUploadingPhoto) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.45f)),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                        }
                    }
                }
            },
            label = "Foto",
            value = when {
                uiState.isUploadingPhoto -> "Mengunggah…"
                uiState.uploadedPhotoKey != null -> "Siap dikirim"
                // Capture is what the rule asks for; delivery can wait for a connection.
                else -> "Tersimpan di perangkat, dikirim saat online"
            },
            isSatisfied = !uiState.isUploadingPhoto,
            isRequired = required,
            trailing = {
                Icon(
                    painter = painterResource(R.drawable.ic_close_24),
                    contentDescription = "Hapus foto",
                    tint = TextSecondaryLight,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onRemove() }
                        .padding(6.dp)
                )
            }
        )
        return
    }

    val unavailable = !uiState.isCameraAvailable
    RequirementRow(
        onClick = if (unavailable) null else onCapture,
        leading = {
            RowIcon(
                if (unavailable) R.drawable.ic_camera_slash_24 else R.drawable.ic_camera_24,
                when {
                    // Nothing the reader can do about a missing camera, so it never gets the red
                    // treatment that means "fix this".
                    unavailable -> TextDisabledLight
                    required -> Error
                    else -> Primary
                }
            )
        },
        label = "Foto",
        value = when {
            unavailable -> "Kamera tidak tersedia"
            required -> "Wajib untuk presensi ini"
            else -> "Opsional"
        },
        valueColor = if (required && !unavailable) Error else TextSecondaryLight,
        isSatisfied = !required,
        isRequired = required
    )
}

// ---- memo -------------------------------------------------------------------

/**
 * The optional note, collapsed until wanted. It used to be a permanently open 100dp field that most
 * visits scrolled past without touching.
 */
@Composable
private fun MemoRow(value: String, onValueChange: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val isOpen = expanded || value.isNotBlank()

    Column(modifier = Modifier.fillMaxWidth()) {
        RequirementRow(
            onClick = { expanded = !expanded },
            leading = { RowIcon(R.drawable.ic_description_24, TextSecondaryLight) },
            label = "Catatan",
            value = value.ifBlank { "Opsional" },
            isSatisfied = true,
            isRequired = false,
            trailing = {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_down_24),
                    contentDescription = null,
                    tint = TextSecondaryLight,
                    modifier = Modifier.size(18.dp)
                )
            }
        )

        AnimatedVisibility(visible = isOpen) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 66.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, DividerLight, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    if (value.isEmpty()) {
                        Text(
                            text = "Ada yang perlu diketahui soal kehadiran hari ini?",
                            fontFamily = CustomFontFamily,
                            fontSize = 13.sp,
                            color = TextSecondaryLight.copy(alpha = 0.6f)
                        )
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        textStyle = TextStyle(
                            fontFamily = CustomFontFamily,
                            fontSize = 13.sp,
                            color = TextPrimaryLight
                        ),
                        cursorBrush = SolidColor(Primary),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

// ---- shared row -------------------------------------------------------------

/**
 * One requirement. States what it is, where it stands, and — when there's something to do — where
 * tapping goes. The trailing slot defaults to a check once satisfied and a chevron while not, so a
 * row never needs a separate legend to be read.
 */
@Composable
private fun RequirementRow(
    label: String,
    value: String,
    isSatisfied: Boolean,
    isRequired: Boolean,
    leading: @Composable () -> Unit,
    onClick: (() -> Unit)?,
    valueColor: Color = TextSecondaryLight,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        leading()
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = label,
                    fontFamily = CustomFontFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimaryLight
                )
                if (isRequired && !isSatisfied) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "WAJIB",
                        fontFamily = CustomFontFamily,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        color = Error
                    )
                }
            }
            Text(
                text = value,
                fontFamily = CustomFontFamily,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                color = valueColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(10.dp))
        when {
            trailing != null -> trailing()
            isSatisfied -> Icon(
                painter = painterResource(R.drawable.ic_check_circle_24),
                contentDescription = null,
                tint = Success,
                modifier = Modifier.size(18.dp)
            )
            else -> Icon(
                painter = painterResource(R.drawable.ic_arrow_forward_24),
                contentDescription = null,
                tint = TextSecondaryLight,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun RowIcon(resId: Int, tint: Color) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(tint.copy(alpha = 0.10f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(resId),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(17.dp)
        )
    }
}

@Composable
private fun RowDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 62.dp)
            .height(1.dp)
            .background(DividerLight)
    )
}
