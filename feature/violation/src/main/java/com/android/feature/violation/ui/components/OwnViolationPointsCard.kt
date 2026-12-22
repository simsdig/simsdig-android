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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.R
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.violation.domain.model.OwnViolationPoints

/**
 * The web dashboard's Poin Pelanggaran card: the total coloured by `violationPointColor`, the
 * status from `violationStudentStatus`, and a bar filled to the share of the cap.
 */
@Composable
fun OwnViolationPointsCard(points: OwnViolationPoints, modifier: Modifier = Modifier) {
    val tone = points.tone
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = BackgroundPaperLight),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Poin Pelanggaran",
                fontFamily = CustomFontFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimaryLight
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(tone.fill.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_warning_24),
                        contentDescription = null,
                        tint = tone.text,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "${points.totalPoints} / ${points.limit}",
                        fontFamily = CustomFontFamily,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = tone.text
                    )
                    PointBandChip(band = points.band)
                }
            }
            LinearProgressIndicator(
                progress = { points.progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp),
                color = tone.fill,
                trackColor = tone.fill.copy(alpha = 0.15f),
                strokeCap = StrokeCap.Round,
                gapSize = 0.dp,
                drawStopIndicator = {}
            )
            Text(
                text = "Dihitung dari laporan pelanggaran yang disetujui, dikurangi pengurangan poin yang dicatat sekolah.",
                fontFamily = CustomFontFamily,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = TextSecondaryLight
            )
        }
    }
}
