package com.android.feature.announcement.ui.list

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.adaptive.AdaptivePreviews
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.components.CoreSearchBar
import com.android.core.designsystem.components.LoadingAnimation
import com.android.core.designsystem.theme.*
import com.android.feature.announcement.R
import com.android.feature.announcement.domain.model.Announcement
import com.android.feature.announcement.domain.model.PostCategory
import com.android.feature.announcement.domain.model.PostTag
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

    val shouldLoadMore = remember {
        derivedStateOf {
            val totalItemsCount = listState.layoutInfo.totalItemsCount
            val lastVisibleItemIndex = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastVisibleItemIndex >= totalItemsCount - 2
        }
    }

    LaunchedEffect(shouldLoadMore.value) {
        if (shouldLoadMore.value && !uiState.isLoading && !uiState.isEndReached) {
            onLoadMore()
        }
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

                    pinned.isEmpty() && feed.isEmpty() -> {
                        // Rendered as a LazyColumn (not a plain Box) so the empty/error state stays
                        // scrollable — that's what lets PullToRefreshBox capture the pull gesture and
                        // allows a refresh even when there's nothing loaded yet.
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            item(key = "empty-state") {
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                        // Cap before the card chrome, so the rounded surface hugs
                                        // the column on a tablet instead of the full-width strip.
                                        .contentWidth(),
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
                                    SectionHeader(
                                        title = "Disematkan",
                                        modifier = Modifier.contentWidth()
                                    )
                                }
                                item(key = "pinned-row") {
                                    // Capped like the cards below rather than left full-bleed: a
                                    // carousel starting at the screen edge under a centred column
                                    // reads as a different screen.
                                    LazyRow(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .contentWidth(),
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
                                        SectionHeader(
                                            title = "Terbaru",
                                            modifier = Modifier.contentWidth()
                                        )
                                    }
                                }
                            }

                            items(feed, key = { it.id }) { announcement ->
                                AnnouncementCard(
                                    announcement = announcement,
                                    onClick = { onSelect(announcement.slug) },
                                    modifier = Modifier.contentWidth()
                                )
                            }

                            if (uiState.isLoading && uiState.announcements.isNotEmpty()) {
                                item(key = "loading-more") {
                                    Box(
                                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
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

// === Previews ===

/**
 * The feed at all three window widths (see [AdaptivePreviews]). The compact frame must look exactly
 * as the screen does today; on the two tablet frames the pinned carousel, the section headers and
 * the cards share one centred column instead of stretching edge to edge.
 */
@AdaptivePreviews
@Composable
private fun AnnouncementListContentPreview() {
    CoreAppTheme(darkTheme = false) {
        AnnouncementListContent(
            uiState = AnnouncementListUiState(
                announcements = previewAnnouncements,
                isEndReached = true
            ),
            onRefresh = {},
            onLoadMore = {},
            onSelect = {},
            onSearchChange = {}
        )
    }
}

private val previewAnnouncements = listOf(
    Announcement(
        id = "1",
        slug = "libur-semester",
        title = "Jadwal libur akhir semester ganjil",
        excerpt = "Kegiatan belajar mengajar diliburkan mulai 20 Desember sampai 4 Januari.",
        coverImageUrl = null,
        pinned = true,
        publishedAt = "2026-08-01T02:00:00.000Z",
        category = PostCategory(id = "c1", slug = "akademik", name = "Akademik"),
        tags = listOf(PostTag(id = "t1", slug = "libur", name = "Libur"))
    ),
    Announcement(
        id = "2",
        slug = "seleksi-osn",
        title = "Pendaftaran seleksi OSN tingkat kota dibuka",
        excerpt = "Pendaftaran dibuka sampai 15 September melalui wali kelas masing-masing.",
        coverImageUrl = null,
        pinned = false,
        publishedAt = "2026-08-20T02:00:00.000Z",
        category = PostCategory(id = "c2", slug = "prestasi", name = "Prestasi"),
        tags = listOf(
            PostTag(id = "t2", slug = "osn", name = "OSN"),
            PostTag(id = "t3", slug = "lomba", name = "Lomba")
        )
    ),
    Announcement(
        id = "3",
        slug = "rapat-komite",
        title = "Rapat komite sekolah semester ganjil",
        excerpt = "Orang tua/wali murid diharapkan hadir pada pukul 09.00 di aula sekolah.",
        coverImageUrl = null,
        pinned = false,
        publishedAt = "2026-08-25T02:00:00.000Z",
        category = null,
        tags = emptyList()
    )
)
