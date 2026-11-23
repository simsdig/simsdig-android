package com.android.feature.letter.ui.disposition.inbox

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.theme.LocalAppColors
import com.android.feature.letter.ui.components.LetterCardShimmer
import com.android.feature.letter.ui.disposition.components.DispositionChip
import com.android.feature.letter.ui.disposition.components.DispositionEmptyState
import com.android.feature.letter.ui.disposition.components.DispositionErrorState
import com.android.feature.letter.ui.disposition.components.DispositionTopBar

class DispositionInboxActions(
    val onBack: () -> Unit = {},
    val onTabSelected: (InboxTab) -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onLoadMore: () -> Unit = {},
    val onOverdueChange: (Boolean) -> Unit = {},
    val onRowClick: (InboxTarget) -> Unit = {},
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DispositionInboxContent(
    uiState: DispositionInboxUiState,
    actions: DispositionInboxActions,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        topBar = { DispositionTopBar(title = "Disposisi", onBack = actions.onBack) },
        containerColor = LocalAppColors.current.bodySolid,
        modifier = modifier,
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            when {
                uiState.isLoadingRoles -> ShimmerList()
                uiState.rolesError != null -> DispositionErrorState(uiState.rolesError, actions.onRetry)
                else -> {
                    InboxTabs(uiState, actions)
                    if (uiState.showsOverdueFilter) {
                        FilterChip(
                            selected = uiState.onlyOverdue,
                            onClick = { actions.onOverdueChange(!uiState.onlyOverdue) },
                            label = { Text("Hanya yang terlambat") },
                            modifier = Modifier.padding(horizontal = Dimens.CONTENT_HORIZONTAL_PADDING, vertical = 4.dp),
                        )
                    }
                    InboxList(uiState, actions)
                }
            }
        }
    }
}

@Composable
private fun InboxTabs(uiState: DispositionInboxUiState, actions: DispositionInboxActions) {
    val tabs = uiState.tabs
    ScrollableTabRow(
        selectedTabIndex = tabs.indexOf(uiState.selected).coerceAtLeast(0),
        edgePadding = 12.dp,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        tabs.forEach { tab ->
            Tab(
                selected = tab == uiState.selected,
                onClick = { actions.onTabSelected(tab) },
                text = { Text(tab.label, fontWeight = FontWeight.SemiBold) },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InboxList(uiState: DispositionInboxUiState, actions: DispositionInboxActions) {
    val tab = uiState.current
    PullToRefreshBox(
        isRefreshing = tab.isRefreshing,
        onRefresh = actions.onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        when {
            tab.isLoading || (!tab.loaded && tab.error == null) -> ShimmerList()
            tab.error != null && tab.rows.isEmpty() ->
                DispositionErrorState(tab.error, actions.onRetry, Modifier.verticalScroll(rememberScrollState()))
            tab.rows.isEmpty() -> {
                val (title, message) = emptyTextFor(uiState)
                DispositionEmptyState(title, message, Modifier.verticalScroll(rememberScrollState()))
            }
            else -> {
                val listState = rememberLazyListState()
                val loadMore by rememberUpdatedState(actions.onLoadMore)
                LaunchedEffect(listState, tab.rows.size) {
                    snapshotFlow {
                        val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
                        last >= listState.layoutInfo.totalItemsCount - 3
                    }.collect { nearEnd -> if (nearEnd) loadMore() }
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = Dimens.CONTENT_HORIZONTAL_PADDING, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(tab.rows, key = { it.target.toString() }) { row ->
                        InboxRowCard(row, showHolder = uiState.showsHolder, onClick = { actions.onRowClick(row.target) })
                    }
                    if (tab.isLoadingMore) {
                        item(key = "loading-more") {
                            Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.Center) {
                                CircularProgressIndicator(Modifier.padding(4.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun emptyTextFor(uiState: DispositionInboxUiState): Pair<String, String> = when (uiState.selected) {
    InboxTab.HELD -> "Tidak Ada Disposisi" to "Belum ada disposisi yang perlu Anda tindak lanjuti."
    InboxTab.INVOLVED -> "Belum Ada Riwayat" to "Disposisi yang pernah Anda tangani akan muncul di sini."
    InboxTab.PENDING -> "Tidak Ada Surat" to "Semua surat masuk sudah didisposisi."
    InboxTab.REVIEW -> "Tidak Ada Draf" to "Tidak ada draf yang menunggu pemeriksaan"
    InboxTab.APPROVAL -> "Tidak Ada Draf" to "Tidak ada draf yang menunggu persetujuan"
    InboxTab.REQUESTS -> "Tidak Ada Pengajuan" to "Tidak ada pengajuan yang menunggu persetujuan Anda"
    InboxTab.MONITOR ->
        if (uiState.onlyOverdue) "Tidak Ada yang Terlambat" to "Tidak ada disposisi yang melewati batas waktu."
        else "Tidak Ada Disposisi" to "Belum ada disposisi untuk dipantau."
}

@Composable
private fun ShimmerList() {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = Dimens.CONTENT_HORIZONTAL_PADDING, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(5) { LetterCardShimmer() }
    }
}

@Composable
private fun InboxRowCard(row: InboxRow, showHolder: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(Dimens.CARD_CORNER_RADIUS),
        shadowElevation = 1.dp,
    ) {
        when (row.style) {
            InboxRowStyle.OUTGOING -> OutgoingRowContent(row)
            InboxRowStyle.REQUEST -> RequestRowContent(row)
            InboxRowStyle.DISPOSITION -> DispositionRowContent(row, showHolder)
        }
    }
}

@Composable
private fun DispositionRowContent(row: InboxRow, showHolder: Boolean) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RowTitle(row.subject, Modifier.weight(1f))
            row.chip?.let { DispositionChip(it) }
        }
        Meta(row.sender)
        row.letterNumber?.let { Meta("No. $it") }
        row.details.forEach { Meta(it) }
        row.received?.let { Meta(it) }
        row.nature?.let { Meta("Sifat: $it") }
        row.instruction?.let { Meta(it, emphasized = true) }
        row.deadline?.let { Meta(it) }
        if (showHolder) row.holder?.let { Meta("Dipegang oleh $it") }
    }
}

@Composable
private fun OutgoingRowContent(row: InboxRow) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // The status sits on its own line with the date, so a long subject keeps the card's full width.
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.chip?.let { DispositionChip(it) }
            Spacer(Modifier.weight(1f))
            row.dateLabel?.let {
                Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
        RowTitle(row.subject, Modifier.fillMaxWidth())
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            row.typeName?.let { IconMeta(Icons.Rounded.Description, it, Modifier.weight(1f, fill = false)) }
            row.author?.let {
                if (row.typeName != null) Meta("·")
                IconMeta(Icons.Rounded.Person, it, Modifier.weight(1f, fill = false))
            }
        }
        row.recipient?.let { Meta("Kepada $it", Modifier.fillMaxWidth()) }
    }
}

@Composable
private fun RequestRowContent(row: InboxRow) {
    Row(
        modifier = Modifier.padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier.size(40.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = row.sender.trim().take(1).uppercase().ifEmpty { "?" },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = row.sender,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                row.dateLabel?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
            row.typeName?.let { Meta(it, emphasized = true) }
            Text(
                text = row.subject,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RowTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

@Composable
private fun IconMeta(icon: ImageVector, text: String, modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
        Meta(text, Modifier.weight(1f, fill = false))
    }
}

@Composable
private fun Meta(text: String, modifier: Modifier = Modifier, emphasized: Boolean = false) {
    Text(
        modifier = modifier,
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = if (emphasized) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = if (emphasized) FontWeight.SemiBold else FontWeight.Normal,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}
