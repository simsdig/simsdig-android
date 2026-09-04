package com.android.feature.cbt.ui.examlist

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.components.CoreSearchBar
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.cbt.domain.model.Exam
import com.android.feature.cbt.ui.components.CbtEmptyState
import com.android.feature.cbt.ui.components.CbtErrorState
import com.android.feature.cbt.ui.components.ExamCard
import com.android.feature.cbt.ui.components.ExamListSection
import kotlinx.coroutines.delay
import java.time.LocalDateTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ExamListContent(
    uiState: ExamListUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onQueryChange: (String) -> Unit,
    onClearSearch: () -> Unit,
    onExamClick: (Exam) -> Unit,
    modifier: Modifier = Modifier,
) {
    val now by rememberMinuteClock()

    Scaffold(
        modifier = modifier,
        containerColor = BackgroundDefaultLight,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Ujian",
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
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            // Stays put while the list scrolls: on a roster long enough to need searching, having
            // to scroll back up to change the words is the whole problem.
            CoreSearchBar(
                query = uiState.query,
                onQueryChange = onQueryChange,
                placeholder = "Cari ujian, mapel, atau pengajar",
                modifier = Modifier.padding(horizontal = Dimens.CONTENT_HORIZONTAL_PADDING, vertical = 8.dp),
            )

            PullToRefreshBox(
                isRefreshing = uiState.isRefreshing,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    uiState.isLoading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Primary)
                    }

                    uiState.showError -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CbtErrorState(message = uiState.error ?: "Terjadi kesalahan", onRetry = onRetry)
                    }

                    uiState.isEmpty -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CbtEmptyState(
                            icon = Icons.AutoMirrored.Filled.Assignment,
                            title = "Belum ada ujian",
                            message = "Ujian yang ditugaskan untukmu akan muncul di sini.",
                        )
                    }

                    uiState.showNoMatches -> Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CbtEmptyState(
                            icon = Icons.Filled.SearchOff,
                            title = "Tidak ada yang cocok",
                            message = "Coba kata kunci lain — judul ujian, mata pelajaran, atau nama pengajar.",
                            action = {
                                TextButton(onClick = onClearSearch) {
                                    Text(
                                        text = "Tampilkan semua ujian",
                                        fontFamily = CustomFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Primary,
                                    )
                                }
                            },
                        )
                    }

                    else -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = Dimens.CONTENT_HORIZONTAL_PADDING,
                            end = Dimens.CONTENT_HORIZONTAL_PADDING,
                            top = 8.dp,
                            bottom = Dimens.CONTENT_VERTICAL_PADDING,
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // The cap goes on each item rather than on the list, so the pull-to-refresh
                        // indicator and the scrollbar keep the whole screen while a card stays the
                        // width of the search bar above it (CoreSearchBar carries the same cap
                        // internally), instead of a 1200dp exam tile with a 54dp date block on one
                        // edge and a status pill on the other.
                        uiState.groupedExams.forEach { (section, exams) ->
                            if (uiState.showSectionHeaders) {
                                item(key = "header_${section.name}") {
                                    SectionHeader(
                                        section = section,
                                        count = exams.size,
                                        modifier = Modifier.animateItem().contentWidth(),
                                    )
                                }
                            }
                            items(exams, key = { it.id }) { exam ->
                                ExamCard(
                                    exam = exam,
                                    now = now,
                                    onClick = { onExamClick(exam) },
                                    modifier = Modifier.animateItem().contentWidth(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Ticks once a minute, which is the finest the list ever needs: its countdowns are written in
 * minutes, and a per-second clock would recompose every card for a digit nobody is reading. The
 * runner has its own second-by-second timer where that precision actually matters.
 */
@Composable
private fun rememberMinuteClock(): State<LocalDateTime> = produceState(LocalDateTime.now()) {
    while (true) {
        delay(60_000)
        value = LocalDateTime.now()
    }
}

@Composable
private fun SectionHeader(section: ExamListSection, count: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(20.dp).clip(CircleShape).background(section.color.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(imageVector = section.icon, contentDescription = null, tint = section.color, modifier = Modifier.size(12.dp))
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = section.title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = TextPrimaryLight,
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelLarge,
            color = TextSecondaryLight,
        )
    }
}
