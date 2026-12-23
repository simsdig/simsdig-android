package com.android.feature.lms.ui.quizdetail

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
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.core.assessment.location.LocationAccess
import com.android.core.assessment.location.LocationRequiredNotice
import com.android.core.assessment.location.LocationSettingsButton
import com.android.core.assessment.ui.PasscodeField
import com.android.feature.lms.domain.model.Quiz
import com.android.feature.lms.domain.model.QuizAttemptStatus
import com.android.feature.lms.domain.model.QuizAttemptSummary
import com.android.feature.lms.domain.model.QuizStatus
import com.android.feature.lms.ui.components.CourseGroupSection
import com.android.feature.lms.ui.components.HtmlText
import com.android.feature.lms.ui.components.LmsCard
import com.android.feature.lms.ui.components.LmsColors
import com.android.feature.lms.data.repository.LmsErrors
import com.android.feature.lms.ui.components.LmsErrorState
import com.android.feature.lms.ui.components.LmsUnavailableState
import com.android.feature.lms.ui.components.formatDateTime
import com.android.feature.lms.ui.components.LmsRowsShimmer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuizDetailContent(
    uiState: QuizDetailUiState,
    onBack: () -> Unit,
    onStart: () -> Unit,
    onOpenAttempt: (String) -> Unit,
    onRetry: () -> Unit,
    onRefresh: () -> Unit,
    onPasscodeChange: (String) -> Unit,
    onSubmitPasscode: () -> Unit,
    onDismissPasscode: () -> Unit,
    onGrantLocationPermission: () -> Unit,
    onRetryLocation: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (uiState.passcodePromptVisible) {
        PasscodeDialog(
            uiState = uiState,
            onPasscodeChange = onPasscodeChange,
            onSubmit = onSubmitPasscode,
            onDismiss = onDismissPasscode,
        )
    }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Detail Kuis",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                ),
            )
        },
    ) { padding ->
        val quiz = uiState.quiz
        when {
            uiState.isUnavailable -> Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                LmsUnavailableState(
                    title = "Kuis belum tersedia",
                    message = uiState.quizError ?: LmsErrors.QUIZ_UNAVAILABLE,
                    onBack = onBack,
                )
            }

            quiz == null && uiState.quizError != null -> Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                LmsErrorState(message = uiState.quizError, onRetry = onRetry)
            }

            quiz == null -> Box(Modifier.fillMaxSize().padding(padding)) { LmsRowsShimmer() }

            else -> PullToRefreshBox(
                isRefreshing = uiState.isRefreshing,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize().padding(padding),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    QuizHeader(quiz)
                    QuizFactsCard(quiz = quiz, attemptCount = uiState.attemptCountFact)
                    if (uiState.showsAppOnlyHint) NoticeBanner("Kuis ini hanya bisa dikerjakan lewat aplikasi")
                    if (uiState.strictRules.isNotEmpty()) StrictModeCard(uiState.strictRules)
                    quiz.descriptionHtml?.let { InstructionCard(it) }
                    if (uiState.showsGroupSection) {
                        CourseGroupSection(
                            group = quiz.myGroup,
                            note = "Satu anggota mengerjakan kuis untuk kelompok, " +
                                "dan nilainya berlaku untuk semua anggota kelompok.",
                            notInGroupText = "Kamu belum masuk kelompok, jadi kuis ini kamu kerjakan sendiri.",
                        )
                    }
                    if (uiState.isStudent) {
                        AttemptsSection(
                            uiState = uiState,
                            onStart = onStart,
                            onOpenAttempt = onOpenAttempt,
                            onRetry = onRetry,
                            onGrantLocationPermission = onGrantLocationPermission,
                            onRetryLocation = onRetryLocation,
                        )
                    } else {
                        TeacherNotice()
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun QuizHeader(quiz: Quiz) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = Icons.Filled.Quiz,
            contentDescription = null,
            tint = LmsColors.Warning,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.size(10.dp))
        Text(
            text = quiz.title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.size(8.dp))
        QuizStatusChip(status = quiz.status, isLocked = quiz.isLocked)
    }
}

@Composable
private fun QuizStatusChip(status: QuizStatus, isLocked: Boolean) {
    val (label, color) = when {
        // "Terbit" would mislead here: the server refuses an attempt on a not-yet-open quiz.
        status == QuizStatus.PUBLISHED && isLocked -> "Belum dibuka" to LmsColors.Warning
        status == QuizStatus.PUBLISHED -> "Terbit" to LmsColors.Success
        status == QuizStatus.CLOSED -> "Ditutup" to LmsColors.Muted
        else -> "Draf" to LmsColors.Muted
    }
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

@Composable
private fun QuizFactsCard(quiz: Quiz, attemptCount: Pair<String, Int>?) {
    val facts = buildList {
        quiz.dueAt?.takeIf { it.isNotBlank() }?.let { add("Tenggat" to formatDateTime(it)) }
        quiz.openAt?.takeIf { it.isNotBlank() }?.let { add("Dibuka" to formatDateTime(it)) }
        quiz.durationMinutes?.let { add("Durasi" to "$it menit") }
        add("Jumlah soal" to quiz.questionCount.toString())
        add("Total poin" to quiz.totalPoints.toString())
        quiz.passingScore?.let { add("Nilai lulus" to it.toString()) }
        add("Maks. percobaan" to quiz.maxAttempts.toString())
        attemptCount?.let { (label, count) -> add(label to count.toString()) }
    }

    LmsCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            facts.forEach { (label, value) ->
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = value,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun StrictModeCard(rules: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Filled.Shield,
                contentDescription = null,
                tint = LmsColors.Warning,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.size(6.dp))
            SectionTitle("Kuis Ketat")
        }
        LmsCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                rules.forEach { rule ->
                    Text(
                        text = "• $rule",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun PasscodeDialog(
    uiState: QuizDetailUiState,
    onPasscodeChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Masukkan Kode Akses", fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    text = "Minta kode akses kuis ke guru sebelum memulai.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                PasscodeField(
                    value = uiState.passcode,
                    onValueChange = onPasscodeChange,
                    placeholder = "Kode akses kuis",
                    isError = uiState.startError != null,
                    errorMessage = uiState.startError,
                    enabled = !uiState.isStarting,
                    onSubmit = onSubmit,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onSubmit, enabled = !uiState.isStarting) {
                if (uiState.isStarting) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Text("Mulai", fontWeight = FontWeight.SemiBold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !uiState.isStarting) { Text("Batal") }
        },
    )
}

@Composable
private fun InstructionCard(html: String) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle("Instruksi")
        LmsCard(modifier = Modifier.fillMaxWidth()) {
            HtmlText(html = html, modifier = Modifier.fillMaxWidth().padding(16.dp))
        }
    }
}

@Composable
private fun AttemptsSection(
    uiState: QuizDetailUiState,
    onStart: () -> Unit,
    onOpenAttempt: (String) -> Unit,
    onRetry: () -> Unit,
    onGrantLocationPermission: () -> Unit,
    onRetryLocation: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionTitle(uiState.attemptsTitle)

        uiState.statusNotice?.let { NoticeBanner(it) }

        when {
            uiState.isLoadingAttempts -> Box(
                modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
            }

            uiState.attemptsError != null -> LmsErrorState(message = uiState.attemptsError, onRetry = onRetry)

            uiState.attempts.isEmpty() -> Text(
                text = uiState.emptyAttemptsText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            else -> uiState.attempts.forEach { attempt ->
                AttemptRow(
                    attempt = attempt,
                    showResults = uiState.quiz?.showResults == true,
                    onOpen = { onOpenAttempt(attempt.id) },
                )
            }
        }

        uiState.teammateNotice?.let { NoticeBanner(it) }

        if (uiState.asksLocation) {
            LocationSection(uiState = uiState, onGrantPermission = onGrantLocationPermission, onRetry = onRetryLocation)
        }

        if (uiState.canStart) {
            Button(onClick = onStart, enabled = uiState.startEnabled, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Text("Mulai Mengerjakan", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun LocationSection(
    uiState: QuizDetailUiState,
    onGrantPermission: () -> Unit,
    onRetry: () -> Unit,
) {
    NoticeBanner("Posisimu terlihat oleh guru saat mulai dan selama mengerjakan kuis ini.")
    if (!uiState.startNeedsLocation) {
        // A live attempt continues without a position, so this only asks for one.
        LocationRequiredNotice(
            access = uiState.locationAccess,
            noun = "Kuis",
            onGrantPermission = onGrantPermission,
            message = "Lokasi di HP-mu belum bisa dibaca, jadi posisimu tidak terkirim ke guru."
                .takeIf { uiState.locationAccess != LocationAccess.READY },
        )
        return
    }
    uiState.locationBlock?.let {
        LocationRequiredNotice(access = it, noun = "Kuis", onGrantPermission = onGrantPermission)
        return
    }
    when (uiState.locationFix) {
        LocationFix.NONE, LocationFix.SEARCHING -> Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            Spacer(Modifier.size(8.dp))
            Text(
                text = "Mencari lokasimu...",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        LocationFix.FOUND -> Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Filled.LocationOn,
                contentDescription = null,
                tint = LmsColors.Success,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.size(8.dp))
            Text(
                text = "Lokasi terdeteksi",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        LocationFix.FAILED, LocationFix.FAKE -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = if (uiState.locationFix == LocationFix.FAKE) {
                    LmsErrors.FAKE_LOCATION
                } else {
                    LmsErrors.LOCATION_UNAVAILABLE
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
            LocationSettingsButton(label = "Coba lagi", onClick = onRetry, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun AttemptRow(
    attempt: QuizAttemptSummary,
    showResults: Boolean,
    onOpen: () -> Unit,
) {
    val isOpen = attempt.status == QuizAttemptStatus.IN_PROGRESS
    // A teammate's live attempt has neither: it is theirs to continue and has no result yet.
    val canOpen = if (isOpen) attempt.isOwn else showResults
    LmsCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Percobaan #${attempt.attemptNumber}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.size(8.dp))
                    AttemptStatusChip(attempt.status)
                }
                attempt.visibleScore?.let {
                    Text(
                        text = "Nilai: $it",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                attempt.startedByName?.let {
                    Text(
                        text = "Dikerjakan oleh $it",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                attempt.submittedAt?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        text = "Dikumpulkan ${formatDateTime(it)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (canOpen) {
                OutlinedButton(onClick = onOpen) {
                    Text(if (isOpen) "Lanjutkan" else "Lihat")
                }
            }
        }
    }
}

@Composable
private fun AttemptStatusChip(status: QuizAttemptStatus) {
    val (label, color) = when (status) {
        QuizAttemptStatus.IN_PROGRESS -> "Sedang dikerjakan" to LmsColors.Warning
        QuizAttemptStatus.SUBMITTED -> "Menunggu nilai" to LmsColors.Info
        QuizAttemptStatus.GRADED -> "Dinilai" to LmsColors.Success
        QuizAttemptStatus.LOCKED -> "Terkunci" to LmsColors.Danger
        QuizAttemptStatus.UNKNOWN -> "Status lain" to LmsColors.Muted
    }
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

@Composable
private fun TeacherNotice() {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle("Percobaan Siswa")
        Text(
            text = "Sebagai pengajar, Anda tidak dapat mengerjakan kuis ini.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun NoticeBanner(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(LmsColors.Warning.copy(alpha = 0.10f))
            .padding(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = Icons.Filled.Info,
            contentDescription = null,
            tint = LmsColors.Warning,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.size(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
    )
}
