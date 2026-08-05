package com.android.feature.attendance.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.WhiteNeutral
import com.android.feature.attendance.R
import com.android.feature.attendance.domain.model.AttendanceReason
import com.android.feature.attendance.ui.AttendanceRole

// ============================================================================
// ALASAN DI LUAR AREA — one decision, one surface. Reached from the check-in gate
// only: a reason resolves the whole day's verdict, so the server accepts one on an
// arrival and refuses it on a departure (CR-611).
//
// This used to be a Material DropdownMenu wedged into the presence card with the
// keterangan field beside it, which read as a form to fill rather than a choice
// to make. A bottom sheet puts the whole catalogue in reach of a thumb and keeps
// the reason and its keterangan together, where the second only appears if the
// chosen reason actually demands it.
//
// The catalogue is entirely the school's own (config.reasons) — no fallback list
// is hardcoded here, so a school that hasn't configured any reasons shows none
// rather than options the server would reject.
// ============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReasonPickerSheet(
    reasons: List<AttendanceReason>,
    selectedReason: AttendanceReason?,
    note: String,
    role: AttendanceRole,
    onReasonSelected: (AttendanceReason) -> Unit,
    onNoteChanged: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    // Choosing a status is the whole requirement. The keterangan is offered alongside it and used to
    // be mandatory for a `requiresEvidence` reason — a rule invented here, not in the contract, where
    // `requiresEvidence` means a photo. It reads as optional now, as it does on iOS.
    val canConfirm = selectedReason != null

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = BackgroundPaperLight,
        dragHandle = { SheetHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp)
        ) {
            Text(
                text = if (role.outsideZoneIsRoutine) "Alasan dinas luar" else "Alasan presensi di luar area",
                fontFamily = CustomFontFamily,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimaryLight
            )
            Spacer(Modifier.height(4.dp))
            Text(
                // The photo is named here, once, because it is now attached to every status rather
                // than to the few carrying `requiresEvidence` — a per-option "Perlu foto" label
                // repeated on every row would only say the same thing four times.
                // Named as the *arrival* since CR-611: a departure cannot declare a status at all, so
                // this sheet is only ever reached at the check-in gate.
                text = if (role.outsideZoneIsRoutine) {
                    "Presensi masuk dari luar area sekolah perlu satu alasan dan satu foto supaya bisa diverifikasi."
                } else {
                    "Kamu sedang di luar area sekolah. Pilih alasannya dan ambil foto supaya presensi masuk bisa diproses."
                },
                fontFamily = CustomFontFamily,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                color = TextSecondaryLight,
                lineHeight = 18.sp
            )

            Spacer(Modifier.height(16.dp))

            if (reasons.isEmpty()) {
                EmptyReasons()
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    reasons.forEach { reason ->
                        ReasonOption(
                            reason = reason,
                            isSelected = reason.id == selectedReason?.id,
                            onClick = { onReasonSelected(reason) }
                        )
                    }
                }
            }

            // Offered as soon as a status is chosen, not gated on `requiresEvidence`: a keterangan
            // helps whoever verifies this whatever the status, and demanding it helped no one.
            if (selectedReason != null) {
                Spacer(Modifier.height(18.dp))
                NoteField(value = note, onValueChange = onNoteChanged)
            }

            Spacer(Modifier.height(20.dp))

            ButtonCustom(
                text = "Simpan alasan",
                onClick = onDismiss,
                enabled = canConfirm,
                isFullWidth = true,
                backgroundColor = Primary,
                textColor = WhiteNeutral,
                modifier = Modifier.height(52.dp)
            )
        }
    }
}

@Composable
private fun SheetHandle() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = 34.dp, height = 4.dp)
                .clip(CircleShape)
                .background(DividerLight)
        )
    }
}

@Composable
private fun ReasonOption(
    reason: AttendanceReason,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (isSelected) Primary.copy(alpha = 0.08f) else BackgroundPaperLight)
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) Primary else DividerLight,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Just the label. The photo requirement moved to the sheet's own subtitle once it stopped
        // depending on `requiresEvidence`: a badge on some rows and not others implied the unbadged
        // ones were cheaper, and they are not.
        Text(
            text = reason.label,
            fontFamily = CustomFontFamily,
            fontSize = 14.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = TextPrimaryLight,
            modifier = Modifier.weight(1f)
        )
        if (isSelected) {
            Spacer(Modifier.width(10.dp))
            Icon(
                painter = painterResource(R.drawable.ic_check_circle_24),
                contentDescription = null,
                tint = Primary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun NoteField(value: String, onValueChange: (String) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "KETERANGAN",
                fontFamily = CustomFontFamily,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
                color = TextSecondaryLight
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "OPSIONAL",
                fontFamily = CustomFontFamily,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                color = TextSecondaryLight
            )
        }
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 74.dp)
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, DividerLight, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 11.dp)
        ) {
            if (value.isEmpty()) {
                Text(
                    text = "Tulis alasan singkat, misalnya lokasi dan keperluannya.",
                    fontFamily = CustomFontFamily,
                    fontSize = 13.sp,
                    color = TextSecondaryLight.copy(alpha = 0.6f),
                    lineHeight = 18.sp
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                textStyle = TextStyle(
                    fontFamily = CustomFontFamily,
                    fontSize = 13.sp,
                    color = TextPrimaryLight,
                    lineHeight = 18.sp
                ),
                cursorBrush = SolidColor(Primary),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * An empty catalogue is a school-configuration gap, not a user mistake — so this says what's missing
 * and who can fix it, instead of offering an action that would fail.
 */
@Composable
private fun EmptyReasons() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Error.copy(alpha = 0.06f))
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painter = painterResource(R.drawable.ic_warning_24),
                contentDescription = null,
                tint = Error,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Belum ada pilihan alasan",
                fontFamily = CustomFontFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimaryLight
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Sekolah belum mengatur daftar alasan presensi. Hubungi admin sekolah untuk bisa presensi dari luar area.",
            fontFamily = CustomFontFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = TextSecondaryLight,
            lineHeight = 17.sp
        )
    }
}
