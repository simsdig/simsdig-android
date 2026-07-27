package com.android.feature.classroster.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.classroster.domain.model.UnassignStudentStatus

private data class StatusOption(val label: String, val status: UnassignStudentStatus?)

private val statusOptions = listOf(
    StatusOption("Tidak diubah (tetap aktif)", null),
    StatusOption("Pindah sekolah", UnassignStudentStatus.TRANSFERRED),
    StatusOption("Keluar / putus sekolah", UnassignStudentStatus.DROPPED_OUT),
)

/** Confirmation dialog for removing the selected students from the class, with a status choice. */
@Composable
fun UnassignConfirmDialog(
    selectedCount: Int,
    status: UnassignStudentStatus?,
    unassigning: Boolean,
    onStatusChange: (UnassignStudentStatus?) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Keluarkan $selectedCount Siswa?",
                fontFamily = CustomFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = TextPrimaryLight,
            )
        },
        text = {
            Column {
                Text(
                    text = "$selectedCount siswa akan dikeluarkan dari kelas ini dan course AKTIF/DRAFT-nya. " +
                        "Course yang sudah diarsipkan tetap menyimpan riwayat.",
                    fontFamily = CustomFontFamily,
                    fontSize = 13.sp,
                    color = TextSecondaryLight,
                )
                statusOptions.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(
                                selected = status == option.status,
                                onClick = { onStatusChange(option.status) },
                            )
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = status == option.status, onClick = { onStatusChange(option.status) })
                        Text(text = option.label, fontFamily = CustomFontFamily, fontSize = 13.sp, color = TextPrimaryLight)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = !unassigning) {
                Text(
                    text = if (unassigning) "Mengeluarkan…" else "Keluarkan",
                    fontFamily = CustomFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    color = Error,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !unassigning) {
                Text(text = "Batal", fontFamily = CustomFontFamily)
            }
        },
    )
}
