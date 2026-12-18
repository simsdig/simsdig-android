package com.android.feature.violation.ui.create.components

import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.size
import com.android.core.designsystem.R as DsR
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.components.CoreSearchBar
import com.android.core.designsystem.components.CoreSearchBarDefaults
import com.android.core.designsystem.components.Dimens
import com.android.feature.violation.domain.model.StudentOption

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudentPickerField(
    label: String,
    selected: List<StudentOption>,
    query: String,
    results: List<StudentOption>,
    isSearching: Boolean,
    searchError: String?,
    canAddMore: Boolean,
    onQueryChange: (String) -> Unit,
    onToggle: (StudentOption) -> Unit,
    modifier: Modifier = Modifier,
    errorMessage: String? = null
) {
    var showSheet by remember { mutableStateOf(false) }
    val borderColor = if (errorMessage != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline

    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Column(
            modifier = Modifier
                .padding(top = 6.dp)
                .fillMaxWidth()
                .border(BorderStroke(1.dp, borderColor), RoundedCornerShape(Dimens.INPUT_CORNER_RADIUS))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (selected.isEmpty()) {
                Text(
                    text = "Belum ada siswa dipilih",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    selected.forEach { student ->
                        InputChip(
                            selected = true,
                            onClick = { onToggle(student) },
                            label = { Text(student.name) },
                            trailingIcon = {
                                Icon(
                                    painter = painterResource(DsR.drawable.ic_close_24),
                                    contentDescription = "Hapus ${student.name}",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        )
                    }
                }
            }
            OutlinedButton(onClick = { showSheet = true }) {
                Icon(painterResource(DsR.drawable.ic_add_24), contentDescription = null)
                Text(text = "Tambah siswa", modifier = Modifier.padding(start = 6.dp))
            }
        }
        if (errorMessage != null) {
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 4.dp, start = 4.dp)
            )
        }
    }

    if (showSheet) {
        StudentPickerSheet(
            selected = selected,
            query = query,
            results = results,
            isSearching = isSearching,
            searchError = searchError,
            canAddMore = canAddMore,
            onQueryChange = onQueryChange,
            onToggle = onToggle,
            onDismiss = { showSheet = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudentPickerSheet(
    selected: List<StudentOption>,
    query: String,
    results: List<StudentOption>,
    isSearching: Boolean,
    searchError: String?,
    canAddMore: Boolean,
    onQueryChange: (String) -> Unit,
    onToggle: (StudentOption) -> Unit,
    onDismiss: () -> Unit
) {
    val selectedIds = selected.map { it.id }.toSet()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.CONTENT_HORIZONTAL_PADDING),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Pilih Siswa",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onDismiss) { Text("Selesai (${selected.size})") }
            }
            CoreSearchBar(
                query = query,
                onQueryChange = onQueryChange,
                placeholder = "Cari nama atau NISN",
                debounceMillis = CoreSearchBarDefaults.DEBOUNCE_MILLIS
            )
            Box(modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp, max = 420.dp)) {
                when {
                    searchError != null -> Text(
                        text = searchError,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.align(Alignment.Center)
                    )
                    isSearching && results.isEmpty() -> Text(
                        text = "Mencari...",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.Center)
                    )
                    results.isEmpty() -> Text(
                        text = "Siswa tidak ditemukan",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.Center)
                    )
                    else -> LazyColumn {
                        items(results, key = { it.id }) { student ->
                            val isSelected = student.id in selectedIds
                            StudentRow(
                                student = student,
                                isSelected = isSelected,
                                enabled = isSelected || canAddMore,
                                onClick = { onToggle(student) }
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudentRow(
    student: StudentOption,
    isSelected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = isSelected, onCheckedChange = null, enabled = enabled)
        Column(modifier = Modifier.padding(start = 12.dp)) {
            Text(
                text = student.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = listOfNotNull("NISN ${student.nisn}", student.className).joinToString(" - "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
