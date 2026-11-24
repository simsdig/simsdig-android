package com.android.feature.letter.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.feature.letter.R
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Info
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.letter.domain.model.request.RequestStage
import com.android.feature.letter.ui.disposition.components.chipColors

data class LetterItemData(
    val id: String,
    val title: String,
    val description: String,
    val createdAt: Long,
    val formattedDate: String,
    val stage: RequestStage,
    /** The type's own name, or the older kind's label on a letter filed before SG-491. */
    val typeLabel: String,
    val reviewerName: String?,
    /** "20 Nov, 08:00" while a visit is booked. */
    val appointmentLabel: String? = null,
    /** Set once the request has a signed letter, so the Dokumen tab can list it without a detail read. */
    val document: DocumentRow? = null,
)

@Composable
fun LetterCard(
    letter: LetterItemData,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (fill, statusColor) = chipColors(letter.stage.tone())
    val statusText = letter.stage.label
    val letterTypeText = letter.typeLabel

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick),
        color = BackgroundPaperLight,
        shadowElevation = 1.dp,
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = letter.title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = CustomFontFamily,
                    color = TextPrimaryLight,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 20.sp,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                )

                Box(
                    modifier = Modifier
                        .background(fill.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = statusText,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        fontFamily = CustomFontFamily
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .background(Info.copy(alpha = 0.1f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = letterTypeText,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        color = Info,
                        fontFamily = CustomFontFamily
                    )
                }

                Box(
                    modifier = Modifier
                        .size(1.dp, 12.dp)
                        .background(TextSecondaryLight.copy(alpha = 0.3f))
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_calendar_24),
                        contentDescription = null,
                        tint = TextSecondaryLight,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = letter.formattedDate,
                        fontSize = 11.sp,
                        color = TextSecondaryLight,
                        fontFamily = CustomFontFamily
                    )
                }

                if (!letter.reviewerName.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .size(1.dp, 12.dp)
                            .background(TextSecondaryLight.copy(alpha = 0.3f))
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_person_24),
                            contentDescription = null,
                            tint = TextSecondaryLight,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = letter.reviewerName,
                            fontSize = 11.sp,
                            color = TextSecondaryLight,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (letter.appointmentLabel != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_calendar_24),
                        contentDescription = null,
                        tint = Info,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Jadwal: ${letter.appointmentLabel}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = Info,
                        fontFamily = CustomFontFamily
                    )
                }
            }
        }
    }
}
