package com.android.feature.classroster.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.classroster.domain.model.SchoolClass

/**
 * Bottom sheet to search + pick a single target class to move the selected students into.
 *
 * Everything lives inside a single [LazyColumn] rather than a [Column] wrapping a nested
 * [LazyColumn] — two independently scrollable containers inside a [ModalBottomSheet] fight over
 * the same drag gesture and flicker/jump when the sheet is dragged past its content height.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoveStudentsSheet(
    selectedCount: Int,
    query: String,
    loading: Boolean,
    targetClasses: List<SchoolClass>,
    selectedTargetClassId: String?,
    moving: Boolean,
    onQueryChange: (String) -> Unit,
    onSelectTarget: (String) -> Unit,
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
                    text = "Pindahkan $selectedCount Siswa",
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
                    placeholder = "Cari kelas tujuan",
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }

            when {
                loading -> item {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) { CircularProgressIndicator(color = Primary) }
                }

                targetClasses.isEmpty() -> item {
                    Text(
                        text = "Tidak ada kelas tujuan yang cocok.",
                        fontFamily = CustomFontFamily,
                        fontSize = 13.sp,
                        color = TextSecondaryLight,
                        modifier = Modifier.padding(24.dp),
                    )
                }

                else -> items(targetClasses, key = { it.id }) { schoolClass ->
                    TargetClassRow(
                        schoolClass = schoolClass,
                        selected = schoolClass.id == selectedTargetClassId,
                        onSelect = { onSelectTarget(schoolClass.id) },
                    )
                }
            }

            if (selectedTargetClassId != null) {
                item {
                    Text(
                        text = "$selectedCount siswa akan dipindahkan dan otomatis terdaftar di course " +
                            "AKTIF/DRAFT kelas tujuan, serta dikeluarkan dari course AKTIF/DRAFT kelas asal. " +
                            "Course yang sudah diarsipkan tetap menyimpan riwayat.",
                        fontFamily = CustomFontFamily,
                        fontSize = 12.sp,
                        color = TextSecondaryLight,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
            }

            item {
                ButtonCustom(
                    text = if (moving) "Memindahkan…" else "Pindahkan",
                    onClick = onConfirm,
                    isFullWidth = true,
                    enabled = !moving && selectedTargetClassId != null,
                    backgroundColor = Primary,
                    modifier = Modifier.padding(top = 16.dp),
                )
            }
        }
    }
}

@Composable
private fun TargetClassRow(
    schoolClass: SchoolClass,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onSelect),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(56.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = selected, onClick = onSelect)
            Column {
                Text(
                    text = schoolClass.name,
                    fontFamily = CustomFontFamily,
                    fontSize = 14.sp,
                    color = TextPrimaryLight,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Tingkat ${schoolClass.grade} · TA ${schoolClass.academicYear}",
                    fontFamily = CustomFontFamily,
                    fontSize = 12.sp,
                    color = TextSecondaryLight,
                )
            }
        }
    }
}
