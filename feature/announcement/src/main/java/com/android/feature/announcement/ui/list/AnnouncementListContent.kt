package com.android.feature.announcement.ui.list

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.components.CoreSearchBar
import com.android.core.designsystem.components.LoadErrorState
import com.android.core.designsystem.components.LoadingAnimation
import com.android.core.designsystem.components.paging.LoadMoreEffect
import com.android.core.designsystem.theme.*
import com.android.feature.announcement.R
import com.android.feature.announcement.ui.components.AnnouncementCard
import com.android.feature.announcement.ui.components.PinnedAnnouncementCard
import com.android.feature.announcement.ui.components.SectionHeader

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnnouncementListContent(
    uiState: AnnouncementListUiState,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onSelect: (String) -> Unit,
    onSearchChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()

    val feed = uiState.feedAnnouncements
    val pinned = uiState.pinned

    LoadMoreEffect(
        listState = listState,
        rowCount = uiState.listRowCount,
        landed = uiState.pagesLanded,
        hasMore = !uiState.isEndReached,
        loading = uiState.isBusy,
        threshold = LOAD_MORE_THRESHOLD,
        onLoadMore = onLoadMore,
    )

    // Saved with the list's own position, so coming back from a detail or rotating does not count as a new
    // first page and throw the reader back to the top.
    var firstPageLoadsShown by rememberSaveable { mutableIntStateOf(uiState.firstPageLoads) }
    LaunchedEffect(uiState.firstPageLoads) {
        if (uiState.firstPageLoads > firstPageLoadsShown) listState.scrollToItem(0)
        firstPageLoadsShown = uiState.firstPageLoads
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Pengumuman",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 18.sp,
                        fontFamily = CustomFontFamily,
                        color = TextPrimaryLight
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BackgroundPaperLight
                )
            )
        },
        containerColor = BackgroundDefaultLight,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            CoreSearchBar(
                query = uiState.searchQuery,
                onQueryChange = onSearchChange,
                placeholder = "Cari pengumuman...",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )

            PullToRefreshBox(
                isRefreshing = uiState.isRefreshing,
                onRefresh = { onRefresh() },
                modifier = Modifier.fillMaxSize()
            ) {
                when {
                    uiState.isLoading && uiState.announcements.isEmpty() -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            LoadingAnimation(modifier = Modifier.size(100.dp))
                        }
                    }

                    uiState.loadError != null -> LoadErrorState(
                        message = uiState.loadError.orEmpty(),
                        onRetry = onRefresh,
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                    )

                    pinned.isEmpty() && feed.isEmpty() -> {
                        // LazyColumn, not Box: PullToRefreshBox needs a scrollable child to capture the pull.
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            item(key = "empty-state") {
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp),
                                    shape = RoundedCornerShape(20.dp),
                                    colors = CardDefaults.cardColors(containerColor = BackgroundPaperLight),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 32.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_megaphone),
                                            contentDescription = null,
                                            modifier = Modifier.size(36.dp),
                                            tint = TextSecondaryLight
                                        )
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(
                                            text = if (uiState.isFiltering) "Pengumuman tidak ditemukan" else "Belum ada Pengumuman",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = TextSecondaryLight,
                                            fontFamily = CustomFontFamily
                                        )
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            if (pinned.isNotEmpty()) {
                                item(key = "pinned-header") {
                                    SectionHeader(title = "Disematkan")
                                }
                                item(key = "pinned-row") {
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        items(pinned, key = { "pinned-${it.id}" }) { announcement ->
                                            PinnedAnnouncementCard(
                                                announcement = announcement,
                                                onClick = { onSelect(announcement.slug) }
                                            )
                                        }
                                    }
                                }
                                if (feed.isNotEmpty()) {
                                    item(key = "feed-header") {
                                        SectionHeader(title = "Terbaru")
                                    }
                                }
                            }

                            items(feed, key = { it.id }) { announcement ->
                                AnnouncementCard(
                                    announcement = announcement,
                                    onClick = { onSelect(announcement.slug) }
                                )
                            }

                            if (uiState.isLoadingMore) {
                                item(key = "loading-more") {
                                    Box(
                                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                                    }
                                }
                            }

                            // A scroll asks again after a failure, but a reader who stays still at the bottom needs a
                            // button.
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
                                            fontFamily = CustomFontFamily
                                        )
                                        TextButton(onClick = onLoadMore) {
                                            Text(text = "Coba lagi", fontFamily = CustomFontFamily)
                                        }
                                    }
                                }
                            }

                            if (uiState.isEndReached && feed.isNotEmpty() && !uiState.isFiltering) {
                                item(key = "end-of-list") {
                                    Box(
                                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "Semua pengumuman telah dimuat",
                                            fontSize = 12.sp,
                                            color = TextSecondaryLight,
                                            fontFamily = CustomFontFamily
                                        )
                                    }
                                }
                            }

                            item(key = "bottom-spacer") {
                                Spacer(modifier = Modifier.height(80.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

private const val LOAD_MORE_THRESHOLD = 3
