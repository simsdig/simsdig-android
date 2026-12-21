package com.android.feature.violation.ui.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.components.paging.LoadMoreEffect
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.R as DsR
import com.android.feature.violation.R
import com.android.feature.violation.ui.components.ViolationCardShimmer
import com.android.feature.violation.ui.components.ViolationPhotoUrls
import java.time.LocalDate

private const val LOAD_MORE_THRESHOLD = 3

class ViolationListActions(
    val onNavigateBack: () -> Unit = {},
    val onSearchChange: (String) -> Unit = {},
    val onStatusSelected: (ViolationStatusFilter) -> Unit = {},
    val onDateFromChange: (LocalDate?) -> Unit = {},
    val onDateToChange: (LocalDate?) -> Unit = {},
    val onClearDates: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onLoadMore: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onOpenReport: (String) -> Unit = {},
    val onCreate: () -> Unit = {},
    val onOpenPoints: () -> Unit = {}
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViolationListContent(
    uiState: ViolationListUiState,
    photoUrls: ViolationPhotoUrls,
    actions: ViolationListActions,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Pelanggaran",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 18.sp,
                        fontFamily = CustomFontFamily,
                        color = TextPrimaryLight
                    )
                },
                navigationIcon = {
                    IconButton(onClick = actions.onNavigateBack) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_violation_back),
                            contentDescription = "Kembali",
                            tint = TextPrimaryLight
                        )
                    }
                },
                actions = {
                    // Student totals and reductions are `manage:violation` only on Core, so no one else is offered the way in.
                    if (uiState.isManager) {
                        TextButton(onClick = actions.onOpenPoints) {
                            Text(
                                text = "Poin Siswa",
                                fontFamily = CustomFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                color = Primary
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundPaperLight)
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = actions.onCreate,
                containerColor = Primary,
                contentColor = androidx.compose.ui.graphics.Color.White,
                icon = {
                    Icon(
                        painter = painterResource(id = DsR.drawable.ic_add_24),
                        contentDescription = null,
                        modifier = Modifier.size(24.dp)
                    )
                },
                text = { Text(text = "Laporkan", fontFamily = CustomFontFamily, fontWeight = FontWeight.SemiBold) }
            )
        },
        containerColor = BackgroundDefaultLight
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            ViolationStatusTabs(selected = uiState.statusFilter, onSelected = actions.onStatusSelected)

            ViolationSearchAndDates(
                searchQuery = uiState.searchQuery,
                dateFrom = uiState.dateFrom,
                dateTo = uiState.dateTo,
                onSearchChange = actions.onSearchChange,
                onDateFromChange = actions.onDateFromChange,
                onDateToChange = actions.onDateToChange,
                onClearDates = actions.onClearDates
            )

            PullToRefreshBox(
                isRefreshing = uiState.isRefreshing,
                onRefresh = actions.onRefresh,
                modifier = Modifier.fillMaxSize()
            ) {
                when {
                    uiState.isLoading -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(4) { ViolationCardShimmer() }
                    }
                    uiState.showsFullScreenError -> MessageState(
                        title = "Gagal Memuat Laporan",
                        description = uiState.error.orEmpty(),
                        actionLabel = "Coba lagi",
                        onAction = actions.onRetry
                    )
                    uiState.reports.isEmpty() -> MessageState(
                        title = "Belum Ada Laporan",
                        description = uiState.emptyDescription
                    )
                    else -> ReportList(uiState = uiState, photoUrls = photoUrls, actions = actions)
                }
            }
        }
    }
}

@Composable
private fun ReportList(
    uiState: ViolationListUiState,
    photoUrls: ViolationPhotoUrls,
    actions: ViolationListActions
) {
    val listState = rememberLazyListState()
    // Keyed rows keep the old first row in view, so a report filed or refreshed in at the top would sit above the screen.
    LaunchedEffect(uiState.reports.firstOrNull()?.id) {
        if (listState.firstVisibleItemIndex <= 1) listState.scrollToItem(0)
    }
    LoadMoreEffect(
        listState = listState,
        rowCount = uiState.reports.size,
        landed = uiState.pagesLanded,
        hasMore = uiState.hasMore,
        loading = uiState.isBusy,
        threshold = LOAD_MORE_THRESHOLD,
        onLoadMore = actions.onLoadMore
    )
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(uiState.reports, key = { it.id }) { report ->
            ViolationCard(
                report = report,
                photoUrls = photoUrls,
                showsReporter = uiState.isManager,
                onClick = { actions.onOpenReport(report.id) }
            )
        }
        if (uiState.isLoadingMore) {
            item(key = "loading-more") {
                Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                }
            }
        }
        // A scroll asks again after a failure, but a reader who stays still at the bottom needs a button.
        val loadMoreError = uiState.loadMoreError
        if (loadMoreError != null && !uiState.isLoadingMore) {
            item(key = "load-more-error") {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = loadMoreError,
                        fontSize = 12.sp,
                        color = TextSecondaryLight,
                        fontFamily = CustomFontFamily,
                        textAlign = TextAlign.Center
                    )
                    TextButton(onClick = actions.onLoadMore) {
                        Text(text = "Coba lagi", fontFamily = CustomFontFamily)
                    }
                }
            }
        }
        item(key = "fab-clearance") { Spacer(modifier = Modifier.height(80.dp)) }
    }
}

@Composable
private fun MessageState(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: () -> Unit = {}
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            painter = painterResource(id = DsR.drawable.ic_warning_24),
            contentDescription = null,
            tint = TextSecondaryLight.copy(alpha = 0.5f),
            modifier = Modifier.size(80.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = CustomFontFamily,
            color = TextPrimaryLight,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = description,
            fontSize = 14.sp,
            fontFamily = CustomFontFamily,
            color = TextSecondaryLight,
            textAlign = TextAlign.Center,
            lineHeight = 20.sp
        )
        if (actionLabel != null) {
            Spacer(modifier = Modifier.height(8.dp))
            TextButton(onClick = onAction) {
                Text(text = actionLabel, fontFamily = CustomFontFamily)
            }
        }
    }
}
