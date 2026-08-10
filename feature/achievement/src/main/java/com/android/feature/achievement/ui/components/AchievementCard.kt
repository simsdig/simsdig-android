package com.android.feature.achievement.ui.components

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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Info
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.achievement.R
import com.android.feature.achievement.domain.model.AchievementLevel
import com.android.feature.achievement.domain.model.AchievementRank
import com.android.feature.achievement.domain.model.AchievementType
import com.android.feature.achievement.domain.model.ParticipantType

enum class AchievementStatus {
    PENDING, APPROVED, REJECTED
}

data class AchievementItemData(
    val id: String,
    val name: String,
    val type: AchievementType,
    val level: AchievementLevel,
    val participantType: ParticipantType,
    val year: String,
    val organizer: String,
    val rank: Int?,
    val memberNames: List<String>,
    val photoUrl: String?,
    val status: AchievementStatus
)

@Composable
fun AchievementCard(
    achievement: AchievementItemData,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        color = BackgroundPaperLight,
        shadowElevation = 1.dp,
        shape = RoundedCornerShape(24.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Photo / icon
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                if (!achievement.photoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = achievement.photoUrl,
                        contentDescription = achievement.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_star_24),
                        contentDescription = null,
                        tint = Primary,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = achievement.name,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = CustomFontFamily,
                        color = TextPrimaryLight,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 20.sp,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    )

                    AchievementStatusBadge(status = achievement.status)
                }

                // Rank 0 is a real answer ("no placement"), so it gets words rather than the
                // "Juara 0" a plain number would produce — muted, because unlike an actual
                // placement there is nothing to celebrate in it.
                AchievementRank.label(achievement.rank)?.let { rankLabel ->
                    val isNoRank = achievement.rank == AchievementRank.NONE

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = rankLabel,
                        fontSize = 12.sp,
                        fontWeight = if (isNoRank) FontWeight.Normal else FontWeight.SemiBold,
                        fontFamily = CustomFontFamily,
                        color = if (isNoRank) TextSecondaryLight else Primary
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CategoryBadge(text = achievement.type.label)

                    Box(
                        modifier = Modifier
                            .size(1.dp, 12.dp)
                            .background(TextSecondaryLight.copy(alpha = 0.3f))
                    )

                    Text(
                        text = achievement.level.label,
                        fontSize = 11.sp,
                        color = TextSecondaryLight,
                        fontFamily = CustomFontFamily
                    )

                    Box(
                        modifier = Modifier
                            .size(1.dp, 12.dp)
                            .background(TextSecondaryLight.copy(alpha = 0.3f))
                    )

                    Text(
                        text = achievement.year,
                        fontSize = 11.sp,
                        color = TextSecondaryLight,
                        fontFamily = CustomFontFamily
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryBadge(text: String) {
    Box(
        modifier = Modifier
            .background(Info.copy(alpha = 0.1f), RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            color = Info,
            fontFamily = CustomFontFamily
        )
    }
}
