package com.android.feature.announcement.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.WhiteNeutral
import com.android.feature.announcement.R
import com.android.feature.announcement.domain.model.Announcement

/**
 * Featured, image-led card used in the "Disematkan" (pinned) carousel. Title and
 * meta sit over a bottom scrim on top of the cover image.
 */
@Composable
fun PinnedAnnouncementCard(
    announcement: Announcement,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .width(300.dp)
            .height(190.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = BackgroundPaperLight),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize().background(DividerLight)) {
            AsyncImage(
                model = announcement.coverImageUrl?.takeIf { it.isNotEmpty() },
                contentDescription = announcement.title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                fallback = painterResource(R.drawable.placeholder_img),
                error = painterResource(R.drawable.placeholder_img),
                placeholder = painterResource(R.drawable.placeholder_img)
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)),
                            startY = 60f
                        )
                    )
            )

            PinnedBadge(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
            )

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(14.dp)
            ) {
                announcement.category?.let { category ->
                    CategoryBadge(name = category.name)
                }
                Text(
                    text = announcement.title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = WhiteNeutral,
                    fontFamily = CustomFontFamily,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 21.sp,
                    modifier = Modifier.padding(top = 8.dp)
                )
                if (announcement.publishedAt.isNotBlank()) {
                    Text(
                        text = formatIsoDate(announcement.publishedAt),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = WhiteNeutral.copy(alpha = 0.85f),
                        fontFamily = CustomFontFamily,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        }
    }
}
