package com.android.feature.letter.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.theme.BorderRadius
import com.android.core.designsystem.theme.LocalAppColors
import com.android.feature.letter.ui.components.ApprovalActionBar
import com.android.feature.letter.ui.components.ApprovalBarAction
import com.android.feature.letter.ui.components.ApprovalButtonStyle
import com.android.feature.letter.ui.components.ApprovalCheckIcon
import com.android.feature.letter.ui.components.ApprovalCloseIcon
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import com.android.feature.letter.domain.model.ApplicantProfile
import com.android.feature.letter.ui.components.NoteActionSheet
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
import com.android.core.designsystem.components.LoadingAnimation
import com.android.feature.letter.ui.components.LetterDetailsCard
import com.android.feature.letter.ui.components.LetterHistoryTimeline
import com.android.feature.letter.ui.components.LetterInfoCard
import com.android.feature.letter.ui.components.LetterPeopleCard
import com.android.feature.letter.ui.components.LetterRecipientsCard
import com.android.feature.letter.ui.components.SignedLetterCard
import com.android.feature.letter.ui.components.LetterTimePeriodCard
import com.android.feature.letter.domain.model.LetterType
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.letter.domain.model.LetterDetail
import java.time.ZoneId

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
    onDecisionClick: (RequestDecisionKind) -> Unit = {},
    onDismissDecision: () -> Unit = {},
    onSubmitDecision: (String) -> Unit = {},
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
        bottomBar = {
            if (uiState.hasDecisionActions) {
                DecisionBar(uiState, onDecisionClick)
            }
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
                        schoolZone = uiState.schoolZone,
                        requestAnswers = uiState.requestAnswers,
                        steps = uiState.steps,
                        returnedNotice = uiState.returnedNotice,
                        canRevise = uiState.canRevise,
                        onNavigateToRevise = onNavigateToRevise
                    )
                }

                uiState.error != null -> {
                    ErrorView(error = uiState.error)
                }
            }
        }
    }

    uiState.decisionSheet?.let { kind ->
        NoteActionSheet(
            title = kind.title,
            confirmLabel = kind.confirmLabel,
            noteRequired = kind.noteRequired,
            maxLength = REQUEST_NOTE_MAX_LENGTH,
            isSubmitting = uiState.isDeciding,
            destructive = kind == RequestDecisionKind.DECLINE,
            description = if (kind == RequestDecisionKind.APPROVE) {
                "Pengajuan akan disetujui dan pemohon diberi tahu."
            } else {
                "Pemohon akan menerima catatan ini sebagai alasan penolakan."
            },
            confirmIcon = if (kind == RequestDecisionKind.APPROVE) ApprovalCheckIcon else ApprovalCloseIcon,
            onSubmit = onSubmitDecision,
            onDismiss = onDismissDecision
        )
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
    schoolZone: ZoneId,
    requestAnswers: List<Pair<String, String>>,
    steps: List<RequestStep>,
    returnedNotice: ReturnedNotice?,
    canRevise: Boolean,
    onNavigateToRevise: (String) -> Unit
) {
    val stage = letter.stage
    val letterType = remember(letter.letterType) { mapLetterType(letter.letterType) }
    val formatDay = { date: String? -> formatDate(date, schoolZone) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {

        LetterInfoCard(
            subject = letter.subject ?: "Tanpa Subjek",
            letterNumber = letter.letterNumber ?: "-",
            letterType = letterType,
            stage = stage,
            approvalDate = letter.letterDate,
            formatDate = formatDay,
            typeLabel = letter.typeName
        )

        RequestStepperCard(steps)

        returnedNotice?.let { notice ->
            ReturnedCard(
                notice = notice,
                title = stage.label,
                onFix = if (canRevise) ({ letter.id?.let(onNavigateToRevise) }) else null,
            )
        }

        letter.appointment?.let { AppointmentCard(it) }

        letter.letterResult?.takeIf { it.isNotBlank() }?.let { key ->
            SignedLetterCard(
                title = "Surat",
                fileKey = key,
                validity = letter.validity,
                detail = listOfNotNull(
                    letter.letterNumber?.takeIf { it.isNotBlank() },
                    letter.letterDate?.takeIf { it.isNotBlank() }?.let(formatDay)
                ).joinToString(" \u00b7 "),
                invalidNote = INVALID_LETTER_NOTE
            )
        }

        letter.applicantProfile?.let { ApplicantProfileCard(it, letter.applicant?.name) }

        if (requestAnswers.isNotEmpty()) {
            RequestAnswersCard(answers = requestAnswers)
        }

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
                formatDate = formatDay,
                startTime = if (showTime) formatTime(letter.beginDate) else null,
                endTime = if (showTime) formatTime(letter.endDate) else null,
                isSingleDate = letterType == LetterType.EXIT_PERMIT
            )
        }

        LetterDetailsCard(
            reason = letter.reason,
            attachments = letter.attachments ?: emptyList(),
            attachmentLabel = letter::attachmentLabel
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
                formatTimestamp = ::formatTimestamp,
                fulfillment = letter.fulfillment,
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun InfoCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(Dimens.CARD_CORNER_RADIUS),
        shadowElevation = 1.dp,
        content = content
    )
}

@Composable
private fun ApplicantProfileCard(profile: ApplicantProfile, name: String?) {
    val colors = LocalAppColors.current
    InfoCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                text = "DATA PEMOHON",
                style = MaterialTheme.typography.labelSmall,
                letterSpacing = 1.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = name?.trim()?.take(1)?.uppercase() ?: "?",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Column {
                    Text(
                        text = name ?: "-",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                profile.nisn?.takeIf { it.isNotBlank() }?.let {
                    StatTile("NISN", it, MaterialTheme.colorScheme.onSurface, MaterialTheme.colorScheme.surfaceVariant, Modifier.weight(1f))
                }
                profile.className?.takeIf { it.isNotBlank() }?.let {
                    StatTile("Kelas", it, MaterialTheme.colorScheme.onSurface, MaterialTheme.colorScheme.surfaceVariant, Modifier.weight(1f))
                }
            }
            profile.violationPoints?.let { points ->
                // Shown whenever it is known and given the full width: the approver decides a Berkelakuan Baik on this number.
                val tone = if (points > 0) colors.errorText else colors.successText
                val fill = (if (points > 0) colors.error else colors.success).copy(alpha = 0.14f)
                StatTile("Poin pelanggaran", points.toString(), tone, fill, Modifier.fillMaxWidth(), emphasized = true)
            }
            val extras = listOfNotNull(
                profile.studentStatus?.takeIf { it.isNotBlank() }?.let { "Status murid" to studentStatusLabel(it) },
                profile.graduationYear?.let { "Tahun lulus" to it.toString() }
            )
            extras.forEach { (label, value) -> LabelValueRow(label, value) }
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    valueColor: Color,
    fill: Color,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false
) {
    Column(
        modifier = modifier
            .background(fill, RoundedCornerShape(BorderRadius.md))
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = if (emphasized) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun LabelValueRow(label: String, value: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.4f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.6f)
        )
    }
}

@Composable
private fun RequestAnswersCard(answers: List<Pair<String, String>>) {
    val rows = answers
    InfoCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "Isian Pengajuan",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            rows.forEachIndexed { index, (label, value) ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                LabelValueRow(label, value)
            }
        }
    }
}

@Composable
private fun DecisionBar(uiState: LetterDetailUiState, onClick: (RequestDecisionKind) -> Unit) {
    val primary = if (uiState.canApprove) {
        ApprovalBarAction(
            RequestDecisionKind.APPROVE, "Setujui", ApprovalCheckIcon, ApprovalButtonStyle.PRIMARY
        ) { onClick(RequestDecisionKind.APPROVE) }
    } else {
        null
    }
    val secondary = if (uiState.canDecline) {
        listOf(
            ApprovalBarAction(
                RequestDecisionKind.DECLINE, "Tolak", ApprovalCloseIcon, ApprovalButtonStyle.ERROR_OUTLINED
            ) { onClick(RequestDecisionKind.DECLINE) }
        )
    } else {
        emptyList()
    }
    ApprovalActionBar(
        primary = primary,
        secondary = secondary,
        isSubmitting = uiState.isDeciding,
        submittingId = uiState.decisionSheet
    )
}

@Composable
private fun ErrorView(error: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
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

/** Core's `Student.status`, read as the school says it; an unknown value is shown as sent. */
internal fun studentStatusLabel(raw: String): String = when (raw.uppercase()) {
    "ACTIVE" -> "Aktif"
    "GRADUATED" -> "Lulus"
    "TRANSFERRED", "MOVED_OUT", "TRANSFERRED_OUT" -> "Mutasi keluar"
    "DROPPED_OUT", "DROPOUT" -> "Keluar"
    "INACTIVE" -> "Tidak aktif"
    else -> raw
}
