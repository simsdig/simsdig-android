package com.android.feature.violation.ui.components

import androidx.compose.foundation.background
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.android.core.designsystem.theme.Warning16
import com.android.core.designsystem.theme.WarningText
import com.android.feature.violation.R
import com.android.feature.violation.domain.model.OwnViolationPoints
import com.android.feature.violation.domain.model.PointBand

private val CARD_RADIUS = 20.dp

private const val NOTE =
    "Dihitung dari laporan pelanggaran yang disetujui, dikurangi pengurangan poin yang dicatat sekolah."

/**
 * Beranda's Poin Pelanggaran card, kept to one row and a bar so Layanan Utama stays on the first
 * screen: the icon, the title and the band's chip on the left, the total on the right. The total,
 * the icon and the bar take the total's colour (`violationPointColor`), the chip the band's own,
 * which is why 50 of 100 reads amber beside an "Aman" chip. iOS draws the same parts stacked, with
 * the note under the bar; here the note is read by TalkBack only. Shape and surface follow
 * Beranda's full-width announcement card.
 */
@Composable
fun OwnViolationPointsCard(points: OwnViolationPoints, modifier: Modifier = Modifier) {
    val tone = points.tone
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CARD_RADIUS))
            .background(BackgroundPaperLight)
            .padding(Spacing.md)
            // One stop for TalkBack: the slash and the bar are never read out alone.
            .clearAndSetSemantics {
                contentDescription = "Poin Pelanggaran, ${points.totalPoints} dari ${points.limit} poin, ${points.band.label}. $NOTE"
            },
        verticalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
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
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Spacing.xxs)
            ) {
                Text(
                    text = "Poin Pelanggaran",
                    fontFamily = CustomFontFamily,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimaryLight,
                    maxLines = 1
                )
                BandPill(band = points.band)
            }
            Text(
                text = "${points.totalPoints} / ${points.limit}",
                fontFamily = CustomFontFamily,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = tone.text,
                maxLines = 1
            )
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
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}
