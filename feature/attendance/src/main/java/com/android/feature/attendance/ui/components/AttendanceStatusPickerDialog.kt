package com.android.feature.attendance.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.android.feature.attendance.R
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Info
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.attendance.domain.model.AttendanceStatus

@Composable
fun AttendanceStatusPickerDialog(
    isVisible: Boolean,
    userType: String = "student",
    selectedStatus: AttendanceStatus?,
    note: String,
    onStatusSelected: (AttendanceStatus) -> Unit,
    onNoteChanged: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!isVisible) return

    val availableStatuses = when (userType.lowercase()) {
        "teacher", "staff", "guru", "tendik" -> listOf(
            AttendanceStatus.PERMISSION to "Izin",
            AttendanceStatus.SICK to "Sakit",
            AttendanceStatus.BUSINESS_TRIP to "Dinas Luar"
        )
        else -> listOf(
            AttendanceStatus.PERMISSION to "Izin",
            AttendanceStatus.SICK to "Sakit"
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Card(
            modifier = modifier
                .fillMaxWidth(0.88f)
                .wrapContentHeight()
                .padding(16.dp),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Icon
                Icon(
                    painter = painterResource(id = R.drawable.ic_description_24),
                    contentDescription = "Status Selection",
                    modifier = Modifier.size(48.dp),
                    tint = Info
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Title
                Text(
                    text = "Pilih Status Presensi",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimaryLight,
                    fontFamily = CustomFontFamily,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(4.dp))

                // Description
                Text(
                    text = "Anda berada di luar zona sekolah. Silakan pilih status presensi.",
                    fontSize = 12.sp,
                    color = TextSecondaryLight,
                    fontFamily = CustomFontFamily,
                    textAlign = TextAlign.Center,
                    lineHeight = 18.sp
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Status Buttons
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    availableStatuses.forEach { (status, label) ->
                        val isSelected = selectedStatus == status
                        val borderColor = if (isSelected) Primary.copy(alpha = 0.45f) else DividerLight
                        OutlinedButton(
                            onClick = { onStatusSelected(status) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, borderColor),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (isSelected) Primary.copy(alpha = 0.08f) else Color.Transparent,
                                contentColor = if (isSelected) Primary else TextPrimaryLight
                            )
                        ) {
                            Text(
                                text = if (isSelected) "✓ $label" else label,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = CustomFontFamily,
                                color = if (isSelected) Primary else TextPrimaryLight
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Keterangan (wajib)",
                    fontFamily = CustomFontFamily,
                    fontSize = 12.sp,
                    color = TextSecondaryLight,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Start
                )

                OutlinedTextField(
                    value = note,
                    onValueChange = onNoteChanged,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(96.dp),
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    placeholder = {
                        Text(
                            text = "Tulis alasan singkat...",
                            fontFamily = CustomFontFamily,
                            fontSize = 13.sp
                        )
                    }
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = TextPrimaryLight
                        )
                    ) {
                        Text(
                            text = "Batal",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = CustomFontFamily
                        )
                    }

                    Button(
                        onClick = onConfirm,
                        enabled = selectedStatus != null && note.isNotBlank(),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Primary)
                    ) {
                        Text(
                            text = "Konfirmasi",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = CustomFontFamily
                        )
                    }
                }
            }
        }
    }
}
