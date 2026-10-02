package com.android.feature.attendance.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import coil3.compose.AsyncImage
import com.android.core.designsystem.components.ButtonCustom
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BorderRadius
import com.android.core.designsystem.theme.CustomTypography
import com.android.core.designsystem.theme.Spacing
import com.android.core.designsystem.theme.SurfaceContainerHigh
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.WarningText
import com.android.feature.attendance.ui.components.AttendanceCard
import com.android.feature.attendance.ui.components.AttendanceMapCard
import com.android.feature.attendance.ui.components.AttendanceTopBar
import com.android.feature.attendance.ui.components.BadgeRow
import com.android.feature.attendance.ui.components.DisclosureCaret
import com.android.feature.attendance.ui.components.InsetDivider
import com.android.feature.attendance.ui.components.ListRow
import com.android.feature.attendance.ui.components.SectionHeader
import com.android.feature.attendance.ui.components.StackedRow
import com.android.feature.attendance.ui.components.THUMBNAIL_SIZE
import com.android.feature.attendance.ui.components.TimeRow
import com.android.feature.attendance.ui.components.ValueRow

/** Figma "History detail", stateless. */
@Composable
fun AttendanceHistoryDetailContent(
    uiState: AttendanceHistoryDetailUiState,
    isDark: Boolean,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundDefaultLight)
    ) {
        AttendanceTopBar(title = "Detail presensi", onBack = onBack)
        val detail = uiState.detail
        when {
            detail != null -> DetailBody(detail, isDark)
            uiState.error != null -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(Spacing.xxl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.md, Alignment.CenterVertically)
            ) {
                Text(text = uiState.error, style = CustomTypography.rowBody, color = TextSecondaryLight, textAlign = TextAlign.Center)
                ButtonCustom(text = "Coba lagi", onClick = onRetry)
            }
            else -> {}
        }
    }
}

@Composable
private fun DetailBody(detail: HistoryDetailUi, isDark: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(start = Spacing.md, end = Spacing.md, top = Spacing.xs, bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        detail.position?.let { AttendanceMapCard(position = it, fallbackCentre = null, isDark = isDark) }
        AttendanceCard {
            ValueRow(label = "Tanggal", value = detail.dateLabel)
            InsetDivider()
            BadgeRow(label = "Status", badge = detail.badge)
            detail.note?.let {
                InsetDivider()
                StackedRow(label = "Keterangan", value = it)
            }
        }
        detail.checkIn?.let { GateSection("Masuk", it) }
        detail.checkOut?.let { GateSection("Pulang", it) }
        detail.periodic?.let { periodic ->
            Column {
                SectionHeader("Kehadiran berkala")
                AttendanceCard {
                    ListRow(label = periodic) { DisclosureCaret() }
                }
            }
        }
    }
}

@Composable
private fun GateSection(title: String, gate: GateDetailUi) {
    Column {
        SectionHeader(title)
        AttendanceCard {
            TimeRow(label = "Jam", time = gate.time, color = TextPrimaryLight)
            InsetDivider()
            ValueRow(
                label = gate.deltaLabel,
                value = gate.deltaValue,
                valueColor = if (gate.isDeltaWarning) WarningText else TextPrimaryLight
            )
            gate.photo?.let { photo ->
                InsetDivider()
                ListRow(label = "Foto", verticalPadding = Spacing.xs) {
                    AsyncImage(
                        model = photo,
                        contentDescription = "Foto presensi ${title.lowercase()}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(THUMBNAIL_SIZE)
                            .clip(RoundedCornerShape(BorderRadius.sm))
                            .background(SurfaceContainerHigh)
                    )
                }
            }
            InsetDivider()
            StackedRow(label = "Catatan", value = gate.note)
        }
    }
}
