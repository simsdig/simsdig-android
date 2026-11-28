package com.android.feature.cbt.ui.examproof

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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Secondary500
import com.android.core.designsystem.theme.Success500
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.Warning700
import com.android.feature.cbt.ui.components.CbtErrorState
import com.android.feature.cbt.ui.util.ExamDateUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamProofContent(
    uiState: ExamProofUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onViewResult: () -> Unit,
    onBackToList: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        containerColor = BackgroundDefaultLight,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Bukti Selesai",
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
        bottomBar = {
            if (!uiState.isLoading) {
                ProofActionBar(
                    showViewResult = uiState.proofAvailable,
                    onViewResult = onViewResult,
                    onBackToList = onBackToList,
                )
            }
        },
    ) { innerPadding ->
        val error = uiState.error
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            when {
                uiState.attemptUnreachable -> ProofMessageState(
                    icon = Icons.Filled.RestartAlt,
                    color = Warning700,
                    title = "Pengerjaan Tidak Ditemukan",
                    message = uiState.error
                        ?: "Pengerjaan ini sudah tidak ada. Buka ujian lagi dari daftar ujian.",
                )

                error != null -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    CbtErrorState(message = error, onRetry = onRetry)
                }

                uiState.isLoading -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = Primary)
                }

                uiState.proofUnavailable -> ProofMessageState(
                    icon = Icons.Filled.HourglassEmpty,
                    color = Secondary500,
                    title = "Bukti selesai belum tersedia",
                    message = "Bukti selesai baru muncul setelah jawabanmu dikumpulkan.",
                )

                uiState.proofAvailable -> ProofBody(uiState = uiState)
            }
        }
    }
}

@Composable
private fun ProofBody(uiState: ExamProofUiState, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Dimens.CONTENT_HORIZONTAL_PADDING, vertical = Dimens.CONTENT_VERTICAL_PADDING),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Dimens.SECTION_SPACING),
    ) {
        Icon(
            imageVector = Icons.Filled.Check,
            contentDescription = null,
            tint = Success500,
            modifier = Modifier
                .clip(CircleShape)
                .background(Success500.copy(alpha = 0.12f))
                .padding(20.dp)
                .size(40.dp),
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Ujian Selesai",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = TextPrimaryLight,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Jawabanmu sudah terkirim. Tunjukkan layar ini kepada pengawas bila diperlukan.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondaryLight,
                textAlign = TextAlign.Center,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Dimens.CARD_CORNER_RADIUS))
                .background(BackgroundPaperLight)
                .border(1.dp, DividerLight, RoundedCornerShape(Dimens.CARD_CORNER_RADIUS))
                .padding(Dimens.CONTENT_HORIZONTAL_PADDING),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ProofRow(label = "Ujian", value = uiState.examTitle ?: "-")
            ProofRow(label = "Nama", value = uiState.studentName ?: "-")
            ProofRow(label = "NISN", value = uiState.nisn ?: "-")
            ProofRow(label = "Mulai", value = uiState.startedAt?.let(ExamDateUtils::proofDateTime) ?: "-")
            ProofRow(label = "Dikumpulkan", value = uiState.submittedAt?.let(ExamDateUtils::proofDateTime) ?: "-")
            ProofRow(label = "Soal dijawab", value = "${uiState.answeredCount} dari ${uiState.questionCount}")
            ProofRow(label = "Kode bukti", value = uiState.proofCode, emphasized = true)
            SelectionContainer {
                Text(
                    text = uiState.attemptId,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondaryLight,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.End,
                )
            }
        }
    }
}

@Composable
private fun ProofRow(label: String, value: String, emphasized: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondaryLight,
            modifier = Modifier.width(110.dp),
        )
        Text(
            text = value,
            style = if (emphasized) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            fontWeight = if (emphasized) FontWeight.Bold else FontWeight.SemiBold,
            color = TextPrimaryLight,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ProofActionBar(
    showViewResult: Boolean,
    onViewResult: () -> Unit,
    onBackToList: () -> Unit,
) {
    Surface(color = BackgroundPaperLight, shadowElevation = 8.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = Dimens.CONTENT_HORIZONTAL_PADDING, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (showViewResult) {
                Button(
                    onClick = onViewResult,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Primary),
                ) {
                    Text(text = "Lihat Hasil", fontFamily = CustomFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                }
            }
            OutlinedButton(
                onClick = onBackToList,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                Text(
                    text = "Kembali ke Daftar Ujian",
                    fontFamily = CustomFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    color = Primary,
                )
            }
        }
    }
}

@Composable
private fun ProofMessageState(
    icon: ImageVector,
    color: Color,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.10f))
                    .padding(20.dp)
                    .size(40.dp),
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimaryLight,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondaryLight,
                textAlign = TextAlign.Center,
            )
        }
    }
}
