package com.android.feature.letter.ui.list

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.feature.letter.R
import com.android.feature.letter.domain.model.LetterType
import com.android.feature.letter.ui.components.CreateLetterFAB
import com.android.feature.letter.ui.components.EmptyLetterState
import com.android.feature.letter.ui.components.LetterCard
import com.android.feature.letter.ui.components.LetterCardShimmer
import com.android.feature.letter.ui.components.LetterItemData
import com.android.feature.letter.ui.components.LetterStatus
import com.android.core.designsystem.adaptive.AdaptivePreviews
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.components.CoreSearchBar
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LetterListContent(
    uiState: LetterListUiState,
    onSearchQueryChange: (String) -> Unit,
    onSelectFilter: (String) -> Unit,
    onToggleFilterMenu: (Boolean) -> Unit,
    onRefresh: () -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateToCreate: () -> Unit,
    onNavigateToDetail: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Daftar Surat",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 18.sp,
                        fontFamily = CustomFontFamily,
                        color = TextPrimaryLight
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_back),
                            contentDescription = "Kembali",
                            tint = TextPrimaryLight
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BackgroundPaperLight
                )
            )
        },
        floatingActionButton = {
            if (uiState.canCreateLetter) {
                CreateLetterFAB(
                    onClick = onNavigateToCreate
                )
            }
        },
        containerColor = BackgroundDefaultLight
    ) { innerPadding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // The whole filter bar is bounded, not just the pill inside it: CoreSearchBar carries
            // its own cap, and on a tablet that alone would leave the filter button stranded at the
            // far right of the window with the pill centred hundreds of dp away from it.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .contentWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CoreSearchBar(
                    query = uiState.searchQuery,
                    onQueryChange = onSearchQueryChange,
                    placeholder = "Cari surat",
                    modifier = Modifier.weight(1f)
                )

                val filterActive = uiState.selectedFilter != "Semua"

                Box {
                    IconButton(
                        onClick = { onToggleFilterMenu(true) },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(if (filterActive) Primary.copy(alpha = 0.12f) else BackgroundPaperLight)
                            .border(1.dp, if (filterActive) Primary else DividerLight, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FilterList,
                            contentDescription = "Filter",
                            tint = if (filterActive) Primary else TextSecondaryLight,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = uiState.isFilterMenuExpanded,
                        onDismissRequest = { onToggleFilterMenu(false) },
                        shape = RoundedCornerShape(16.dp),
                        containerColor = BackgroundPaperLight
                    ) {
                        uiState.filterOptions.forEach { option ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = option,
                                        fontSize = 14.sp,
                                        fontFamily = CustomFontFamily,
                                        fontWeight = if (option == uiState.selectedFilter) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (option == uiState.selectedFilter) Primary else TextPrimaryLight
                                    )
                                },
                                onClick = {
                                    onSelectFilter(option)
                                },
                                trailingIcon = {
                                    if (option == uiState.selectedFilter) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_check_24),
                                            contentDescription = null,
                                            tint = Primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            )
                        }
                    }
                }
            }

            PullToRefreshBox(
                isRefreshing = uiState.isRefreshing,
                onRefresh = onRefresh,
                modifier = Modifier
                    .fillMaxSize()
            ) {
                if (uiState.isLoading) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            horizontal = 20.dp,
                            vertical = 8.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(5) {
                            LetterCardShimmer(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .contentWidth()
                            )
                        }
                    }
                } else if (uiState.filteredLetters.isEmpty()) {
                    EmptyLetterState(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                            .verticalScroll(rememberScrollState())
                            .contentWidth()
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            horizontal = 20.dp,
                            vertical = 8.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // The cap goes on each row, not on the list, so the list keeps scrolling
                        // edge to edge while the rows themselves stay a readable width.
                        // fillMaxWidth first: contentWidth centres its child at the width the child
                        // measured, so a row that did not fill would end up floating mid-window.
                        items(uiState.filteredLetters, key = { it.id }) { letter ->
                            LetterCard(
                                letter = letter,
                                onClick = {
                                    onNavigateToDetail(letter.id)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .contentWidth()
                            )
                        }

                        item {
                            Spacer(modifier = Modifier.height(80.dp))
                        }
                    }
                }
            }
        }
    }
}

private val previewLetters = listOf(
    LetterItemData(
        id = "1",
        title = "Izin Sakit 2 Hari",
        description = "Demam dan perlu istirahat",
        createdAt = 0L,
        formattedDate = "12 Agu 2026",
        status = LetterStatus.PROCESS,
        letterType = LetterType.DISPENSATION,
        reviewerName = "Bu Rina"
    ),
    LetterItemData(
        id = "2",
        title = "Surat Tugas Lomba Robotik Tingkat Provinsi",
        description = "Pendampingan tim",
        createdAt = 0L,
        formattedDate = "10 Agu 2026",
        status = LetterStatus.APPROVED,
        letterType = LetterType.DUTY_ASSIGNMENT,
        reviewerName = "Pak Hendra"
    ),
    LetterItemData(
        id = "3",
        title = "Izin Keluar Sekolah",
        description = "Kontrol ke dokter",
        createdAt = 0L,
        formattedDate = "8 Agu 2026",
        status = LetterStatus.REVISION,
        letterType = LetterType.EXIT_PERMIT,
        reviewerName = null
    )
)

@AdaptivePreviews
@Composable
private fun LetterListContentPreview() {
    CoreAppTheme(darkTheme = false) {
        LetterListContent(
            uiState = LetterListUiState(
                letters = previewLetters,
                filteredLetters = previewLetters,
                canCreateLetter = true
            ),
            onSearchQueryChange = {},
            onSelectFilter = {},
            onToggleFilterMenu = {},
            onRefresh = {},
            onNavigateBack = {},
            onNavigateToCreate = {},
            onNavigateToDetail = {}
        )
    }
}

@AdaptivePreviews
@Composable
private fun LetterListContentEmptyPreview() {
    CoreAppTheme(darkTheme = false) {
        LetterListContent(
            uiState = LetterListUiState(canCreateLetter = true),
            onSearchQueryChange = {},
            onSelectFilter = {},
            onToggleFilterMenu = {},
            onRefresh = {},
            onNavigateBack = {},
            onNavigateToCreate = {},
            onNavigateToDetail = {}
        )
    }
}
