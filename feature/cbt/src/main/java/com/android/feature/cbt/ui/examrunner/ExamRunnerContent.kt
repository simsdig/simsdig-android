package com.android.feature.cbt.ui.examrunner

import com.android.core.designsystem.theme.BorderRadius
import com.android.core.designsystem.components.zoom.ImageViewerHost
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TimerOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.theme.BackgroundBodySolid
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Secondary500
import com.android.core.designsystem.theme.Success500
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.Warning700
import com.android.core.question.model.AnswerResponse
import com.android.core.question.model.Question
import com.android.core.question.model.QuestionType
import com.android.core.question.model.emptyResponseFor
import com.android.core.question.ui.QuestionAnswerField
import com.android.feature.cbt.ui.components.CbtEmptyState
import com.android.feature.cbt.ui.components.CbtErrorState
import com.android.feature.cbt.ui.components.DeveloperOptionsButton
import com.android.core.question.ui.QuestionRichText
import com.android.feature.cbt.ui.util.ExamDateUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamRunnerContent(
    uiState: ExamRunnerUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onJumpToQuestion: (Int) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onFinish: () -> Unit,
    onRetryHandIn: () -> Unit,
    onResponseChange: (questionId: String, AnswerResponse) -> Unit,
    onOpenDeveloperOptions: () -> Unit,
    modifier: Modifier = Modifier,
    onRequestPin: () -> Unit = {},
    onContinueWithoutPin: () -> Unit = {},
) {
    var showNavigator by remember { mutableStateOf(false) }
    val showProgress = !uiState.isLoading && uiState.error == null && uiState.questions.isNotEmpty()

    ImageViewerHost(
        overlay = if (!uiState.isLoading && uiState.error == null) {
            {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(BorderRadius.full))
                        .background(MaterialTheme.colorScheme.surface),
                ) { ExamTimerBadge(uiState = uiState) }
            }
        } else {
            null
        },
    ) {
        Scaffold(
            modifier = modifier,
            containerColor = BackgroundDefaultLight,
            topBar = {
                Column {
                    TopAppBar(
                        title = {
                            Text(
                                text = if (uiState.questions.isEmpty()) {
                                    "Mengerjakan Ujian"
                                } else {
                                    "Soal ${uiState.currentIndex + 1} dari ${uiState.questions.size}"
                                },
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
                        actions = {
                            if (!uiState.isLoading && uiState.error == null) {
                                ExamTimerBadge(uiState = uiState, modifier = Modifier.padding(end = 12.dp))
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundPaperLight),
                    )
                    if (showProgress) {
                        val progress by animateFloatAsState(
                            targetValue = uiState.answeredCount.toFloat() / uiState.questions.size.toFloat(),
                            animationSpec = tween(300),
                            label = "answerProgress",
                        )
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth().height(3.dp),
                            color = Primary,
                            trackColor = DividerLight,
                            strokeCap = StrokeCap.Butt,
                            drawStopIndicator = {},
                        )
                    }
                }
            },
        ) { innerPadding ->
            val question = uiState.currentQuestion
            Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (uiState.isHandInPending) HandInPanel(uiState = uiState, onRetry = onRetryHandIn)
                when {
                    uiState.isLoading -> Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Primary)
                    }

                    uiState.error != null -> Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CbtErrorState(message = uiState.error, onRetry = onRetry)
                    }

                    question != null && uiState.needsPin ->
                        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            PinRequiredPanel(
                                canWaive = uiState.canWaivePin,
                                onRequestPin = onRequestPin,
                                onContinueWithoutPin = onContinueWithoutPin,
                            )
                        }

                    question != null -> {
                        Box(modifier = Modifier.weight(1f)) {
                            RunnerBody(
                                uiState = uiState,
                                question = question,
                                response = uiState.answers[question.id] ?: emptyResponseFor(question.type),
                                enabled = !uiState.isLocked,
                                onResponseChange = { onResponseChange(question.id, it) },
                                onShowNavigator = { showNavigator = true },
                                onOpenDeveloperOptions = onOpenDeveloperOptions,
                            )
                            SaveStatusPill(
                                uiState = uiState,
                                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp),
                            )
                        }
                        RunnerNavigationBar(
                            canGoPrevious = uiState.currentIndex > 0,
                            canGoNext = uiState.currentIndex < uiState.questions.lastIndex,
                            isLastQuestion = uiState.currentIndex == uiState.questions.lastIndex,
                            canFinish = uiState.canFinish,
                            isSubmitting = uiState.isSubmitting,
                            onPrevious = onPrevious,
                            onNext = onNext,
                            onFinish = onFinish,
                        )
                    }

                    else -> Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CbtEmptyState(
                            icon = Icons.AutoMirrored.Filled.HelpOutline,
                            title = "Tidak ada soal",
                            message = "Ujian ini belum memiliki soal untuk dikerjakan.",
                        )
                    }
                }
            }
        }
    }

    if (showNavigator && !uiState.needsPin) {
        ExamNavigatorSheet(
            uiState = uiState,
            onDismiss = { showNavigator = false },
            onJumpToQuestion = {
                onJumpToQuestion(it)
                showNavigator = false
            },
            onFinish = {
                showNavigator = false
                onFinish()
            },
        )
    }
}

/** Stays above the question, so scrolling never hides that the exam is not handed in yet (SG-770). */
@Composable
private fun HandInPanel(uiState: ExamRunnerUiState, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Error.copy(alpha = 0.10f))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Dimens.CONTENT_HORIZONTAL_PADDING, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (uiState.isSubmitting) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Error, strokeWidth = 2.dp)
            } else {
                Icon(
                    imageVector = Icons.Filled.ErrorOutline,
                    contentDescription = null,
                    tint = Error,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
                Text(
                    text = uiState.handInTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Error,
                )
                Text(text = uiState.handInMessage, style = MaterialTheme.typography.bodySmall, color = TextPrimaryLight)
            }
        }
        if (uiState.submitError != null) {
            Button(
                onClick = onRetry,
                enabled = !uiState.isSubmitting,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Primary),
            ) {
                Text(text = "Coba lagi", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** Covers the questions while the exam enforces integrity and the app is not pinned (SG-479). */
@Composable
private fun PinRequiredPanel(
    canWaive: Boolean,
    onRequestPin: () -> Unit,
    onContinueWithoutPin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(imageVector = Icons.Filled.LockOpen, contentDescription = null, tint = Warning700, modifier = Modifier.size(40.dp))
        Text(
            text = "Sematkan aplikasi untuk mengerjakan ujian",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = TextPrimaryLight,
        )
        Text(
            text = "Ujian ini mewajibkan aplikasi disematkan agar notifikasi dan aplikasi lain tidak bisa dibuka. " +
                "Ketuk tombol di bawah, lalu pilih \"Sematkan\" pada dialog yang muncul. Waktu ujian tetap berjalan.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondaryLight,
        )
        Text(
            text = "Jika dialog tidak muncul, aktifkan \"Sematkan aplikasi\" di Pengaturan (biasanya di menu Keamanan), lalu coba lagi.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondaryLight,
        )
        Button(
            onClick = onRequestPin,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Primary),
        ) {
            Text(text = "Sematkan aplikasi", fontWeight = FontWeight.SemiBold)
        }
        if (canWaive) {
            OutlinedButton(onClick = onContinueWithoutPin, modifier = Modifier.fillMaxWidth()) {
                Text(text = "Perangkat tidak mendukung? Lanjutkan tanpa sematan", color = TextSecondaryLight)
            }
            Text(
                text = "Tanpa sematan, setiap keluar dari aplikasi tetap tercatat sebagai pelanggaran.",
                style = MaterialTheme.typography.bodySmall,
                color = Warning700,
            )
        }
    }
}

@Composable
private fun ExamTimerBadge(uiState: ExamRunnerUiState, modifier: Modifier = Modifier) {
    val (icon, label, color) = when {
        uiState.isTimeUp -> Triple(Icons.Filled.Lock, "Waktu habis", Error)
        uiState.isUnscheduled -> Triple(Icons.Filled.TimerOff, "Tidak dibatasi waktu", Secondary500)
        else -> {
            val seconds = uiState.remainingSeconds ?: 0
            val urgency = when {
                seconds <= 60 -> Error
                seconds <= 300 -> Warning700
                else -> Success500
            }
            Triple(Icons.Filled.Timer, ExamDateUtils.remainingTime(seconds), urgency)
        }
    }
    val fraction = uiState.timerFraction
    val animatedFraction by animateFloatAsState(targetValue = fraction ?: 1f, label = "timerRing")

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        if (fraction != null) {
            Box(modifier = Modifier.size(16.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    progress = { animatedFraction },
                    modifier = Modifier.size(16.dp),
                    color = color,
                    trackColor = color.copy(alpha = 0.22f),
                    strokeWidth = 2.dp,
                    strokeCap = StrokeCap.Round,
                )
            }
        } else {
            Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.width(6.dp))
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = color, fontWeight = FontWeight.SemiBold)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExamNavigatorSheet(
    uiState: ExamRunnerUiState,
    onDismiss: () -> Unit,
    onJumpToQuestion: (Int) -> Unit,
    onFinish: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = BackgroundBodySolid,
        sheetState = rememberModalBottomSheetState(),
    ) {
        Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp)) {
            Text(
                text = "Navigasi Soal",
                style = MaterialTheme.typography.titleLarge,
                fontFamily = CustomFontFamily,
                fontWeight = FontWeight.Bold,
                color = TextPrimaryLight,
            )
            Text(
                text = "${uiState.answeredCount} dari ${uiState.questions.size} soal sudah dijawab",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondaryLight,
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                LegendDot(color = Success500, label = "Terjawab")
                LegendDot(color = Primary, label = "Sedang dibuka")
                LegendDot(color = Color.Transparent, borderColor = DividerLight, label = "Belum")
            }
            Spacer(Modifier.height(16.dp))
            LazyVerticalGrid(
                columns = GridCells.Fixed(5),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.heightIn(max = 320.dp),
            ) {
                items(uiState.questions.size) { index ->
                    val question = uiState.questions[index]
                    val answered = uiState.isAnswered(question)
                    QuestionChip(
                        number = index + 1,
                        isCurrent = index == uiState.currentIndex,
                        isAnswered = answered,
                        onClick = { onJumpToQuestion(index) },
                        size = 44.dp,
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = onFinish,
                enabled = uiState.canFinish,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Primary),
            ) {
                if (uiState.isSubmitting) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    Icon(imageVector = Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(text = "Selesai Ujian", fontFamily = CustomFontFamily, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String, borderColor: Color = Color.Transparent) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
                .border(width = 1.dp, color = borderColor, shape = CircleShape),
        )
        Spacer(Modifier.width(6.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextSecondaryLight)
    }
}

@Composable
private fun QuestionChip(
    number: Int,
    isCurrent: Boolean,
    isAnswered: Boolean,
    onClick: () -> Unit,
    size: Dp = 36.dp,
) {
    val background = when {
        isCurrent -> Primary
        isAnswered -> Success500.copy(alpha = 0.16f)
        else -> Color.Transparent
    }
    val contentColor = when {
        isCurrent -> Color.White
        isAnswered -> Success500
        else -> TextSecondaryLight
    }
    val borderColor = if (isCurrent || isAnswered) Color.Transparent else DividerLight

    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(background)
            .border(width = 1.dp, color = borderColor, shape = CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "$number",
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

private fun QuestionType.label(): String = when (this) {
    QuestionType.MULTIPLE_CHOICE -> "Pilihan Ganda"
    QuestionType.MULTIPLE_ANSWER -> "Pilihan Ganda Kompleks"
    QuestionType.TRUE_FALSE -> "Benar / Salah"
    QuestionType.SHORT_ANSWER -> "Isian Singkat"
    QuestionType.MATCHING -> "Menjodohkan"
    QuestionType.ORDERING -> "Mengurutkan"
    QuestionType.FILL_BLANK -> "Isian Rumpang"
    QuestionType.NUMERIC -> "Isian Angka"
    QuestionType.ESSAY -> "Esai"
}

@Composable
private fun RunnerBody(
    uiState: ExamRunnerUiState,
    question: Question,
    response: AnswerResponse,
    enabled: Boolean,
    onResponseChange: (AnswerResponse) -> Unit,
    onShowNavigator: () -> Unit,
    onOpenDeveloperOptions: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Dimens.CONTENT_HORIZONTAL_PADDING, vertical = Dimens.CONTENT_VERTICAL_PADDING),
        verticalArrangement = Arrangement.spacedBy(Dimens.SECTION_SPACING),
    ) {
        if (uiState.isLocked && !uiState.isSubmitting && !uiState.isHandInPending) {
            val integrityBlockMessage = uiState.integrityBlockMessage
            val (lockIcon, lockColor, lockMessage) = when {
                uiState.isAppSwitchLocked -> Triple(
                    Icons.Filled.Lock,
                    Error,
                    "Ujian dikunci karena kamu melebihi batas keluar dari aplikasi. Hubungi pengawas ujian untuk membuka kembali.",
                )
                integrityBlockMessage != null -> Triple(Icons.Filled.Lock, Error, integrityBlockMessage)
                uiState.isMockLocationBlocked -> Triple(
                    Icons.Filled.LocationOff,
                    Error,
                    "Lokasi palsu terdeteksi, ujian dihentikan. Matikan aplikasi lokasi palsu lalu hubungi pengawas. " +
                        "Ketuk \"Selesai Ujian\" untuk mengumpulkan jawaban yang sudah tersimpan.",
                )
                uiState.isSubmitted -> Triple(Icons.Filled.CheckCircle, Success500, "Ujian sudah kamu selesaikan.")
                uiState.isTimeUp -> Triple(Icons.Filled.Lock, Error, "Waktu ujian telah habis. Jawaban tidak bisa diubah lagi.")
                uiState.autosaveBlocked -> Triple(
                    Icons.Filled.Lock,
                    Error,
                    "Ujian ini sudah tidak menerima jawaban baru. Ketuk \"Selesai Ujian\" untuk mengakhiri.",
                )
                else -> Triple(Icons.Filled.Lock, Error, "Ujian ini sudah tidak dapat dikerjakan.")
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.INPUT_CORNER_RADIUS))
                    .background(lockColor.copy(alpha = 0.10f))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(imageVector = lockIcon, contentDescription = null, tint = lockColor, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(text = lockMessage, style = MaterialTheme.typography.bodySmall, color = lockColor)
            }
            if (uiState.offersDeveloperOptions) {
                DeveloperOptionsButton(onClick = onOpenDeveloperOptions)
            }
        }

        if (uiState.integrityActive) {
            ExamIntegrityBanner(uiState = uiState)
        }

        Row(
            modifier = Modifier.fillMaxWidth().clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onShowNavigator,
            ),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${uiState.answeredCount} dari ${uiState.questions.size} terjawab",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondaryLight,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Lihat semua soal",
                    style = MaterialTheme.typography.labelMedium,
                    color = Primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Icon(
                    imageVector = Icons.Filled.GridView,
                    contentDescription = null,
                    tint = Primary,
                    modifier = Modifier.padding(start = 4.dp).size(14.dp),
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Dimens.CARD_CORNER_RADIUS))
                .background(BackgroundPaperLight)
                .border(width = 1.dp, color = DividerLight, shape = RoundedCornerShape(Dimens.CARD_CORNER_RADIUS))
                .padding(Dimens.CONTENT_HORIZONTAL_PADDING),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = question.type.label(),
                style = MaterialTheme.typography.labelSmall,
                color = Primary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Primary.copy(alpha = 0.10f))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
            QuestionRichText(
                html = question.text,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                zoomableImages = true,
            )
            QuestionAnswerField(
                question = question,
                response = response,
                enabled = enabled,
                onResponseChange = onResponseChange,
            )
        }
    }
}

/** `startLockTask()` is a true lock only on a managed device; elsewhere it is screen pinning the student can leave, so the tier is read back and described honestly. */
@Composable
private fun ExamIntegrityBanner(uiState: ExamRunnerUiState, modifier: Modifier = Modifier) {
    val (icon, color, lockLine) = when (uiState.lockTier) {
        ExamLockTier.LOCKED -> Triple(
            Icons.Filled.Lock,
            Success500,
            "Aplikasi terkunci penuh — kamu tidak bisa keluar dari aplikasi sampai ujian selesai.",
        )
        ExamLockTier.PINNED -> Triple(
            Icons.Filled.LockOpen,
            Warning700,
            "Aplikasi disematkan, tapi kamu tetap bisa keluar lewat gestur sistem. Setiap keluar tercatat sebagai pelanggaran.",
        )
        ExamLockTier.NONE -> Triple(
            Icons.Filled.ErrorOutline,
            Warning700,
            "Perangkat ini tidak mendukung penguncian aplikasi. Setiap keluar dari aplikasi tercatat sebagai pelanggaran.",
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.INPUT_CORNER_RADIUS))
            .background(color.copy(alpha = 0.08f))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Mode ujian aktif",
                style = MaterialTheme.typography.labelLarge,
                color = color,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Text(text = lockLine, style = MaterialTheme.typography.bodySmall, color = TextSecondaryLight)
        Text(
            text = "Tangkapan layar dan rekaman layar dinonaktifkan selama ujian.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondaryLight,
        )
        if (uiState.appSwitchLimit > 0) {
            Text(
                text = "Keluar aplikasi: ${uiState.appSwitchCount} dari ${uiState.appSwitchLimit} " +
                    "(ujian terkunci setelah batas ini).",
                style = MaterialTheme.typography.bodySmall,
                color = if (uiState.appSwitchCount > 0) Warning700 else TextSecondaryLight,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun SaveStatusPill(uiState: ExamRunnerUiState, modifier: Modifier = Modifier) {
    val hasError = uiState.saveError != null
    AnimatedVisibility(
        visible = !uiState.isLocked && (uiState.isSaving || hasError),
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        val color = if (hasError) Error else TextSecondaryLight
        val shape = RoundedCornerShape(999.dp)
        Row(
            modifier = Modifier
                .clip(shape)
                .background(BackgroundPaperLight)
                .border(width = 1.dp, color = DividerLight, shape = shape)
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (hasError) {
                Icon(
                    imageVector = Icons.Filled.ErrorOutline,
                    contentDescription = null,
                    tint = Error,
                    modifier = Modifier.size(14.dp),
                )
            } else {
                CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 1.5.dp, color = color)
            }
            Spacer(Modifier.width(6.dp))
            Text(
                text = uiState.saveError ?: "Menyimpan jawaban...",
                style = MaterialTheme.typography.labelSmall,
                color = color,
            )
        }
    }
}

@Composable
private fun RunnerNavigationBar(
    canGoPrevious: Boolean,
    canGoNext: Boolean,
    isLastQuestion: Boolean,
    canFinish: Boolean,
    isSubmitting: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onFinish: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(BackgroundPaperLight)
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        OutlinedButton(
            onClick = onPrevious,
            enabled = canGoPrevious,
            modifier = Modifier.weight(1f).height(52.dp),
        ) {
            Icon(imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(text = "Sebelumnya", fontFamily = CustomFontFamily, fontWeight = FontWeight.SemiBold)
        }
        if (isLastQuestion) {
            Button(
                onClick = onFinish,
                enabled = canFinish,
                modifier = Modifier.weight(1f).height(52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Primary),
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    Icon(imageVector = Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(text = "Selesai Ujian", fontFamily = CustomFontFamily, fontWeight = FontWeight.SemiBold)
                }
            }
        } else {
            Button(
                onClick = onNext,
                enabled = canGoNext,
                modifier = Modifier.weight(1f).height(52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Primary),
            ) {
                Text(text = "Selanjutnya", fontFamily = CustomFontFamily, fontWeight = FontWeight.SemiBold)
                Icon(imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
    }
}
