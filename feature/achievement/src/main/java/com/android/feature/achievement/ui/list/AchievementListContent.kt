package com.android.feature.achievement.ui.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.adaptive.adaptiveColumns
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.feature.achievement.R
import com.android.feature.achievement.ui.components.AchievementCard
import com.android.feature.achievement.ui.components.AchievementCategoryChips
import com.android.feature.achievement.ui.components.CreateAchievementFAB
import com.android.feature.achievement.ui.components.EmptyAchievementState
import com.android.feature.achievement.ui.components.LetterCardShimmer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AchievementListContent(
    uiState: AchievementListUiState,
    onSelectFilter: (String) -> Unit,
    onRefresh: () -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateToCreate: () -> Unit,
    onOpenAchievement: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    // One row of cards on a phone, then more of them rather than wider ones: the card is a
    // 56dp thumbnail beside two lines of text, so at 2 and 3 columns each cell lands at roughly
    // the width it already has on a phone instead of stretching to the edge of a tablet.
    val cardColumns = adaptiveColumns(compact = 1)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Prestasi Saya",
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
            CreateAchievementFAB(
                onClick = onNavigateToCreate
            )
        },
        containerColor = BackgroundDefaultLight
    ) { innerPadding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            AchievementCategoryChips(
                selected = uiState.selectedFilter,
                onSelected = onSelectFilter
            )

            Spacer(modifier = Modifier.height(4.dp))

            PullToRefreshBox(
                isRefreshing = uiState.isRefreshing,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize()
            ) {
                if (uiState.isLoading) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(cardColumns),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(5) { LetterCardShimmer() }
                    }
                } else if (uiState.filteredAchievements.isEmpty()) {
                    EmptyAchievementState(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                            .verticalScroll(rememberScrollState())
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(cardColumns),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(uiState.filteredAchievements, key = { it.id }) { achievement ->
                            AchievementCard(
                                achievement = achievement,
                                onClick = { onOpenAchievement(achievement.id) }
                            )
                        }
                        // Room for the FAB to sit over, so the last row is still reachable.
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Spacer(modifier = Modifier.height(80.dp))
                        }
                    }
                }
            }
        }
    }
}
