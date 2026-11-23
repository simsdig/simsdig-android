package com.android.feature.letter.ui.disposition.inbox

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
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
    val onRowClick: (String) -> Unit = {},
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
        containerColor = BackgroundDefaultLight,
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
        containerColor = BackgroundPaperLight,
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
                    items(tab.rows, key = { it.letterId }) { row ->
                        InboxRowCard(row, showHolder = uiState.showsHolder, onClick = { actions.onRowClick(row.letterId) })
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
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        color = BackgroundPaperLight,
        shape = RoundedCornerShape(Dimens.CARD_CORNER_RADIUS),
        shadowElevation = 1.dp,
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = row.subject,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                row.chip?.let { DispositionChip(it) }
            }
            Meta(row.sender)
            row.letterNumber?.let { Meta("No. $it") }
            row.received?.let { Meta(it) }
            row.nature?.let { Meta("Sifat: $it") }
            row.instruction?.let { Meta(it, emphasized = true) }
            row.deadline?.let { Meta(it) }
            if (showHolder) row.holder?.let { Meta("Dipegang oleh $it") }
        }
    }
}

@Composable
private fun Meta(text: String, emphasized: Boolean = false) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = if (emphasized) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = if (emphasized) FontWeight.SemiBold else FontWeight.Normal,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}
