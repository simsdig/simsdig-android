package com.android.feature.announcement.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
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
import com.android.core.designsystem.theme.*
import com.android.feature.announcement.R
import com.android.feature.announcement.domain.model.Announcement

@Composable
fun AnnouncementCard(
    announcement: Announcement,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = BackgroundPaperLight),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column {
            // Cover image with a bottom scrim so the overlaid date/badges stay readable.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .background(DividerLight)
            ) {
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
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)),
                                startY = 120f
                            )
                        )
                )

                announcement.category?.let { category ->
                    CategoryBadge(
                        name = category.name,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp)
                    )
                }

                if (announcement.pinned) {
                    PinnedBadge(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                    )
                }

                if (announcement.publishedAt.isNotBlank()) {
                    Text(
                        text = formatIsoDate(announcement.publishedAt),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = WhiteNeutral,
                        fontFamily = CustomFontFamily,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(12.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = announcement.title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimaryLight,
                    fontFamily = CustomFontFamily,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 22.sp
                )

                if (announcement.excerpt.isNotBlank()) {
                    Text(
                        text = stripHtml(announcement.excerpt),
                        fontSize = 13.sp,
                        color = TextSecondaryLight,
                        fontFamily = CustomFontFamily,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 18.sp
                    )
                }

                if (announcement.tags.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        announcement.tags.take(3).forEach { tag ->
                            TagChip(name = tag.name)
                        }
                        val remaining = announcement.tags.size - 3
                        if (remaining > 0) {
                            Text(
                                text = "+$remaining",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = TextSecondaryLight,
                                fontFamily = CustomFontFamily
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Baca Selengkapnya",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Primary,
                        fontFamily = CustomFontFamily
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        painter = painterResource(id = R.drawable.ic_arrow_forward_24),
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = Primary
                    )
                }
            }
        }
    }
}
