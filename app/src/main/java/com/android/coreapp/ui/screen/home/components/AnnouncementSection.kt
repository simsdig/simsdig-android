package com.android.coreapp.ui.screen.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.android.coreapp.R
import com.android.coreapp.ui.components.shimmerEffect
import com.android.coreapp.utils.DateUtils
import com.android.core.designsystem.components.LoadErrorState
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.announcement.domain.model.Announcement

private val ThumbnailSize = 60.dp
private val CardRadius = 20.dp
private val ThumbnailRadius = 8.dp
private val DividerInset = 84.dp

@Composable
fun AnnouncementSection(
    announcements: List<Announcement>,
    isLoading: Boolean,
    error: String?,
    onRetry: () -> Unit,
    onSeeAll: () -> Unit,
    onAnnouncementClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        SectionHeader(
            title = "Pengumuman",
            actionText = if (announcements.isNotEmpty()) "Lihat semua" else null,
            onActionClick = if (announcements.isNotEmpty()) onSeeAll else null
        )

        Spacer(modifier = Modifier.height(12.dp))

        when {
            isLoading && announcements.isEmpty() -> Column {
                repeat(2) { index ->
                    AnnouncementRowShimmer()
                    if (index == 0) Spacer(modifier = Modifier.height(12.dp))
                }
            }

            error != null -> Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(CardRadius),
                colors = CardDefaults.cardColors(containerColor = BackgroundPaperLight),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                LoadErrorState(message = error, onRetry = onRetry)
            }

            announcements.isEmpty() -> AnnouncementEmptyState()

            else -> Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(CardRadius),
                colors = CardDefaults.cardColors(containerColor = BackgroundPaperLight),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column {
                    announcements.forEachIndexed { index, item ->
                        AnnouncementRow(
                            announcement = item,
                            onClick = { onAnnouncementClick(item.slug) }
                        )
                        if (index < announcements.lastIndex) {
                            HorizontalDivider(
                                color = DividerLight,
                                thickness = 0.5.dp,
                                modifier = Modifier.padding(start = DividerInset)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnnouncementRow(
    announcement: Announcement,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AnnouncementThumbnail(announcement)

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = announcement.title,
                fontFamily = CustomFontFamily,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = TextPrimaryLight,
                lineHeight = 19.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = announcement.category?.name ?: "Info",
                    fontFamily = CustomFontFamily,
                    fontSize = 12.sp,
                    color = Primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "  ·  ",
                    fontFamily = CustomFontFamily,
                    fontSize = 12.sp,
                    color = TextSecondaryLight
                )
                Text(
                    text = DateUtils.formatDate(DateUtils.parseIsoToMillis(announcement.publishedAt)),
                    fontFamily = CustomFontFamily,
                    fontSize = 12.sp,
                    color = TextSecondaryLight
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Icon(
            painter = painterResource(id = R.drawable.ic_caret_right_24),
            contentDescription = null,
            tint = TextSecondaryLight,
            modifier = Modifier.size(14.dp)
        )
    }
}

@Composable
private fun AnnouncementThumbnail(announcement: Announcement) {
    Box(
        modifier = Modifier
            .size(ThumbnailSize)
            .clip(RoundedCornerShape(ThumbnailRadius))
            .background(Primary.copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center
    ) {
        if (!announcement.coverImageUrl.isNullOrEmpty()) {
            AsyncImage(
                model = announcement.coverImageUrl,
                contentDescription = announcement.title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Icon(
                painter = painterResource(id = R.drawable.ic_megaphone_fill),
                contentDescription = null,
                tint = Primary.copy(alpha = 0.5f),
                modifier = Modifier.size(22.dp)
            )
        }

        if (announcement.pinned) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(Primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_push_pin_fill_24),
                    contentDescription = "Disematkan",
                    tint = Color.White,
                    modifier = Modifier.size(10.dp)
                )
            }
        }
    }
}

@Composable
private fun AnnouncementEmptyState() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(CardRadius),
        colors = CardDefaults.cardColors(containerColor = BackgroundPaperLight),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_megaphone_regular),
                contentDescription = null,
                tint = TextSecondaryLight,
                modifier = Modifier.size(36.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Belum ada Pengumuman",
                fontFamily = CustomFontFamily,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = TextSecondaryLight
            )
        }
    }
}

@Composable
private fun AnnouncementRowShimmer() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(CardRadius),
        colors = CardDefaults.cardColors(containerColor = BackgroundPaperLight),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(ThumbnailSize)
                    .clip(RoundedCornerShape(ThumbnailRadius))
                    .shimmerEffect()
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .shimmerEffect()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .width(100.dp)
                        .height(10.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .shimmerEffect()
                )
            }
        }
    }
}
