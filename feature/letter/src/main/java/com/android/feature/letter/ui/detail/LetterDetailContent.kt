package com.android.feature.letter.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.feature.letter.R
import com.android.feature.letter.ui.components.ButtonCustom
import com.android.core.designsystem.adaptive.AdaptivePreviews
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.adaptive.readingWidth
import com.android.core.designsystem.components.LoadingAnimation
import com.android.feature.letter.ui.components.LetterDetailsCard
import com.android.feature.letter.ui.components.LetterHistoryTimeline
import com.android.feature.letter.ui.components.LetterInfoCard
import com.android.feature.letter.ui.components.LetterPeopleCard
import com.android.feature.letter.ui.components.LetterRecipientsCard
import com.android.feature.letter.ui.components.LetterStatus
import com.android.feature.letter.ui.components.LetterTimePeriodCard
import com.android.feature.letter.domain.model.LetterType
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.letter.domain.model.History
import com.android.feature.letter.domain.model.LetterDetail
import com.android.feature.letter.domain.model.UserInfo

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LetterDetailContent(
    uiState: LetterDetailUiState,
    onRefresh: () -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateToRevise: (String) -> Unit,
    onRequestDelete: () -> Unit,
    onDismissDelete: () -> Unit,
    onConfirmDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Detail Surat",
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
                actions = {
                    // Deleting takes the attachments and the signed result with it, so the action
                    // only shows for a `manage:letter` holder — and only once the letter has loaded.
                    if (uiState.canDeleteLetter && uiState.letter != null) {
                        IconButton(
                            onClick = onRequestDelete,
                            enabled = !uiState.isDeleting
                        ) {
                            if (uiState.isDeleting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = Error
                                )
                            } else {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_trash_24),
                                    contentDescription = "Hapus surat",
                                    tint = Error
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BackgroundPaperLight
                )
            )
        },
        containerColor = BackgroundDefaultLight
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = onRefresh,
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when {
                uiState.isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        LoadingAnimation(modifier = Modifier.size(120.dp))
                    }
                }

                uiState.letter != null -> {
                    LetterDetailView(
                        letter = uiState.letter,
                        onNavigateToRevise = onNavigateToRevise
                    )
                }

                uiState.error != null -> {
                    ErrorView(error = uiState.error)
                }
            }
        }
    }

    if (uiState.isDeleteDialogVisible) {
        DeleteLetterDialog(
            subject = uiState.letter?.subject,
            onDismiss = onDismissDelete,
            onConfirm = onConfirmDelete
        )
    }
}

@Composable
private fun DeleteLetterDialog(
    subject: String?,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BackgroundPaperLight,
        title = {
            Text(
                text = "Hapus Surat?",
                fontWeight = FontWeight.SemiBold,
                fontFamily = CustomFontFamily,
                color = TextPrimaryLight
            )
        },
        text = {
            Text(
                text = buildString {
                    append("Surat ")
                    if (!subject.isNullOrBlank()) append("\"$subject\" ")
                    append(
                        "akan dihapus permanen beserta lampiran pemohon dan berkas hasil peninjau. " +
                            "Tindakan ini tidak bisa dibatalkan."
                    )
                },
                fontFamily = CustomFontFamily,
                color = TextSecondaryLight
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = "Hapus",
                    color = Error,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = CustomFontFamily
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Batal",
                    color = TextSecondaryLight,
                    fontFamily = CustomFontFamily
                )
            }
        }
    )
}

@Composable
private fun LetterDetailView(
    letter: LetterDetail,
    onNavigateToRevise: (String) -> Unit
) {
    val status = remember(letter.status) { mapStatus(letter.status) }
    val letterType = remember(letter.letterType) { mapLetterType(letter.letterType) }

    // A letter is read top to bottom - the reason, the reviewer's notes, the history - so the whole
    // detail column takes the reading measure rather than the form one, and the cards inside it hug
    // that column instead of the full window.
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .readingWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {

        LetterInfoCard(
            subject = letter.subject ?: "Tanpa Subjek",
            letterNumber = letter.letterNumber ?: "-",
            letterType = letterType,
            status = status,
            approvalDate = letter.letterDate,
            letterResult = letter.letterResult,
            formatDate = ::formatDate
        )

        if (letter.applicant != null || letter.reviewer != null) {
            LetterPeopleCard(
                applicant = letter.applicant,
                reviewer = letter.reviewer
            )
        }

        if (!letter.beginDate.isNullOrEmpty() || !letter.endDate.isNullOrEmpty()) {
            val showTime = letterType == LetterType.EXIT_PERMIT || letterType == LetterType.CUSTOM
            LetterTimePeriodCard(
                startDate = letter.beginDate,
                endDate = letter.endDate,
                formatDate = ::formatDate,
                startTime = if (showTime) formatTime(letter.beginDate) else null,
                endTime = if (showTime) formatTime(letter.endDate) else null,
                isSingleDate = letterType == LetterType.EXIT_PERMIT
            )
        }

        LetterDetailsCard(
            reason = letter.reason,
            attachments = letter.attachments ?: emptyList()
        )

        if (!letter.recipients.isNullOrEmpty()) {
            LetterRecipientsCard(
                recipients = letter.recipients!!,
                applicantId = letter.applicant?.id
            )
        }

        if (!letter.history.isNullOrEmpty()) {
            LetterHistoryTimeline(
                history = letter.history!!,
                mapStatus = ::mapStatus,
                formatTimestamp = ::formatTimestamp
            )
        }

        if (status == LetterStatus.REVISION && letter.id != null) {
            Spacer(modifier = Modifier.height(8.dp))
            ButtonCustom(
                text = "Perbaiki Surat",
                onClick = { onNavigateToRevise(letter.id!!) },
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun ErrorView(error: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .contentWidth()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_error_24),
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = Error
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Terjadi Kesalahan",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimaryLight,
            fontFamily = CustomFontFamily
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = error,
            fontSize = 14.sp,
            color = TextSecondaryLight,
            fontFamily = CustomFontFamily,
            textAlign = TextAlign.Center
        )
    }
}

private val previewLetterDetail = LetterDetail(
    id = "1",
    subject = "Surat Dispensasi Lomba Robotik",
    reason = "Mengikuti seleksi tim robotik tingkat provinsi selama dua hari, sehingga tidak " +
        "dapat mengikuti kegiatan belajar mengajar pada tanggal tersebut. Materi yang " +
        "tertinggal akan dikejar bersama teman satu kelas setelah kegiatan selesai.",
    letterType = "DISPENSATION",
    beginDate = "2026-08-12",
    endDate = "2026-08-13",
    letterDate = "2026-08-10",
    letterNumber = "421/SMA1/VIII/2026",
    status = "PROCESS",
    applicant = UserInfo(id = "u1", name = "Siti Rahma"),
    reviewer = UserInfo(id = "u2", name = "Bu Rina"),
    recipients = listOf(
        UserInfo(id = "u1", name = "Siti Rahma"),
        UserInfo(id = "u3", name = "Budi Santoso")
    ),
    history = listOf(
        History(
            actor = UserInfo(id = "u1", name = "Siti Rahma"),
            note = "Pengajuan dibuat",
            status = "PENDING",
            timestamp = "2026-08-10T08:15:00Z"
        ),
        History(
            actor = UserInfo(id = "u2", name = "Bu Rina"),
            note = "Sedang diperiksa Tata Usaha",
            status = "PROCESS",
            timestamp = "2026-08-10T10:02:00Z"
        )
    )
)

@AdaptivePreviews
@Composable
private fun LetterDetailContentPreview() {
    CoreAppTheme(darkTheme = false) {
        LetterDetailContent(
            uiState = LetterDetailUiState(letter = previewLetterDetail),
            onRefresh = {},
            onNavigateBack = {},
            onNavigateToRevise = {},
            onRequestDelete = {},
            onDismissDelete = {},
            onConfirmDelete = {}
        )
    }
}
