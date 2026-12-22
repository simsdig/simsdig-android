package com.android.feature.violation.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.BorderRadius
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Error16
import com.android.core.designsystem.theme.ErrorText
import com.android.core.designsystem.theme.Spacing
import com.android.core.designsystem.theme.Success16
import com.android.core.designsystem.theme.SuccessText
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.Warning16
import com.android.core.designsystem.theme.WarningText
import com.android.feature.violation.R
import com.android.feature.violation.domain.model.OwnViolationPoints
import com.android.feature.violation.domain.model.PointBand

private const val NOTE =
    "Dihitung dari laporan pelanggaran yang disetujui, dikurangi pengurangan poin yang dicatat sekolah."

/**
 * Beranda's Poin Pelanggaran card, laid out as iOS draws it (`ViolationPointsCard.swift`): the
 * total, the icon and the bar take the total's colour (`violationPointColor`), the chip the band's
 * own, which is why 50 of 100 reads amber beside an "Aman" chip.
 */
@Composable
fun OwnViolationPointsCard(points: OwnViolationPoints, modifier: Modifier = Modifier) {
    val tone = points.tone
    val shape = RoundedCornerShape(BorderRadius.lg)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(elevation = 2.dp, shape = shape, ambientColor = Color.Black.copy(alpha = 0.06f), spotColor = Color.Black.copy(alpha = 0.06f))
            .clip(shape)
            .background(BackgroundPaperLight)
            .border(1.dp, DividerLight, shape)
            .padding(Spacing.md)
            // One stop for TalkBack, as on iOS: the slash and the bar are never read out alone.
            .clearAndSetSemantics {
                contentDescription = "Poin Pelanggaran, ${points.totalPoints} dari ${points.limit} poin, ${points.band.label}. $NOTE"
            },
        verticalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        Text(
            text = "Poin Pelanggaran",
            fontFamily = CustomFontFamily,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextPrimaryLight
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(BorderRadius.md))
                    .background(tone.wash)
                    .padding(Spacing.xs)
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_ph_warning_circle_fill),
                    contentDescription = null,
                    tint = tone.text,
                    modifier = Modifier.size(26.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                Text(
                    text = "${points.totalPoints} / ${points.limit}",
                    fontFamily = CustomFontFamily,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = tone.text
                )
                BandPill(band = points.band)
            }
        }
        LinearProgressIndicator(
            progress = { points.progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp),
            color = tone.fill,
            trackColor = DividerLight,
            gapSize = 0.dp,
            drawStopIndicator = {}
        )
        Text(
            text = NOTE,
            fontFamily = CustomFontFamily,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = TextSecondaryLight
        )
    }
}

/** iOS's `StatusChip`: a capsule, caption SemiBold, one line. */
@Composable
private fun BandPill(band: PointBand) {
    val (wash, ink) = when (band) {
        PointBand.SAFE -> Success16 to SuccessText
        PointBand.NEAR_LIMIT -> Warning16 to WarningText
        PointBand.AT_LIMIT -> Error16 to ErrorText
    }
    Text(
        text = band.label,
        modifier = Modifier
            .clip(RoundedCornerShape(BorderRadius.full))
            .background(wash)
            .padding(horizontal = Spacing.xs, vertical = Spacing.xxs),
        fontFamily = CustomFontFamily,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        color = ink,
        maxLines = 1
    )
}
