package com.android.feature.letter.ui.preview

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.android.core.designsystem.theme.BackgroundBodySolid
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.core.designsystem.theme.Spacing
import com.android.feature.letter.ui.list.ApprovalCard
import com.android.feature.letter.ui.list.ApprovalRow
import com.android.feature.letter.ui.list.ApprovalsState
import com.android.feature.letter.ui.list.LetterListContent
import com.android.feature.letter.ui.list.LetterListTab
import com.android.feature.letter.ui.list.LetterListUiState

@Preview(name = "Light", widthDp = 412, heightDp = 915, showBackground = true)
@Preview(
    name = "Dark",
    widthDp = 412,
    heightDp = 915,
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL,
)
private annotation class ApprovalsStatePreviews

@Composable
private fun Frame(content: @Composable () -> Unit) {
    CoreAppTheme {
        Box(modifier = Modifier.fillMaxSize().background(BackgroundBodySolid)) { content() }
    }
}

private val rows = listOf(
    ApprovalRow(
        id = "r-1",
        subject = "Izin mengikuti lomba OSN tingkat provinsi",
        applicant = "Fauzan Gifari",
        typeName = "Surat Izin",
        submitted = "Diajukan 23 Nov 2026",
        relativeDate = "Hari ini 14.09",
    ),
    ApprovalRow(
        id = "r-2",
        subject = "Keterangan berkelakuan baik",
        applicant = "Siti Aisyah",
        typeName = null,
        submitted = "Diajukan 22 Nov 2026",
        relativeDate = "Kemarin",
    ),
)

@Composable
private fun ApprovalsContent(approvals: ApprovalsState) {
    LetterListContent(
        uiState = LetterListUiState(
            selectedTab = LetterListTab.APPROVALS,
            approvals = approvals.copy(visible = true),
        ),
        onSearchQueryChange = {},
        onSelectFilter = {},
        onToggleFilterMenu = {},
        onRefresh = {},
        onNavigateBack = {},
        onNavigateToCreate = {},
        onNavigateToDetail = {},
    )
}

@ApprovalsStatePreviews
@Composable
private fun ApprovalCardPreview() = Frame {
    Box(modifier = Modifier.padding(Spacing.lg)) {
        ApprovalCard(row = rows.first(), onClick = {})
    }
}

@ApprovalsStatePreviews
@Composable
private fun ApprovalsListPreview() = Frame { ApprovalsContent(ApprovalsState(rows = rows)) }

@ApprovalsStatePreviews
@Composable
private fun ApprovalsEmptyPreview() = Frame { ApprovalsContent(ApprovalsState()) }

@ApprovalsStatePreviews
@Composable
private fun ApprovalsErrorPreview() = Frame { ApprovalsContent(ApprovalsState(error = "Tidak ada koneksi internet")) }
