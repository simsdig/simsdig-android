package com.android.feature.directory.ui.list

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.PersonSearch
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.adaptive.AdaptivePreviews
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.components.CoreSearchBar
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.directory.domain.model.DirectoryKind
import com.android.feature.directory.domain.model.DirectoryPerson
import com.android.core.common.user.editor.ProfileOption
import com.android.feature.directory.domain.model.Gender
import com.android.feature.directory.ui.components.DirectoryEmptyState
import com.android.feature.directory.ui.components.DirectoryErrorState
import com.android.feature.directory.ui.components.DirectoryFilterRow
import com.android.feature.directory.ui.components.DirectoryPersonCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DirectoryListContent(
    uiState: DirectoryListUiState,
    onQueryChange: (String) -> Unit,
    onGenderChange: (Gender?) -> Unit,
    onEmploymentStatusChange: (ProfileOption?) -> Unit,
    onPersonClick: (DirectoryPerson) -> Unit,
    onLoadMore: () -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()

    // Ask for the next page a few rows before the end, so the append lands before the user
    // actually reaches the bottom and the list never visibly stalls.
    val shouldLoadMore by remember(uiState.people.size, uiState.hasMore) {
        derivedStateOf<Boolean> {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index
            lastVisible != null &&
                uiState.hasMore &&
                lastVisible >= uiState.people.size - DirectoryListViewModel.PREFETCH_DISTANCE
        }
    }
    LaunchedEffect(listState, uiState.hasMore) {
        snapshotFlow { shouldLoadMore }.collect { if (it) onLoadMore() }
    }

    Scaffold(
        modifier = modifier,
        containerColor = BackgroundDefaultLight,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = uiState.kind.title,
                        fontFamily = CustomFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 18.sp,
                        color = TextPrimaryLight,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali",
                            tint = TextPrimaryLight,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundPaperLight),
            )
        },
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            Column(modifier = Modifier.fillMaxSize()) {
                // The pill, the filter chips and the count are capped as one block, not three.
                // CoreSearchBar carries its own cap, so capping each separately would centre the
                // pill on its own axis and leave the chips beside it starting somewhere else.
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .contentWidth(),
                ) {
                    CoreSearchBar(
                        query = uiState.query,
                        onQueryChange = onQueryChange,
                        placeholder = uiState.kind.searchPlaceholder,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    )

                    DirectoryFilterRow(
                        kind = uiState.kind,
                        selectedGender = uiState.selectedGender,
                        selectedEmploymentStatus = uiState.selectedEmploymentStatus,
                        onGenderChange = onGenderChange,
                        onEmploymentStatusChange = onEmploymentStatusChange,
                    )

                    if (uiState.people.isNotEmpty()) {
                        Text(
                            text = "Menampilkan ${uiState.people.size} dari ${uiState.total} ${uiState.kind.title.lowercase()}",
                            fontFamily = CustomFontFamily,
                            fontSize = 12.sp,
                            color = TextSecondaryLight,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                        )
                    }
                }

                PullToRefreshBox(
                    isRefreshing = uiState.refreshing,
                    onRefresh = onRefresh,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    when {
                        uiState.loading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = Primary)
                        }

                        uiState.showError -> DirectoryErrorState(
                            message = uiState.error ?: "Terjadi kesalahan",
                            onRetry = onRetry,
                            modifier = Modifier
                                .fillMaxSize()
                                .contentWidth(),
                        )

                        uiState.isEmpty -> DirectoryEmptyState(
                            icon = Icons.Outlined.PersonSearch,
                            title = "Data tidak ditemukan",
                            message = when {
                                uiState.query.isNotBlank() ->
                                    "Tidak ada ${uiState.kind.title.lowercase()} yang cocok dengan pencarianmu."

                                uiState.hasActiveFilter ->
                                    "Tidak ada ${uiState.kind.title.lowercase()} yang cocok dengan filter ini."

                                else -> "Belum ada data ${uiState.kind.title.lowercase()} untuk ditampilkan."
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .contentWidth(),
                        )

                        else -> LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(uiState.people, key = { it.id }) { person ->
                                // One capped column rather than a grid: a second column would put
                                // more than PAGE_SIZE - PREFETCH_DISTANCE rows on screen at first
                                // paint on a tablet, which is where the known loadMore guard bug
                                // bites (see the PR). Capping keeps the visible row count in the
                                // same range as a phone.
                                DirectoryPersonCard(
                                    person = person,
                                    kind = uiState.kind,
                                    onClick = { onPersonClick(person) },
                                    modifier = Modifier.contentWidth(),
                                )
                            }
                            if (uiState.loadingMore) {
                                item {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 12.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        CircularProgressIndicator(
                                            color = Primary,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                }
                            }
                            item { Spacer(modifier = Modifier.height(80.dp)) }
                        }
                    }
                }
            }
        }
    }
}

// === Previews ===

/**
 * The siswa list at all three window widths (see [AdaptivePreviews]). The compact frame must look
 * exactly as the screen does today; on the two tablet frames the search pill, the filter chips, the
 * count and the rows all line up in one centred column.
 */
@AdaptivePreviews
@Composable
private fun DirectoryListContentPreview() {
    CoreAppTheme(darkTheme = false) {
        DirectoryListContent(
            uiState = DirectoryListUiState(
                kind = DirectoryKind.STUDENT,
                people = previewPeople,
                total = previewPeople.size,
            ),
            onQueryChange = {},
            onGenderChange = {},
            onEmploymentStatusChange = {},
            onPersonClick = {},
            onLoadMore = {},
            onRefresh = {},
            onRetry = {},
            onBack = {},
        )
    }
}

private val previewPeople = listOf(
    previewPerson(id = "1", name = "Nadia Ayu Pratiwi", className = "XII IPA 2", nisn = "0051234567"),
    previewPerson(id = "2", name = "Bagas Hendra Wicaksono", className = "XII IPA 2", nisn = "0051234568"),
    previewPerson(id = "3", name = "Salma Nur Aisyah", className = "XI IPS 1", nisn = "0061234569"),
    previewPerson(id = "4", name = "Rafi Dwi Kurniawan", className = null, nisn = null),
)

private fun previewPerson(
    id: String,
    name: String,
    className: String?,
    nisn: String?,
) = DirectoryPerson(
    id = id,
    userId = "usr-$id",
    name = name,
    imageUrl = null,
    email = null,
    gender = null,
    classId = null,
    className = className,
    nisn = nisn,
    nipd = null,
    nik = null,
    nip = null,
    birthPlace = null,
    birthDate = null,
    employmentStatus = null,
)
