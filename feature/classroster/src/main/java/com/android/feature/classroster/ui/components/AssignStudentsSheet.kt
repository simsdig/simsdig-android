package com.android.feature.classroster.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.components.CoreSearchBar
import com.android.core.designsystem.theme.BackgroundBodySolid
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.classroster.domain.model.AvailableStudent
import com.android.feature.classroster.ui.detail.AVAILABLE_STUDENTS_LIMIT

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssignStudentsSheet(
    className: String,
    query: String,
    loading: Boolean,
    error: String?,
    showSearchingMore: Boolean,
    showLimitHint: Boolean,
    students: List<AvailableStudent>,
    selectedIds: Set<String>,
    assigning: Boolean,
    onQueryChange: (String) -> Unit,
    onRetry: () -> Unit,
    onToggle: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = BackgroundBodySolid,
        sheetState = rememberModalBottomSheetState(),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp),
        ) {
            item {
                Text(
                    text = "Tambah Siswa ke $className",
                    fontFamily = CustomFontFamily,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimaryLight,
                )
            }

            item {
                CoreSearchBar(
                    query = query,
                    onQueryChange = onQueryChange,
                    placeholder = "Cari nama siswa",
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }

            if (error != null) {
                item { SearchFailedRow(message = error, onRetry = onRetry) }
            }

            if (showSearchingMore) {
                item { SearchingMoreRow() }
            }

            if (showLimitHint) {
                item {
                    Text(
                        text = "Menampilkan $AVAILABLE_STUDENTS_LIMIT siswa pertama. " +
                            "Ketik nama untuk mencari siswa lain.",
                        fontFamily = CustomFontFamily,
                        fontSize = 12.sp,
                        color = TextSecondaryLight,
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                }
            }

            when {
                loading && students.isEmpty() -> item {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) { CircularProgressIndicator(color = Primary) }
                }

                error == null && students.isEmpty() -> item {
                    Text(
                        text = if (query.isBlank()) {
                            "Tidak ada siswa yang bisa ditambahkan."
                        } else {
                            "Tidak ada siswa yang cocok dengan \"$query\"."
                        },
                        fontFamily = CustomFontFamily,
                        fontSize = 13.sp,
                        color = TextSecondaryLight,
                        modifier = Modifier.padding(24.dp),
                    )
                }

                else -> items(students, key = { it.id }) { student ->
                    AvailableStudentRow(
                        student = student,
                        selected = student.id in selectedIds,
                        onToggle = { onToggle(student.id) },
                    )
                }
            }

            if (selectedIds.isNotEmpty()) {
                item {
                    Text(
                        text = "${selectedIds.size} siswa akan otomatis terdaftar di semua kelas belajar " +
                            "(course) AKTIF dan DRAFT milik kelas ini.",
                        fontFamily = CustomFontFamily,
                        fontSize = 12.sp,
                        color = TextSecondaryLight,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
            }

            item {
                ButtonCustom(
                    text = if (assigning) "Menambahkan…" else "Tambahkan (${selectedIds.size})",
                    onClick = onConfirm,
                    isFullWidth = true,
                    enabled = !assigning && selectedIds.isNotEmpty(),
                    backgroundColor = Primary,
                    modifier = Modifier.padding(top = 16.dp),
                )
            }
        }
    }
}

@Composable
private fun SearchingMoreRow() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(color = Primary, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
        Text(
            text = "Mencari siswa lain…",
            fontFamily = CustomFontFamily,
            fontSize = 12.sp,
            color = TextSecondaryLight,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

@Composable
private fun SearchFailedRow(message: String, onRetry: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Gagal memuat siswa. $message",
            fontFamily = CustomFontFamily,
            fontSize = 13.sp,
            color = Error,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onRetry) {
            Text(text = "Coba lagi", fontFamily = CustomFontFamily, color = Primary)
        }
    }
}

@Composable
private fun AvailableStudentRow(
    student: AvailableStudent,
    selected: Boolean,
    onToggle: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(56.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = selected, onCheckedChange = { onToggle() })
            Column {
                Text(
                    text = student.name.ifBlank { "-" },
                    fontFamily = CustomFontFamily,
                    fontSize = 14.sp,
                    color = TextPrimaryLight,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = listOfNotNull(
                    student.nisn.takeIf { it.isNotBlank() }?.let { "NISN $it" },
                    student.nipd.takeIf { it.isNotBlank() }?.let { "NIPD $it" },
                ).joinToString(" • ")
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        fontFamily = CustomFontFamily,
                        fontSize = 12.sp,
                        color = TextSecondaryLight,
                    )
                }
            }
        }
    }
}
