package com.android.feature.cbt.ui.examdetail

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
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
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.android.feature.cbt.domain.model.ExamCameraMode
import com.android.feature.cbt.domain.model.ExamDetail
import com.android.feature.cbt.ui.components.CbtErrorState
import com.android.feature.cbt.ui.components.LocationSettingsButton
import com.android.feature.cbt.ui.components.rememberLocationEnabledState
import com.android.feature.cbt.ui.util.ExamDateUtils
import com.android.feature.cbt.ui.util.ExamRichTextUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamDetailContent(
    uiState: ExamDetailUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onPrimaryAction: () -> Unit,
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
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when {
                uiState.isLoading && uiState.exam == null -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = Primary)
                }

                uiState.error != null && uiState.exam == null -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    CbtErrorState(message = uiState.error, onRetry = onRetry)
                }

                uiState.exam != null -> {
                    Box(modifier = Modifier.weight(1f)) {
                        ExamDetailBody(exam = uiState.exam)
                    }
                    ExamDetailActionBar(uiState = uiState, onPrimaryAction = onPrimaryAction)
                }

                else -> Unit
            }
        }
    }
}

@Composable
private fun ExamDetailBody(exam: ExamDetail, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Dimens.CONTENT_HORIZONTAL_PADDING, vertical = Dimens.CONTENT_VERTICAL_PADDING),
        verticalArrangement = Arrangement.spacedBy(Dimens.SECTION_SPACING),
    ) {
        Column {
            Text(
                text = exam.title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = TextPrimaryLight,
            )
            Spacer(Modifier.height(6.dp))
            DetailMetaRow(icon = Icons.Filled.Person, text = "${exam.subjectName} • ${exam.ownerName}")
        }

        if (exam.description != null) {
            InfoCard(title = "Instruksi") {
                Text(
                    text = ExamRichTextUtils.plainText(exam.description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondaryLight,
                )
            }
        }

        InfoCard(title = "Informasi Ujian") {
            if (exam.isScheduled && exam.openAt != null && exam.dueAt != null) {
                DetailInfoRow(
                    icon = Icons.Filled.Schedule,
                    label = "Jadwal",
                    value = "${ExamDateUtils.windowDateTime(exam.openAt)} — ${ExamDateUtils.windowDateTime(exam.dueAt)}",
                )
            }
            DetailInfoRow(
                icon = Icons.Filled.Timer,
                label = "Durasi",
                value = exam.durationMinutes?.let { "$it menit" } ?: "Tidak dibatasi waktu",
            )
            DetailInfoRow(
                icon = Icons.AutoMirrored.Filled.HelpOutline,
                label = "Jumlah soal",
                value = exam.questionLimit?.takeIf { it != exam.questionCount }
                    ?.let { "$it dari ${exam.questionCount} soal" }
                    ?: "${exam.questionCount} soal",
            )
            if (exam.passingScore != null) {
                DetailInfoRow(
                    icon = Icons.Filled.CheckCircle,
                    label = "Nilai kelulusan",
                    value = "${exam.passingScore}",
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
            InfoCard(title = "Pengawasan") {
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
                    val locationEnabled = rememberLocationEnabledState()
                    DetailInfoRow(
                        icon = Icons.Filled.LocationOn,
                        label = "Lokasi",
                        value = if (locationEnabled) {
                            "Wajib diaktifkan sebelum bergabung"
                        } else {
                            "Lokasi perangkatmu sedang nonaktif"
                        },
                        valueColor = if (locationEnabled) TextPrimaryLight else Error,
                    )
                    if (!locationEnabled) {
                        LocationSettingsButton(modifier = Modifier.padding(start = 28.dp, top = 6.dp))
                    }
                }
                if (exam.enforceIntegrity) {
                    DetailInfoRow(
                        icon = Icons.Filled.Info,
                        label = "Keluar aplikasi",
                        value = "Maksimal ${exam.appSwitchLimit} kali, lalu ujian terkunci",
                    )
                }
            }
        }
    }
}

@Composable
private fun InfoCard(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Dimens.CARD_CORNER_RADIUS),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, DividerLight),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimaryLight,
            )
            Spacer(Modifier.height(10.dp))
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

@Composable
private fun ExamDetailActionBar(
    uiState: ExamDetailUiState,
    onPrimaryAction: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(BackgroundPaperLight)
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        if (uiState.startError != null) {
            Text(
                text = uiState.startError,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            if (uiState.locationUnavailable) {
                LocationSettingsButton(modifier = Modifier.padding(bottom = 8.dp))
            }
        }

        val blockedMessage = uiState.blockedMessage
        if (blockedMessage != null) {
            Text(
                text = blockedMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondaryLight,
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            )
            return@Column
        }

        val label = when (uiState.primaryAction) {
            ExamDetailAction.RESUME -> "Lanjutkan Ujian"
            ExamDetailAction.VIEW_RESULT -> "Lihat Hasil"
            ExamDetailAction.START -> "Mulai Ujian"
            null -> return@Column
        }

        Button(
            onClick = onPrimaryAction,
            enabled = !uiState.starting,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Primary),
        ) {
            if (uiState.starting) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
            } else {
                Text(text = label, fontFamily = CustomFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            }
        }
    }
}
