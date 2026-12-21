package com.android.feature.violation.ui.list

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.violation.domain.model.ViolationReport
import com.android.feature.violation.ui.components.ViolationFormat
import com.android.feature.violation.ui.components.ViolationPhotoThumb
import com.android.feature.violation.ui.components.ViolationPhotoUrls
import com.android.feature.violation.ui.components.ViolationStatusChip

const val CARD_PHOTO_LIMIT = 3

@Composable
fun ViolationCard(
    report: ViolationReport,
    photoUrls: ViolationPhotoUrls,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showsReporter: Boolean = false
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        color = BackgroundPaperLight,
        shadowElevation = 1.dp,
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ViolationStatusChip(status = report.status)
                Text(
                    text = ViolationFormat.date(report.date),
                    fontSize = 12.sp,
                    color = TextSecondaryLight,
                    fontFamily = CustomFontFamily
                )
            }

            Spacer(Modifier.height(12.dp))

            Text(
                text = ViolationFormat.studentsSummary(report.students),
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimaryLight,
                fontFamily = CustomFontFamily,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(Modifier.height(4.dp))

            Text(
                text = "${report.type.name} · ${ViolationFormat.points(report.type.points)}",
                fontSize = 13.sp,
                color = TextSecondaryLight,
                fontFamily = CustomFontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (showsReporter) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Pelapor: ${report.reporterName ?: "-"}",
                    fontSize = 13.sp,
                    color = TextSecondaryLight,
                    fontFamily = CustomFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (report.photos.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    report.photos.take(CARD_PHOTO_LIMIT).forEach { key ->
                        ViolationPhotoThumb(photoKey = key, photoUrls = photoUrls, size = 56.dp)
                    }
                }
            }
        }
    }
}
