package com.android.feature.letter.ui.disposition.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.components.CoreSearchBar
import com.android.core.designsystem.components.Dimens
import com.android.feature.letter.domain.model.disposition.DispositionRecipient
import com.android.feature.letter.domain.model.disposition.Person
import com.android.feature.letter.domain.model.disposition.PositionOption

private const val SEARCH_DEBOUNCE_MS = 350L

/** Picks exactly one recipient: a position, kept whole, or a person found by search. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecipientPickerSheet(
    state: RecipientPickerState,
    onQueryChange: (String) -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    onSelect: (SelectedRecipient) -> Unit,
) {
    if (!state.visible) return
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        PickerBody(
            title = "Pilih Penerima",
            state = state,
            onQueryChange = onQueryChange,
            onRetry = onRetry,
            showPositions = true,
            footer = null,
        ) {
            if (state.positions.isNotEmpty()) {
                item(key = "positions-header") { SectionLabel("Jabatan") }
                items(state.positions, key = { "pos-${it.id}" }) { position ->
                    PositionRow(position) {
                        val holder = position.holder ?: return@PositionRow
                        onSelect(
                            SelectedRecipient(
                                recipient = DispositionRecipient.Position(position.id),
                                label = "${position.name} (${holder.name})",
                            ),
                        )
                    }
                }
            }
            if (state.people.isNotEmpty()) {
                item(key = "people-header") { SectionLabel("Orang") }
                items(state.people, key = { "person-${it.id}" }) { person ->
                    PickerRow(title = person.name, subtitle = null, enabled = true) {
                        onSelect(SelectedRecipient(DispositionRecipient.Person(person.id), person.name))
                    }
                }
            }
        }
    }
}

/** Picks several people, for the assignees of a close; positions are not offered. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeoplePickerSheet(
    state: RecipientPickerState,
    selected: List<Person>,
    limit: Int,
    onQueryChange: (String) -> Unit,
    onRetry: () -> Unit,
    onToggle: (Person) -> Unit,
    onDismiss: () -> Unit,
) {
    if (!state.visible) return
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        PickerBody(
            title = "Pilih Petugas",
            state = state,
            onQueryChange = onQueryChange,
            onRetry = onRetry,
            showPositions = false,
            footer = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Dimens.CONTENT_HORIZONTAL_PADDING, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${selected.size} dari $limit dipilih",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onDismiss) { Text("Selesai") }
                }
            },
        ) {
            // A person already chosen stays visible even when the next search no longer returns them.
            val shown = (selected + state.people).distinctBy { it.id }
            items(shown, key = { "assignee-${it.id}" }) { person ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggle(person) }
                        .padding(horizontal = Dimens.CONTENT_HORIZONTAL_PADDING, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = person in selected, onCheckedChange = { onToggle(person) })
                    Text(text = person.name, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun PickerBody(
    title: String,
    state: RecipientPickerState,
    onQueryChange: (String) -> Unit,
    onRetry: () -> Unit,
    showPositions: Boolean,
    footer: (@Composable () -> Unit)?,
    list: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) {
    Column(modifier = Modifier.navigationBarsPadding()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = Dimens.CONTENT_HORIZONTAL_PADDING),
        )
        CoreSearchBar(
            query = state.query,
            onQueryChange = onQueryChange,
            placeholder = if (showPositions) "Cari jabatan atau nama" else "Cari nama petugas",
            debounceMillis = SEARCH_DEBOUNCE_MS,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.CONTENT_HORIZONTAL_PADDING, vertical = 12.dp),
        )
        if (!state.searchesPeople) {
            Text(
                text = "Ketik minimal $PEOPLE_SEARCH_MIN_CHARS huruf untuk mencari orang.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Dimens.CONTENT_HORIZONTAL_PADDING, vertical = 4.dp),
            )
        }
        if (state.isLoading) {
            CircularProgressIndicator(
                modifier = Modifier
                    .padding(16.dp)
                    .align(Alignment.CenterHorizontally),
            )
        }
        state.error?.let {
            Column(Modifier.padding(Dimens.CONTENT_HORIZONTAL_PADDING)) {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                OutlinedButton(onClick = onRetry, modifier = Modifier.padding(top = 8.dp)) { Text("Coba Lagi") }
            }
        }
        val nothingFound = !state.isLoading && state.error == null && state.people.isEmpty() &&
            (!showPositions || state.positions.isEmpty()) && (state.searchesPeople || showPositions)
        if (nothingFound) {
            Text(
                text = "Tidak ada hasil.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(Dimens.CONTENT_HORIZONTAL_PADDING),
            )
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp),
            content = list,
        )
        footer?.invoke()
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(horizontal = Dimens.CONTENT_HORIZONTAL_PADDING, vertical = 8.dp),
    )
}

@Composable
private fun PositionRow(position: PositionOption, onClick: () -> Unit) {
    PickerRow(
        title = position.name,
        subtitle = position.holder?.name ?: "Kosong",
        enabled = !position.isVacant,
        onClick = onClick,
    )
}

@Composable
private fun PickerRow(title: String, subtitle: String?, enabled: Boolean, onClick: () -> Unit) {
    val alpha = if (enabled) 1f else 0.5f
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = Dimens.CONTENT_HORIZONTAL_PADDING, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha),
        )
        subtitle?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha),
            )
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
}
