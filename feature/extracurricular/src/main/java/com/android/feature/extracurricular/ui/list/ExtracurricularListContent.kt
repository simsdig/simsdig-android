package com.android.feature.extracurricular.ui.list

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.adaptive.adaptiveColumns
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.components.CoreSearchBar
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Inter
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.extracurricular.ui.components.EmptyExtracurricularState
import com.android.feature.extracurricular.ui.components.ExtracurricularCard
import com.android.feature.extracurricular.ui.components.ExtracurricularCardShimmer
import com.android.feature.extracurricular.ui.components.rememberReducedMotion
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExtracurricularListContent(
    uiState: ExtracurricularListUiState,
    onQueryChange: (String) -> Unit,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
    onOpenDetail: (slug: String, id: String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // The poster is the card, at a fixed 16:9. Left to fill a tablet it would be 1240dp wide and
    // some 700dp tall — one club per screen. More columns keep each poster at about the width it
    // has on a phone, so the wall of posters gets longer sideways instead of taller.
    val posterColumns = adaptiveColumns(compact = 1)

    Scaffold(
        modifier = modifier,
        containerColor = BackgroundDefaultLight,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Ekstrakurikuler",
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            CoreSearchBar(
                query = uiState.query,
                onQueryChange = onQueryChange,
                placeholder = "Cari ekstrakurikuler",
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )

            PullToRefreshBox(
                isRefreshing = uiState.isRefreshing,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    uiState.isLoading -> LazyVerticalGrid(
                        columns = GridCells.Fixed(posterColumns),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        items(3) { ExtracurricularCardShimmer() }
                    }

                    uiState.showError -> ErrorState(
                        message = uiState.error ?: "Terjadi kesalahan",
                        onRetry = onRetry,
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                    )

                    uiState.isEmpty -> EmptyExtracurricularState(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        message = if (uiState.query.isBlank()) {
                            "Ekstrakurikuler akan muncul di sini setelah tersedia."
                        } else {
                            "Tidak ada ekstrakurikuler yang cocok dengan pencarianmu."
                        },
                    )

                    else -> {
                        // One entrance per club, not per appearance: ids already shown stay put
                        // when the row scrolls back into view.
                        val entered = remember { mutableSetOf<String>() }
                        val reducedMotion = rememberReducedMotion()

                        LazyVerticalGrid(
                            columns = GridCells.Fixed(posterColumns),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                ResultCount(
                                    shown = uiState.visible.size,
                                    total = uiState.all.size,
                                    isFiltered = uiState.query.isNotBlank(),
                                )
                            }

                            itemsIndexed(uiState.visible, key = { _, item -> item.id }) { index, item ->
                                StaggeredEntrance(
                                    index = index,
                                    skipAnimation = reducedMotion || !entered.add(item.id),
                                ) {
                                    ExtracurricularCard(
                                        item = item,
                                        joinState = uiState.joinStateOf(item.id),
                                        onClick = { onOpenDetail(item.slug, item.id) },
                                    )
                                }
                            }
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Spacer(modifier = Modifier.height(80.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Standing head-count above the wall of posters. While a search is running it reports the cut
 * ("3 dari 12 klub"), which is the one thing the filtered list itself cannot say.
 */
@Composable
private fun ResultCount(shown: Int, total: Int, isFiltered: Boolean) {
    val label = when {
        isFiltered -> "$shown DARI $total KLUB"
        else -> "$total KLUB"
    }
    Text(
        text = label,
        fontFamily = Inter,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.2.sp,
        color = TextSecondaryLight,
        modifier = Modifier.padding(top = 2.dp, bottom = 2.dp),
    )
}

/**
 * Cards rise into place one after another on first load — a single orchestrated moment that gives
 * the posters an arrival, rather than scattering animation across the screen. Capped at the first
 * handful so a long catalogue never feels like it is dealing itself out.
 */
@Composable
private fun StaggeredEntrance(
    index: Int,
    skipAnimation: Boolean,
    content: @Composable () -> Unit,
) {
    val visible = remember { mutableStateOf(skipAnimation) }
    LaunchedEffect(Unit) {
        if (!visible.value) {
            delay(index.coerceAtMost(5) * 55L)
            visible.value = true
        }
    }
    val progress by animateFloatAsState(
        targetValue = if (visible.value) 1f else 0f,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "cardEntrance",
    )
    Box(
        modifier = Modifier
            .graphicsLayer {
                alpha = progress
                translationY = (1f - progress) * 28.dp.toPx()
            },
    ) {
        content()
    }
}

@Composable
private fun ErrorState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .contentWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = message,
            fontFamily = CustomFontFamily,
            fontSize = 14.sp,
            color = TextSecondaryLight,
            textAlign = TextAlign.Center,
            lineHeight = 20.sp,
        )
        Spacer(modifier = Modifier.height(8.dp))
        TextButton(onClick = onRetry) {
            Text(text = "Coba lagi", fontFamily = CustomFontFamily, fontWeight = FontWeight.SemiBold)
        }
    }
}
