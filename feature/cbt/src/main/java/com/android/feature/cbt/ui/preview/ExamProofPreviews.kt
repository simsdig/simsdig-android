package com.android.feature.cbt.ui.preview

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.feature.cbt.domain.model.ExamAttemptStatus
import com.android.feature.cbt.ui.examproof.ExamProofContent
import com.android.feature.cbt.ui.examproof.ExamProofUiState
import java.time.LocalDateTime

private val handedIn = ExamProofUiState(
    attemptLoading = false,
    examLoading = false,
    attemptId = "cmx008dga002r01mm1gh3olf0",
    status = ExamAttemptStatus.SUBMITTED,
    examTitle = "Penilaian Akhir Semester Bahasa Indonesia",
    studentName = "Nazwa Aulia Rahmat",
    nisn = "0117422048",
    startedAt = LocalDateTime.of(2026, 11, 28, 7, 30),
    submittedAt = LocalDateTime.of(2026, 11, 28, 8, 42),
    answeredCount = 38,
    questionCount = 40,
)

@Preview(name = "Light", widthDp = 412, heightDp = 915, showBackground = true)
@Preview(
    name = "Dark",
    widthDp = 412,
    heightDp = 915,
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL
)
private annotation class ProofPreviews

@ProofPreviews
@Composable
private fun ProofPreview() {
    CoreAppTheme {
        ExamProofContent(uiState = handedIn, onBack = {}, onRetry = {}, onViewResult = {}, onBackToList = {})
    }
}

@ProofPreviews
@Composable
private fun ProofUnavailablePreview() {
    CoreAppTheme {
        ExamProofContent(
            uiState = handedIn.copy(status = ExamAttemptStatus.IN_PROGRESS, submittedAt = null),
            onBack = {},
            onRetry = {},
            onViewResult = {},
            onBackToList = {},
        )
    }
}

@ProofPreviews
@Composable
private fun ProofErrorPreview() {
    CoreAppTheme {
        ExamProofContent(
            uiState = ExamProofUiState(attemptLoading = false, examLoading = false, attemptError = "Koneksi terputus"),
            onBack = {},
            onRetry = {},
            onViewResult = {},
            onBackToList = {},
        )
    }
}
