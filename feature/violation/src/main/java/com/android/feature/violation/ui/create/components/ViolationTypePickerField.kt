package com.android.feature.violation.ui.create.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.R as DsR
import com.android.core.designsystem.components.CoreSearchBar
import com.android.core.designsystem.components.CoreSearchBarDefaults
import com.android.core.designsystem.components.Dimens
import com.android.feature.violation.domain.model.ViolationType

@Composable
fun ViolationTypePickerField(
    label: String,
    types: List<ViolationType>,
    selectedTypeId: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    errorMessage: String? = null
) {
    var showSheet by remember { mutableStateOf(false) }
    val selected = types.firstOrNull { it.id == selectedTypeId }
    val borderColor = if (errorMessage != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline

    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier
                .padding(top = 6.dp)
                .fillMaxWidth()
                .border(BorderStroke(1.dp, borderColor), RoundedCornerShape(Dimens.INPUT_CORNER_RADIUS))
                .clickable { showSheet = true }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = selected?.let(::typeLabel) ?: "Pilih jenis pelanggaran",
                style = MaterialTheme.typography.bodyLarge,
                color = if (selected != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Icon(
                painter = painterResource(DsR.drawable.ic_arrow_down_24),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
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
        ViolationTypePickerSheet(
            types = types,
            selectedTypeId = selectedTypeId,
            onSelect = { id ->
                onSelect(id)
                showSheet = false
            },
            onDismiss = { showSheet = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ViolationTypePickerSheet(
    types: List<ViolationType>,
    selectedTypeId: String?,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val shown = remember(types, query) { filterViolationTypes(types, query) }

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
            Text(
                text = "Pilih Jenis Pelanggaran",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            CoreSearchBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = "Cari kode atau nama pelanggaran",
                // With no debounce a late query echo resets the field and drops letters typed quickly.
                debounceMillis = CoreSearchBarDefaults.DEBOUNCE_MILLIS
            )
            Box(modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp, max = 480.dp)) {
                if (shown.isEmpty()) {
                    Text(
                        text = "Jenis pelanggaran tidak ditemukan",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.Center)
                    )
                } else {
                    LazyColumn {
                        items(shown, key = { it.id }) { type ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelect(type.id) }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(selected = type.id == selectedTypeId, onClick = null)
                                Text(
                                    text = typeLabel(type),
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.padding(start = 12.dp)
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }
    }
}

private fun typeLabel(type: ViolationType) = "${type.name} (${type.points} poin)"

/** Types arrive whole (at most 1000), so the search runs on the phone instead of asking Core per keystroke. */
internal fun filterViolationTypes(types: List<ViolationType>, query: String): List<ViolationType> {
    val words = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return types
    return types.filter { type ->
        val name = type.name.lowercase()
        words.all { it in name }
    }
}
