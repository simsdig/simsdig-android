package com.android.feature.cbt.ui.examdetail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Secondary500
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.cbt.domain.model.ExamAttemptStatus
import com.android.feature.cbt.domain.model.ExamCameraMode
import com.android.feature.cbt.domain.model.ExamDetail
import com.android.feature.cbt.domain.model.ExamDisplayStatus
import com.android.feature.cbt.ui.components.CbtErrorState
import com.android.feature.cbt.ui.components.ExamListSection
import com.android.feature.cbt.ui.components.ExamStatusVisual
import com.android.feature.cbt.ui.components.IntegrityRecheckButton
import com.android.feature.cbt.ui.components.LocationSettingsButton
import com.android.feature.cbt.ui.components.StatusPill
import com.android.feature.cbt.ui.components.examListSection
import com.android.feature.cbt.ui.components.examStatusVisual
import com.android.feature.cbt.ui.components.rememberLocationEnabledState
import com.android.feature.cbt.ui.util.ExamDateUtils
import com.android.core.question.ui.QuestionRichContent

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamDetailContent(
    uiState: ExamDetailUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onRefresh: () -> Unit,
    onPrimaryAction: () -> Unit,
    onRecheckIntegrity: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        containerColor = BackgroundDefaultLight,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Detail Ujian",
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
        // In the Scaffold's own bottomBar slot rather than stacked inside the content column: the
        // slot reaches the screen edge, so the bar's surface paints behind the navigation bar
        // instead of leaving a strip of page background under it. The bar lifts its own content off
        // the gesture area (`navigationBarsPadding`), matching AttendanceActionBar. Emitting nothing
        // while the exam is still loading keeps the bottom inset on the loading/error states.
        bottomBar = {
            if (uiState.exam != null) {
                ExamDetailActionBar(
                    uiState = uiState,
                    onPrimaryAction = onPrimaryAction,
                    onRecheckIntegrity = onRecheckIntegrity,
                )
            }
        },
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = uiState.refreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when {
                uiState.isLoading && uiState.exam == null -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = Primary)
                }

                uiState.error != null && uiState.exam == null -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CbtErrorState(message = uiState.error, onRetry = onRetry)
                }

                uiState.exam != null -> ExamDetailBody(
                    exam = uiState.exam,
                    displayStatus = uiState.displayStatus,
                    attemptStatus = uiState.attemptStatus,
                )

                else -> Unit
            }
        }
    }
}

@Composable
private fun ExamDetailBody(
    exam: ExamDetail,
    displayStatus: ExamDisplayStatus,
    attemptStatus: ExamAttemptStatus?,
    modifier: Modifier = Modifier,
) {
    val visual = examStatusVisual(displayStatus, attemptStatus)
    val section = examListSection(displayStatus, attemptStatus)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Dimens.CONTENT_HORIZONTAL_PADDING, vertical = Dimens.CONTENT_VERTICAL_PADDING)
            // One cap for the whole briefing column: the hero, the instructions and the info cards
            // are read top to bottom as a single column, and a stat strip whose three cells sit a
            // tablet's width apart stops reading as one row of facts.
            .contentWidth(),
        verticalArrangement = Arrangement.spacedBy(Dimens.SECTION_SPACING),
    ) {
        ExamTicketHero(exam = exam, visual = visual, section = section)

        if (exam.description != null) {
            InfoCard(title = "Instruksi", icon = Icons.Filled.Description) {
                Text(
                    text = QuestionRichContent.plainText(exam.description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondaryLight,
                )
            }
        }

        InfoCard(title = "Informasi Ujian", icon = Icons.Filled.Info) {
            if (exam.isScheduled && exam.openAt != null && exam.dueAt != null) {
                DetailInfoRow(
                    icon = Icons.Filled.Schedule,
                    label = "Jadwal",
                    value = "${ExamDateUtils.windowDateTime(exam.openAt)} — ${ExamDateUtils.windowDateTime(exam.dueAt)}",
                )
            }
            DetailInfoRow(
                icon = if (exam.showResults) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                label = "Hasil",
                value = if (exam.showResults) "Ditampilkan setelah dinilai" else "Tidak ditampilkan",
            )
            if (exam.requiresPasscode) {
                DetailInfoRow(icon = Icons.Filled.Lock, label = "Kode akses", value = "Diperlukan")
            }
        }

        if (exam.cameraMode != ExamCameraMode.OFF || exam.requireLocation || exam.enforceIntegrity) {
            InfoCard(title = "Pengawasan", icon = Icons.Filled.Shield) {
                if (exam.cameraMode != ExamCameraMode.OFF) {
                    DetailInfoRow(
                        icon = Icons.Filled.CameraAlt,
                        label = "Kamera",
                        value = if (exam.cameraMode == ExamCameraMode.MANDATORY) {
                            "Wajib aktif selama ujian"
                        } else {
                            "Diaktifkan jika kamu mengizinkan"
                        },
                    )
                }
                if (exam.requireLocation) {
                    // Optional, and said so: CR-706 makes location advisory on every surface — the
                    // server never refuses a start for a missing fix, so neither may this card.
                    // The row stays even with the device's location off, because it is the only
                    // thing explaining the permission prompt and the only way back to the toggle;
                    // what it must not do is read like something standing between the student and
                    // their exam, so the refusal styling is gone with the gate that earned it.
                    val locationEnabled = rememberLocationEnabledState()
                    if (locationEnabled) {
                        DetailInfoRow(
                            icon = Icons.Filled.LocationOn,
                            label = "Lokasi (opsional)",
                            value = "Posisimu dilaporkan ke pengawas selama ujian",
                        )
                    } else {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            DetailInfoRow(
                                icon = Icons.Filled.LocationOn,
                                label = "Lokasi (opsional)",
                                value = "Perangkatmu sedang nonaktif — ujian tetap bisa dimulai",
                            )
                            Spacer(Modifier.height(6.dp))
                            LocationSettingsButton()
                        }
                    }
                }
                if (exam.enforceIntegrity) {
                    DetailInfoRow(
                        icon = Icons.Filled.Info,
                        label = "Keluar aplikasi",
                        value = "Maksimal ${exam.appSwitchLimit} kali, lalu ujian terkunci",
                    )
                    // Disclosed before the student commits to starting (AND-64/AND-65), so a
                    // refusal at the start button is never the first they hear of it.
                    DetailInfoRow(
                        icon = Icons.Filled.PhoneAndroid,
                        label = "Perangkat",
                        value = "Harus HP Android asli — bukan emulator dan tidak di-root. Matikan dulu " +
                            "Opsi Pengembang, USB/Wireless Debugging, aplikasi kendali jarak jauh, " +
                            "screen mirroring, dan perekaman layar.",
                    )
                }
            }
        }
    }
}

/**
 * The screen's opening thesis, framed like the "kartu ujian" every student already recognizes:
 * status + title up top, a torn-stub divider, then the at-a-glance facts (duration/questions/
 * passing score) laid out like a ticket stub instead of being buried further down as plain rows.
 */
@Composable
private fun ExamTicketHero(
    exam: ExamDetail,
    visual: ExamStatusVisual,
    section: ExamListSection,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(visual.color.copy(alpha = 0.07f))
            .border(BorderStroke(1.dp, visual.color.copy(alpha = 0.28f)), RoundedCornerShape(24.dp))
            .padding(20.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            StatusPill(label = visual.label, color = visual.color)
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(visual.color.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = section.icon,
                    contentDescription = null,
                    tint = visual.color,
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        Text(
            text = exam.title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = TextPrimaryLight,
        )
        Spacer(Modifier.height(6.dp))
        DetailMetaRow(icon = Icons.Filled.Person, text = "${exam.subjectName} • ${exam.ownerName}")

        Spacer(Modifier.height(18.dp))
        TicketDivider(color = visual.color.copy(alpha = 0.35f))
        Spacer(Modifier.height(16.dp))

        ExamStatStrip(exam = exam)
    }
}

private data class StatCellData(val icon: ImageVector, val value: String, val label: String)

@Composable
private fun ExamStatStrip(exam: ExamDetail, modifier: Modifier = Modifier) {
    val stats = buildList {
        add(
            StatCellData(
                icon = Icons.Filled.Timer,
                value = exam.durationMinutes?.toString() ?: "∞",
                label = if (exam.durationMinutes != null) "Menit" else "Tanpa Batas",
            ),
        )
        add(
            StatCellData(
                icon = Icons.AutoMirrored.Filled.HelpOutline,
                value = "${exam.questionLimit ?: exam.questionCount}",
                label = if (exam.questionLimit != null && exam.questionLimit != exam.questionCount) {
                    "dari ${exam.questionCount} Soal"
                } else {
                    "Soal"
                },
            ),
        )
        if (exam.passingScore != null) {
            add(StatCellData(icon = Icons.Filled.CheckCircle, value = "${exam.passingScore}", label = "Nilai Lulus"))
        }
    }

    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        stats.forEachIndexed { index, stat ->
            if (index > 0) {
                Box(modifier = Modifier.width(1.dp).height(32.dp).background(DividerLight))
            }
            StatCell(data = stat, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun StatCell(data: StatCellData, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(imageVector = data.icon, contentDescription = null, tint = TextSecondaryLight, modifier = Modifier.size(16.dp))
        Spacer(Modifier.height(4.dp))
        Text(text = data.value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TextPrimaryLight)
        Text(
            text = data.label,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondaryLight,
            textAlign = TextAlign.Center,
        )
    }
}

/** The hero's "torn stub" seam between the briefing header and the at-a-glance facts below it. */
@Composable
private fun TicketDivider(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxWidth().height(1.dp)) {
        drawLine(
            color = color,
            start = Offset(0f, size.height / 2f),
            end = Offset(size.width, size.height / 2f),
            strokeWidth = 2.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx()), 0f),
        )
    }
}

@Composable
private fun InfoCard(title: String, icon: ImageVector, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Dimens.CARD_CORNER_RADIUS),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, DividerLight),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(imageVector = icon, contentDescription = null, tint = TextSecondaryLight, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimaryLight,
                )
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun DetailInfoRow(icon: ImageVector, label: String, value: String, valueColor: Color = TextPrimaryLight) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = Secondary500, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextSecondaryLight)
            Text(text = value, style = MaterialTheme.typography.bodyMedium, color = valueColor)
        }
    }
}

@Composable
private fun DetailMetaRow(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(imageVector = icon, contentDescription = null, tint = TextSecondaryLight, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(text = text, style = MaterialTheme.typography.bodyMedium, color = TextSecondaryLight)
    }
}

/** A compact icon+text note, used by the action bar for the blocked-state explanation and the
 *  start-error message so both read as the same "here's what's going on" idiom. */
@Composable
private fun NoteBox(icon: ImageVector, color: Color, text: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.INPUT_CORNER_RADIUS))
            .background(color.copy(alpha = 0.08f))
            .padding(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(text = text, style = MaterialTheme.typography.bodySmall, color = TextSecondaryLight, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun ExamDetailActionBar(
    uiState: ExamDetailUiState,
    onPrimaryAction: () -> Unit,
    onRecheckIntegrity: () -> Unit,
) {
    Surface(color = BackgroundPaperLight, shadowElevation = 8.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = Dimens.CONTENT_HORIZONTAL_PADDING, vertical = 16.dp)
                // Inside the Surface, so the bar itself still reaches both edges and paints behind
                // the navigation bar while "Mulai Ujian" stays a button rather than a full-width
                // band. Same cap as the briefing column above it, so the two line up.
                .contentWidth(),
        ) {
            if (uiState.startError != null) {
                NoteBox(icon = Icons.Filled.ErrorOutline, color = Error, text = uiState.startError)
                if (uiState.integrityRecheckable) {
                    Spacer(Modifier.height(8.dp))
                    IntegrityRecheckButton(onClick = onRecheckIntegrity, enabled = !uiState.starting)
                }
                Spacer(Modifier.height(10.dp))
            }

            val blockedMessage = uiState.blockedMessage
            if (blockedMessage != null) {
                NoteBox(icon = Icons.Filled.Info, color = Secondary500, text = blockedMessage)
                return@Column
            }

            val action = uiState.primaryAction ?: return@Column
            val (label, icon) = when (action) {
                ExamDetailAction.RESUME -> "Lanjutkan Ujian" to Icons.AutoMirrored.Filled.ArrowForward
                ExamDetailAction.VIEW_RESULT -> "Lihat Hasil" to Icons.Filled.Visibility
                ExamDetailAction.START -> "Mulai Ujian" to Icons.Filled.PlayArrow
            }

            Button(
                onClick = onPrimaryAction,
                enabled = !uiState.starting,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Primary),
            ) {
                if (uiState.starting) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(text = label, fontFamily = CustomFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                }
            }
        }
    }
}
