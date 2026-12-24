package com.android.feature.classroster.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight

@Composable
fun UnassignConfirmDialog(
    selectedCount: Int,
    unassigning: Boolean,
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
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "$selectedCount siswa akan dikeluarkan dari kelas ini dan course AKTIF/DRAFT-nya. " +
                        "Course yang sudah diarsipkan tetap menyimpan riwayat.",
                    fontFamily = CustomFontFamily,
                    fontSize = 13.sp,
                    color = TextSecondaryLight,
                )
                Text(
                    text = "Status siswa di sekolah tidak berubah. Untuk mencatat siswa yang keluar dari sekolah, " +
                        "ubah statusnya di web SIMSDIG.",
                    fontFamily = CustomFontFamily,
                    fontSize = 13.sp,
                    color = TextSecondaryLight,
                )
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
