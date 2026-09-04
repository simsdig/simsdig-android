package com.android.feature.cbt.ui.examrunner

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
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.adaptive.WindowWidth
import com.android.core.designsystem.adaptive.columns
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.adaptive.rememberWindowWidth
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
import com.android.core.question.model.isAnswered
import com.android.core.question.ui.QuestionAnswerField
import com.android.feature.cbt.ui.components.CbtEmptyState
import com.android.feature.cbt.ui.components.CbtErrorState
import com.android.core.question.ui.QuestionRichText
import com.android.feature.cbt.ui.util.ExamDateUtils

/**
 * How wide the question navigator gets when it sits beside the question instead of inside the bottom
 * sheet. Enough for the five-across palette the student already knows from the sheet (5 × 44dp chips
 * with 10dp gaps, inside 20dp of padding) with the legend stacked under the heading; wider than that
 * and it starts taking width the question needs more.
 */
private val NAVIGATOR_PANE_WIDTH = 320.dp

/** Chips across the navigator pane — the same five as the phone's sheet, which is what fits. */
private const val NAVIGATOR_PANE_COLUMNS = 5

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
    onResponseChange: (questionId: String, AnswerResponse) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showNavigator by remember { mutableStateOf(false) }
    val showProgress = !uiState.isLoading && uiState.error == null && uiState.questions.isNotEmpty()

    // The one screen in the app where a wide window changes the layout rather than only bounding it:
    // with 840dp or more the navigator stops being a sheet the student has to open and becomes a
    // pane beside the question, so "where am I in the paper" is answered without leaving the
    // question. Held back to EXPANDED on purpose — split at the 600dp low edge of MEDIUM the
    // question column would end up narrower than a phone's, which is worse than stacking.
    val windowWidth = rememberWindowWidth()
    val twoPane = windowWidth == WindowWidth.EXPANDED
    // A window that grows into two panes while the sheet is open (a fold opening, a split-screen
    // drag) would otherwise leave the sheet covering a navigator that is already on screen.
    LaunchedEffect(twoPane) { if (twoPane) showNavigator = false }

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
            when {
                uiState.isLoading -> Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Primary)
                }

                uiState.error != null -> Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CbtErrorState(message = uiState.error, onRetry = onRetry)
                }

                question != null -> RunnerLayout(
                    uiState = uiState,
                    question = question,
                    twoPane = twoPane,
                    onShowNavigator = { showNavigator = true },
                    onJumpToQuestion = onJumpToQuestion,
                    onPrevious = onPrevious,
                    onNext = onNext,
                    onFinish = onFinish,
                    onResponseChange = { onResponseChange(question.id, it) },
                )

                // Loaded successfully but the attempt has no questions (e.g. the exam's question
                // bank was emptied after the student's questions were frozen onto the attempt).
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

    if (showNavigator && !twoPane) {
        ExamNavigatorSheet(
            uiState = uiState,
            // Already five across on a phone, so the defaults' 10 / 15 would be far too dense — the
            // sheet only ever renders below EXPANDED, hence the same count for both tablet buckets.
            columns = windowWidth.columns(compact = 5, medium = 8, expanded = 8),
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

/**
 * The question, its navigation bar, and — at [twoPane] — the navigator pane beside them.
 *
 * At compact and medium widths this is exactly what it has always been: the scrolling question with
 * the previous/next bar under it, and the navigator behind the "Lihat semua soal" sheet. At
 * [twoPane] the navigator is permanently on screen, so the sheet's own "Selesai Ujian" button goes
 * with it and the navigation bar carries finish instead — a student on question 3 of 40 has to be
 * able to hand in, and on a phone the sheet is what gives them that.
 */
@Composable
private fun ColumnScope.RunnerLayout(
    uiState: ExamRunnerUiState,
    question: Question,
    twoPane: Boolean,
    onShowNavigator: () -> Unit,
    onJumpToQuestion: (Int) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onFinish: () -> Unit,
    onResponseChange: (AnswerResponse) -> Unit,
) {
    val navigationBar: @Composable () -> Unit = {
        RunnerNavigationBar(
            canGoPrevious = uiState.currentIndex > 0,
            canGoNext = uiState.currentIndex < uiState.questions.lastIndex,
            isLastQuestion = uiState.currentIndex == uiState.questions.lastIndex,
            canFinish = uiState.canFinish,
            isSubmitting = uiState.isSubmitting,
            alwaysShowFinish = twoPane,
            onPrevious = onPrevious,
            onNext = onNext,
            onFinish = onFinish,
        )
    }
    val questionPane: @Composable (Modifier) -> Unit = { paneModifier ->
        Box(modifier = paneModifier) {
            RunnerBody(
                uiState = uiState,
                question = question,
                response = uiState.answers[question.id] ?: emptyResponseFor(question.type),
                enabled = !uiState.isLocked,
                onResponseChange = onResponseChange,
                // No affordance to open a navigator that is already on screen.
                onShowNavigator = onShowNavigator.takeIf { !twoPane },
            )
            // Floats over the content rather than sitting in the scrolling column: the
            // autosave status comes and goes on its own debounce, and inline it shoved
            // the question card down and back up while the student was reading it.
            SaveStatusPill(
                uiState = uiState,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp),
            )
        }
    }

    if (twoPane) {
        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                questionPane(Modifier.weight(1f))
                // Inside the question column, not across the whole window: previous/next/finish act
                // on the question, so they belong under it rather than under the navigator too.
                navigationBar()
            }
            VerticalDivider(color = DividerLight)
            ExamNavigatorPane(
                uiState = uiState,
                onJumpToQuestion = onJumpToQuestion,
                modifier = Modifier.width(NAVIGATOR_PANE_WIDTH).fillMaxHeight(),
            )
        }
    } else {
        questionPane(Modifier.weight(1f))
        navigationBar()
    }
}

/**
 * The countdown as a draining ring rather than a flat chip — the one place this screen spends its
 * visual budget, since the ring is a constant, ambient reminder of the one thing an exam runner is
 * actually about: time pressure. Color escalates the same way [CountdownChip] used to.
 */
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
    columns: Int,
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
            NavigatorHeading(uiState = uiState)
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                LegendDot(color = Success500, label = "Terjawab")
                LegendDot(color = Primary, label = "Sedang dibuka")
                LegendDot(color = Color.Transparent, borderColor = DividerLight, label = "Belum")
            }
            Spacer(Modifier.height(16.dp))
            NavigatorGrid(
                uiState = uiState,
                columns = columns,
                onJumpToQuestion = onJumpToQuestion,
                modifier = Modifier.heightIn(max = 320.dp),
            )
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

/**
 * The same navigator as [ExamNavigatorSheet], as a permanent sidebar for a window wide enough to
 * hold it (see `RunnerLayout`). No finish button of its own — that moved into the navigation bar
 * beside it, so there is exactly one on screen — and the legend stacks rather than running across,
 * because three dots with their labels do not fit in [NAVIGATOR_PANE_WIDTH] on one line.
 *
 * The chip grid takes the height left over instead of a fixed cap: a 40-question paper is what this
 * layout exists for, and it should scroll inside the pane rather than pushing the legend off it.
 */
@Composable
private fun ExamNavigatorPane(
    uiState: ExamRunnerUiState,
    onJumpToQuestion: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .background(BackgroundPaperLight)
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = Dimens.CONTENT_VERTICAL_PADDING),
    ) {
        NavigatorHeading(uiState = uiState)
        Spacer(Modifier.height(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            LegendDot(color = Success500, label = "Terjawab")
            LegendDot(color = Primary, label = "Sedang dibuka")
            LegendDot(color = Color.Transparent, borderColor = DividerLight, label = "Belum")
        }
        Spacer(Modifier.height(16.dp))
        NavigatorGrid(
            uiState = uiState,
            columns = NAVIGATOR_PANE_COLUMNS,
            onJumpToQuestion = onJumpToQuestion,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun NavigatorHeading(uiState: ExamRunnerUiState) {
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
}

@Composable
private fun NavigatorGrid(
    uiState: ExamRunnerUiState,
    columns: Int,
    onJumpToQuestion: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier,
    ) {
        items(uiState.questions.size) { index ->
            val question = uiState.questions[index]
            val answered = uiState.answers[question.id]?.isAnswered(question) == true
            QuestionChip(
                number = index + 1,
                isCurrent = index == uiState.currentIndex,
                isAnswered = answered,
                onClick = { onJumpToQuestion(index) },
                size = 44.dp,
            )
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

/** Indonesian label for the small type badge on the question card. */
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

/**
 * The scrolling question column: lock banner, integrity banner, the progress/navigator row, and the
 * question card itself.
 *
 * [onShowNavigator] is null when the navigator is already a pane beside this column, which drops the
 * "Lihat semua soal" affordance and the tap target with it; the answered count stays either way.
 *
 * The column is capped at [Dimens.MAX_CONTENT_WIDTH] and centred, so a landscape tablet reads the
 * stem and the options at the same measure a phone does instead of stretching a sentence across
 * 1200dp. A no-op at phone width, and it is the only cap in the chain — `QuestionAnswerField` bounds
 * individual short controls inside it, never the column.
 */
@Composable
private fun RunnerBody(
    uiState: ExamRunnerUiState,
    question: Question,
    response: AnswerResponse,
    enabled: Boolean,
    onResponseChange: (AnswerResponse) -> Unit,
    onShowNavigator: (() -> Unit)?,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Dimens.CONTENT_HORIZONTAL_PADDING, vertical = Dimens.CONTENT_VERTICAL_PADDING)
            .contentWidth(),
        verticalArrangement = Arrangement.spacedBy(Dimens.SECTION_SPACING),
    ) {
        // A submit in flight freezes answering but isn't a lock reason of its own: the question stays
        // on screen (the confirmation dialog is already showing its own progress) instead of being
        // swapped for a lock banner the student never asked to see.
        if (uiState.isLocked && !uiState.isSubmitting) {
            val (lockIcon, lockColor, lockMessage) = when {
                uiState.isAppSwitchLocked -> Triple(
                    Icons.Filled.Lock,
                    Error,
                    "Ujian dikunci karena kamu melebihi batas keluar dari aplikasi. Hubungi pengawas ujian untuk membuka kembali.",
                )
                // Client-side only (AND-64/AND-65), same as the mock-location block below: the
                // server records the violation as evidence but deliberately leaves the attempt
                // IN_PROGRESS, so the student is told how to fix it *and* how to hand in.
                uiState.integrityBlock != null -> Triple(
                    Icons.Filled.Lock,
                    Error,
                    uiState.integrityBlock.signal.message +
                        " Ketuk \"Selesai Ujian\" untuk mengumpulkan jawaban yang sudah tersimpan.",
                )
                // Client-side only (AND-59), so unlike the lock above the attempt is still open on
                // the server — hence the nudge to hand in rather than just "hubungi pengawas".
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
        }

        if (uiState.integrityActive) {
            ExamIntegrityBanner(uiState = uiState)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (onShowNavigator != null) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onShowNavigator,
                        )
                    } else {
                        Modifier
                    },
                ),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${uiState.answeredCount} dari ${uiState.questions.size} terjawab",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondaryLight,
            )
            if (onShowNavigator != null) {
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

/**
 * What the lockdown is actually doing right now (AND-59), shown only for exams that enforce
 * integrity. The point of it is honesty about the weakest link: `startLockTask()` gives a true
 * lock on a managed device and mere screen pinning — which the student can leave whenever they
 * like — on a personal one, and telling them the latter is a lock would be a lie they'd disprove
 * within a minute. So the tier is read back from the system and described as what it is, with the
 * detection-and-report line that does hold in every tier stated alongside it. Sits at the top of
 * the scrolling body rather than pinned to the chrome: it's read once, then scrolls away.
 */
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
            // The violation toast only fires at the moment of a switch; this is where a student who
            // missed it (or wants to know before risking one) can see where they stand.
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

/**
 * Autosave status, as a pill floating over the question instead of a row inside it — see the call
 * site for why. Fades rather than appearing outright, since it's ambient reassurance and not
 * something the student needs to look at: only a failure is worth reading, and that one stays up
 * until the next save succeeds.
 */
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

/**
 * Previous / next, with finish taking the next button's place on the last question — except when
 * [alwaysShowFinish], where finish is a third button that is there from question one because the
 * navigator pane no longer carries one (see `RunnerLayout`).
 */
@Composable
private fun RunnerNavigationBar(
    canGoPrevious: Boolean,
    canGoNext: Boolean,
    isLastQuestion: Boolean,
    canFinish: Boolean,
    isSubmitting: Boolean,
    alwaysShowFinish: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onFinish: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(BackgroundPaperLight)
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp)
            // After the background on purpose, the reverse of the usual order: the bar's surface is
            // chrome and has to reach the edges, while the buttons inside it are a bounded row —
            // a 52dp-tall button stretched to 1200dp reads as a banner, not as something to tap.
            .contentWidth(),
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
        if (isLastQuestion && !alwaysShowFinish) {
            RunnerFinishButton(
                canFinish = canFinish,
                isSubmitting = isSubmitting,
                onFinish = onFinish,
                modifier = Modifier.weight(1f),
            )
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
            if (alwaysShowFinish) {
                RunnerFinishButton(
                    canFinish = canFinish,
                    isSubmitting = isSubmitting,
                    onFinish = onFinish,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun RunnerFinishButton(
    canFinish: Boolean,
    isSubmitting: Boolean,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onFinish,
        enabled = canFinish,
        modifier = modifier.height(52.dp),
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
}
