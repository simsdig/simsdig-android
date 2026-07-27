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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
                    Column {
                        Text(
                            text = "Ujian",
                            fontFamily = CustomFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 18.sp,
                            color = TextPrimaryLight,
                        )
                        if (uiState.exams.isNotEmpty()) {
                            Text(
                                text = "${uiState.exams.size} ujian ditugaskan",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondaryLight,
                            )
                        }
                    }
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
                    uiState.groupedExams.forEach { (section, exams) ->
                        item(key = "header_${section.name}") {
                            SectionHeader(section = section, count = exams.size)
                        }
                        items(exams, key = { it.id }) { exam ->
                            ExamCard(exam = exam, onClick = { onExamClick(exam) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(section: ExamListSection, count: Int) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(section.color))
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
