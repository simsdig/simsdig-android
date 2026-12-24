package com.android.feature.lms.ui.quizattempt

import com.android.core.designsystem.theme.BorderRadius
import com.android.core.designsystem.components.zoom.ImageViewerHost
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.OutlinedFlag
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.core.assessment.location.LocationAccess
import com.android.core.assessment.location.LocationRequiredNotice
import com.android.core.assessment.location.LocationSettingsButton
import com.android.core.designsystem.theme.Error
import com.android.core.question.model.AnswerResponse
import com.android.core.question.model.Question
import com.android.core.question.ui.QuestionAnswerField
import com.android.core.question.ui.QuestionRichText
import com.android.feature.lms.ui.components.LmsCard
import com.android.feature.lms.ui.components.LmsColors
import com.android.feature.lms.data.repository.LmsErrors
import com.android.feature.lms.ui.components.LmsErrorState
import com.android.feature.lms.ui.components.LmsUnavailableState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuizAttemptContent(
    uiState: QuizAttemptUiState,
    onBack: () -> Unit,
    onAnswerChange: (String, AnswerResponse) -> Unit,
    onToggleFlag: (String) -> Unit,
    onSubmit: () -> Unit,
    onRetry: () -> Unit,
    onRetryLocation: () -> Unit,
    locationAccess: LocationAccess,
    onGrantLocationPermission: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showSubmitConfirm by remember { mutableStateOf(false) }
    // A refusal can take the questions away under the open dialog, and it must not come back with them. An attempt
    // that is over is read again at once, so its error is never on screen.
    val canHandIn = uiState.error == null && !uiState.isLoading && !uiState.isFinished
    LaunchedEffect(canHandIn) { if (!canHandIn) showSubmitConfirm = false }

    val remaining = uiState.remainingSeconds
    ImageViewerHost(
        overlay = if (!uiState.isFinished && remaining != null) {
            {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(BorderRadius.full))
                        .background(MaterialTheme.colorScheme.surface),
                ) { CountdownLabel(remaining, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) }
            }
        } else {
            null
        },
        // An open picture would stay over the block message.
        canView = uiState.locationBlock == null,
    ) {
        Scaffold(
            modifier = modifier,
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = uiState.quiz?.title ?: "Kuis",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = if (uiState.isFinished) "Selesai" else "Tutup",
                            )
                        }
                    },
                    actions = {
                        if (!uiState.isFinished) {
                            uiState.remainingSeconds?.let { CountdownLabel(it, Modifier.padding(end = 12.dp)) }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                )
            },
        ) { padding ->
            when {
                uiState.isLoading && uiState.questions.isEmpty() -> Box(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(12.dp))
                        Text("Menyiapkan kuis...", style = MaterialTheme.typography.bodyMedium)
                    }
                }

                uiState.isUnavailable -> Box(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentAlignment = Alignment.Center,
                ) {
                    LmsUnavailableState(
                        title = "Kuis belum tersedia",
                        message = uiState.error ?: LmsErrors.QUIZ_UNAVAILABLE,
                        onBack = onBack,
                    )
                }

                uiState.isAttemptGone -> Box(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentAlignment = Alignment.Center,
                ) {
                    LmsUnavailableState(
                        title = "Pengerjaan tidak tersedia",
                        message = uiState.error ?: LmsErrors.QUIZ_ATTEMPT_GONE,
                        onBack = onBack,
                    )
                }

                uiState.error != null && uiState.questions.isEmpty() -> Box(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        LmsErrorState(message = uiState.error, onRetry = onRetry)
                        if (uiState.needsLocation && locationAccess != LocationAccess.READY) {
                            LocationRequiredNotice(
                                access = locationAccess,
                                noun = "Kuis",
                                onGrantPermission = onGrantLocationPermission,
                                modifier = Modifier.padding(horizontal = 32.dp),
                            )
                        }
                    }
                }

                uiState.isFinished -> QuizResultBody(
                    uiState = uiState,
                    modifier = Modifier.fillMaxSize().padding(padding),
                )

                else -> TakingBody(
                    uiState = uiState,
                    onAnswerChange = onAnswerChange,
                    onToggleFlag = onToggleFlag,
                    onRequestSubmit = { showSubmitConfirm = true },
                    onRetryLocation = onRetryLocation,
                    modifier = Modifier.fillMaxSize().padding(padding),
                )
            }
        }
    }

    if (showSubmitConfirm) {
        SubmitConfirmDialog(
            unanswered = uiState.unansweredCount,
            flagged = uiState.flagged.size,
            unsavedPickNote = uiState.unsavedPickNote,
            onConfirm = {
                showSubmitConfirm = false
                onSubmit()
            },
            onDismiss = { showSubmitConfirm = false },
        )
    }
}

@Composable
private fun TakingBody(
    uiState: QuizAttemptUiState,
    onAnswerChange: (String, AnswerResponse) -> Unit,
    onToggleFlag: (String) -> Unit,
    onRequestSubmit: () -> Unit,
    onRetryLocation: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ProgressHeader(uiState)

        // The questions are hidden while blocked, because the screenshot block is off meanwhile.
        if (uiState.locationBlock != null) {
            LocationBlockCard(
                message = uiState.locationBlock,
                isChecking = uiState.isCheckingLocation,
                onRetry = onRetryLocation,
            )
        } else {
            uiState.questions.forEachIndexed { index, question ->
                QuestionCard(
                    question = question,
                    number = index + 1,
                    showPoints = uiState.showPoints,
                    response = uiState.answers[question.id],
                    isFlagged = question.id in uiState.flagged,
                    onResponseChange = { onAnswerChange(question.id, it) },
                    onToggleFlag = { onToggleFlag(question.id) },
                )
            }
        }

        uiState.saveError?.let {
            Text(
                text = "Gagal menyimpan otomatis: $it",
                style = MaterialTheme.typography.bodySmall,
                color = Error,
            )
        }
        uiState.submitError?.let {
            Text(text = it, style = MaterialTheme.typography.bodySmall, color = Error)
        }

        Button(
            onClick = onRequestSubmit,
            enabled = !uiState.isSubmitting,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (uiState.isSubmitting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            } else {
                Text("Kumpulkan Kuis", fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun LocationBlockCard(message: String, isChecking: Boolean, onRetry: () -> Unit) {
    LmsCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Kuis belum bisa dilanjutkan",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (isChecking) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = "Mencari lokasimu...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LocationSettingsButton(label = "Coba lagi", onClick = onRetry, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun ProgressHeader(uiState: QuizAttemptUiState) {
    LmsCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Terjawab ${uiState.answeredCount} dari ${uiState.questions.size}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                if (uiState.isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.size(6.dp))
                    Text(
                        text = "Menyimpan...",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            LinearProgressIndicator(
                progress = {
                    if (uiState.questions.isEmpty()) 0f
                    else uiState.answeredCount.toFloat() / uiState.questions.size
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun QuestionCard(
    question: Question,
    number: Int,
    showPoints: Boolean,
    response: AnswerResponse?,
    isFlagged: Boolean,
    onResponseChange: (AnswerResponse) -> Unit,
    onToggleFlag: () -> Unit,
) {
    LmsCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Soal $number",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
                Spacer(Modifier.size(8.dp))
                if (showPoints) {
                    question.points?.let {
                        Text(
                            text = "$it poin",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onToggleFlag) {
                    Icon(
                        imageVector = if (isFlagged) Icons.Filled.Flag else Icons.Filled.OutlinedFlag,
                        contentDescription = if (isFlagged) "Hapus tanda" else "Tandai untuk ditinjau",
                        tint = if (isFlagged) LmsColors.Warning else MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            QuestionRichText(html = question.text, modifier = Modifier.fillMaxWidth(), zoomableImages = true)

            if (response != null) {
                QuestionAnswerField(
                    question = question,
                    response = response,
                    enabled = true,
                    onResponseChange = onResponseChange,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun CountdownLabel(remainingSeconds: Long, modifier: Modifier = Modifier) {
    val total = remainingSeconds.coerceAtLeast(0)
    val hours = total / 3600
    val minutes = (total % 3600) / 60
    val seconds = total % 60
    val text = if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Filled.Timer,
            contentDescription = "Sisa waktu",
            tint = if (total < 60) Error else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.size(4.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = if (total < 60) Error else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun SubmitConfirmDialog(
    unanswered: Int,
    flagged: Int,
    unsavedPickNote: String?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val warnings = buildList {
        if (unanswered > 0) add("$unanswered soal belum terjawab")
        if (flagged > 0) add("$flagged soal ditandai")
    }
    val message = buildString {
        if (warnings.isNotEmpty()) append("Masih ada ${warnings.joinToString(", ")}. ")
        if (unsavedPickNote != null) append("$unsavedPickNote ")
        append("Jawaban tidak dapat diubah setelah dikumpulkan.")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Kumpulkan jawaban?") },
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Kumpulkan") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}
