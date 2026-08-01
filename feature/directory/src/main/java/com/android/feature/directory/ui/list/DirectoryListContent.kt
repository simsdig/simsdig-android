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
import com.android.core.designsystem.components.CoreSearchBar
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.directory.domain.model.DirectoryPerson
import com.android.feature.directory.domain.model.EmploymentStatus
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
    onEmploymentStatusChange: (EmploymentStatus?) -> Unit,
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
                            modifier = Modifier.fillMaxSize(),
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
                            modifier = Modifier.fillMaxSize(),
                        )

                        else -> LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(uiState.people, key = { it.id }) { person ->
                                DirectoryPersonCard(
                                    person = person,
                                    kind = uiState.kind,
                                    onClick = { onPersonClick(person) },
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
