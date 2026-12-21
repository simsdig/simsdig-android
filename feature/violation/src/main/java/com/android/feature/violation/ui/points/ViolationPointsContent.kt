package com.android.feature.violation.ui.points

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.components.CoreSearchBar
import com.android.core.designsystem.components.CoreSearchBarDefaults
import com.android.core.designsystem.components.paging.LoadMoreEffect
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.R as DsR
import com.android.feature.violation.R
import com.android.feature.violation.domain.model.StudentPoints
import com.android.feature.violation.ui.components.PointBandChip
import com.android.feature.violation.ui.components.PointTotalChip
import com.android.feature.violation.ui.components.ViolationCardShimmer

private const val LOAD_MORE_THRESHOLD = 3

class ViolationPointsActions(
    val onNavigateBack: () -> Unit = {},
    val onSearchChange: (String) -> Unit = {},
    val onClassSelected: (String?) -> Unit = {},
    val onAtLimitToggled: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onLoadMore: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onOpenStudent: (String) -> Unit = {}
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViolationPointsContent(
    uiState: ViolationPointsUiState,
    actions: ViolationPointsActions,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Poin Siswa",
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
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundPaperLight)
            )
        },
        containerColor = BackgroundDefaultLight
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            PointsFilters(uiState = uiState, actions = actions)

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
                    uiState.showsFullScreenError -> PointsMessage(
                        title = "Gagal Memuat Poin Siswa",
                        description = uiState.error.orEmpty(),
                        actionLabel = "Coba lagi",
                        onAction = actions.onRetry
                    )
                    uiState.students.isEmpty() -> PointsMessage(
                        title = "Data Tidak Ditemukan",
                        description = uiState.emptyDescription
                    )
                    else -> StudentList(uiState = uiState, actions = actions)
                }
            }
        }
    }
}

@Composable
private fun PointsFilters(uiState: ViolationPointsUiState, actions: ViolationPointsActions) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CoreSearchBar(
            query = uiState.searchQuery,
            onQueryChange = actions.onSearchChange,
            placeholder = "Cari nama atau NISN (min. 3 huruf)",
            debounceMillis = CoreSearchBarDefaults.DEBOUNCE_MILLIS
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (uiState.showsClassFilter) {
                ClassFilterChip(uiState = uiState, onClassSelected = actions.onClassSelected)
            }
            FilterChip(
                selected = uiState.atLimitOnly,
                onClick = actions.onAtLimitToggled,
                label = { Text(text = "Mencapai Batas Maksimal", fontFamily = CustomFontFamily, fontSize = 13.sp) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = Primary.copy(alpha = 0.12f),
                    selectedLabelColor = Primary
                )
            )
        }
    }
}

@Composable
private fun ClassFilterChip(uiState: ViolationPointsUiState, onClassSelected: (String?) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = uiState.classId != null,
            onClick = { expanded = true },
            label = {
                Text(
                    text = uiState.selectedClassName ?: "Semua Rombel",
                    fontFamily = CustomFontFamily,
                    fontSize = 13.sp,
                    maxLines = 1
                )
            },
            trailingIcon = {
                Icon(
                    painter = painterResource(id = DsR.drawable.ic_arrow_down_24),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            },
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = Primary.copy(alpha = 0.12f),
                selectedLabelColor = Primary
            )
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(text = "Semua Rombel", fontFamily = CustomFontFamily) },
                onClick = {
                    expanded = false
                    onClassSelected(null)
                }
            )
            uiState.classes.forEach { option ->
                DropdownMenuItem(
                    text = { Text(text = option.label, fontFamily = CustomFontFamily) },
                    onClick = {
                        expanded = false
                        onClassSelected(option.id)
                    }
                )
            }
        }
    }
}

@Composable
private fun StudentList(uiState: ViolationPointsUiState, actions: ViolationPointsActions) {
    val listState = rememberLazyListState()
    LoadMoreEffect(
        listState = listState,
        rowCount = uiState.students.size,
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
        items(uiState.students, key = { it.studentId }) { student ->
            StudentPointsCard(student = student, onClick = { actions.onOpenStudent(student.studentId) })
        }
        if (uiState.isLoadingMore) {
            item(key = "loading-more") {
                Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                }
            }
        }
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
    }
}

@Composable
fun StudentPointsCard(student: StudentPoints, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        color = BackgroundPaperLight,
        shadowElevation = 1.dp,
        shape = RoundedCornerShape(20.dp)
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = student.name,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimaryLight,
                    fontFamily = CustomFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = listOf(student.nisn.ifBlank { "-" }, student.className ?: "-").joinToString(" · "),
                    fontSize = 12.sp,
                    color = TextSecondaryLight,
                    fontFamily = CustomFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(8.dp))
                PointBandChip(band = student.band)
            }
            Spacer(Modifier.width(12.dp))
            PointTotalChip(points = student.points, limit = student.limit)
        }
    }
}

@Composable
private fun PointsMessage(
    title: String,
    description: String,
    actionLabel: String? = null,
    onAction: () -> Unit = {}
) {
    Column(
        modifier = Modifier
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
