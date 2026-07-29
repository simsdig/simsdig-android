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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.GradientEnd
import com.android.core.designsystem.theme.GradientStart
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.cbt.domain.model.Exam
import com.android.feature.cbt.ui.components.CbtEmptyState
import com.android.feature.cbt.ui.components.CbtErrorState
import com.android.feature.cbt.ui.components.ExamCard
import com.android.feature.cbt.ui.components.ExamListSection

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamListContent(
    uiState: ExamListUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onExamClick: (Exam) -> Unit,
    modifier: Modifier = Modifier,
) {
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
        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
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

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        horizontal = Dimens.CONTENT_HORIZONTAL_PADDING,
                        vertical = Dimens.CONTENT_VERTICAL_PADDING,
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item(key = "summary") {
                        ExamSummaryBanner(uiState = uiState, modifier = Modifier.animateItem())
                    }
                    uiState.groupedExams.forEach { (section, exams) ->
                        item(key = "header_${section.name}") {
                            SectionHeader(section = section, count = exams.size, modifier = Modifier.animateItem())
                        }
                        items(exams, key = { it.id }) { exam ->
                            ExamCard(exam = exam, onClick = { onExamClick(exam) }, modifier = Modifier.animateItem())
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(section: ExamListSection, count: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().padding(top = 4.dp, bottom = 2.dp),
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

/**
 * The screen's opening thesis: not a flat "N ujian ditugaskan" count, but the one thing the
 * student actually needs first. Reuses the same Primary gradient band as the Home header and the
 * teacher dashboard's headline-stat card so a headline number reads the same way everywhere in the
 * app. The headline and copy adapt to whichever bucket is actually true right now, rather than
 * always leading with a raw total.
 */
@Composable
private fun ExamSummaryBanner(uiState: ExamListUiState, modifier: Modifier = Modifier) {
    val countsBySection = uiState.groupedExams.associate { (section, exams) -> section to exams.size }
    val actionCount = countsBySection[ExamListSection.ACTION_NEEDED] ?: 0
    val scheduledCount = countsBySection[ExamListSection.SCHEDULED] ?: 0
    val doneCount = countsBySection[ExamListSection.DONE] ?: 0

    val headlineValue: Int
    val headlineLabel: String
    val metaLine: String
    when {
        actionCount > 0 -> {
            headlineValue = actionCount
            headlineLabel = "ujian menunggu dikerjakan"
            metaLine = listOfNotNull(
                scheduledCount.takeIf { it > 0 }?.let { "$it terjadwal" },
                doneCount.takeIf { it > 0 }?.let { "$it selesai" },
            ).joinToString(" • ").ifBlank { "Kerjakan sebelum waktunya habis" }
        }
        scheduledCount > 0 -> {
            headlineValue = scheduledCount
            headlineLabel = "ujian akan datang"
            metaLine = "Belum ada yang perlu dikerjakan sekarang"
        }
        else -> {
            headlineValue = doneCount
            headlineLabel = "ujian sudah selesai"
            metaLine = "Semua ujianmu sudah tuntas dikerjakan"
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.verticalGradient(listOf(GradientStart, GradientEnd))),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "$headlineValue",
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = headlineLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        modifier = Modifier.padding(bottom = 7.dp),
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = metaLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.82f),
                )
            }
            Spacer(Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Assignment,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
