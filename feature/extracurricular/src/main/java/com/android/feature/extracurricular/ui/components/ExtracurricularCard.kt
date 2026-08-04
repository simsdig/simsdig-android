package com.android.feature.extracurricular.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Info
import com.android.core.designsystem.theme.Inter
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.WhiteNeutral
import com.android.feature.extracurricular.domain.model.Extracurricular
import com.android.feature.extracurricular.ui.JoinState

/**
 * A club as its poster.
 *
 * Every ekskul already has a visual identity — the poster on the mading — and the old 72dp
 * thumbnail threw it away. Here the cover is the card: full-bleed 16:9, the club's name and its
 * pembina set into a scrim across the bottom so the top two-thirds of the artwork stay clear.
 * Below it sits one quiet strip of the facts a student picks on: which days it trains, and when.
 *
 * The membership pill only appears when there is something to report (pending, joined, rejected) —
 * on a wall of posters, badging every untouched club "Belum bergabung" would be noise.
 */
@Composable
fun ExtracurricularCard(
    item: Extracurricular,
    joinState: JoinState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, DividerLight),
    ) {
        Column {
            ClubPoster(item = item, joinState = joinState)
            ClubMetaStrip(item = item)
        }
    }
}

@Composable
private fun ClubPoster(item: Extracurricular, joinState: JoinState) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f),
    ) {
        if (!item.imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = item.imageUrl,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            PosterFallback(title = item.title)
        }

        // Reaches only into the lower half, so an uploaded poster is still mostly its own.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.42f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.78f),
                    )
                ),
        )

        if (joinState != JoinState.Idle) {
            MembershipBadge(
                joinState = joinState,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp),
            )
        }

        // Only a pembina's own list carries unpublished clubs, and they look exactly like the rest
        // — this is what says why a club is nowhere to be found on the students' side.
        if (item.isDraft) {
            Text(
                text = "Draf",
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                fontFamily = CustomFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = WhiteNeutral,
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Text(
                text = item.title,
                fontFamily = CustomFontFamily,
                fontSize = 20.sp,
                lineHeight = 25.sp,
                fontWeight = FontWeight.Bold,
                color = WhiteNeutral,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!item.advisorName.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(7.dp))
                AdvisorLine(name = item.advisorName, photoUrl = item.advisorPhotoUrl)
            }
        }
    }
}

/**
 * Stand-in for a club that has not uploaded a poster. Its initials carry the differences —
 * a per-club color would only invent a meaning the data does not have.
 */
@Composable
private fun PosterFallback(title: String) {
    val initials = title.split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifBlank { "EK" }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.linearGradient(listOf(Primary, Info))),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initials,
            fontFamily = CustomFontFamily,
            fontSize = 56.sp,
            fontWeight = FontWeight.ExtraBold,
            color = WhiteNeutral.copy(alpha = 0.30f),
        )
    }
}

@Composable
private fun AdvisorLine(name: String, photoUrl: String?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(WhiteNeutral.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center,
        ) {
            if (!photoUrl.isNullOrBlank()) {
                AsyncImage(
                    model = photoUrl,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp).clip(CircleShape),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.Groups,
                    contentDescription = null,
                    tint = WhiteNeutral,
                    modifier = Modifier.size(12.dp),
                )
            }
        }
        Spacer(modifier = Modifier.width(7.dp))
        Text(
            text = name,
            fontFamily = Inter,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = WhiteNeutral.copy(alpha = 0.88f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Week rhythm and training time. Falls back to the club's own one-liner when there is no schedule
 * to show — which is what the public catalogue returns for a pembina, who has no `browse` access.
 */
@Composable
private fun ClubMetaStrip(item: Extracurricular) {
    val activeDays = item.schedules.map { it.dayOfWeek }.toSet()
    val timeLabel = item.schedules.timeLabel()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (activeDays.isEmpty()) {
            Text(
                text = item.shortDescription.ifBlank { "Ketuk untuk lihat detail" },
                fontFamily = Inter,
                fontSize = 12.sp,
                color = TextSecondaryLight,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            return@Row
        }

        WeekRhythmStrip(activeDays = activeDays)
        Spacer(modifier = Modifier.weight(1f))
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = timeLabel,
            fontFamily = Inter,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = TextSecondaryLight,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * One time for the whole week, or none at all: sessions that start at different hours cannot be
 * summed up in a single figure, and picking the first would quietly misreport the rest.
 */
private fun List<com.android.feature.extracurricular.domain.model.ExtracurricularSchedule>.timeLabel(): String {
    val first = firstOrNull() ?: return ""
    val uniform = all { it.startTime == first.startTime && it.endTime == first.endTime }
    if (!uniform) return "Jam berbeda tiap hari"
    val start = first.startTime.replace(":", ".")
    val end = first.endTime.replace(":", ".")
    return when {
        start.isBlank() -> ""
        end.isBlank() -> start
        else -> "$start–$end"
    }
}
