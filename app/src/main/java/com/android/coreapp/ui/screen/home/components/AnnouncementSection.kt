package com.android.coreapp.ui.screen.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.android.coreapp.R
import com.android.coreapp.ui.components.shimmerEffect
import com.android.coreapp.utils.DateUtils
import com.android.core.designsystem.theme.BackgroundBodySolid
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.BorderRadius
import com.android.core.designsystem.theme.CustomTypography
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Spacing
import com.android.core.designsystem.theme.TextDisabledLight
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.shadowLightXs
import com.android.feature.announcement.domain.model.Announcement
import com.android.feature.attendance.R as AttendanceR

/** Figma "Item / Pengumuman" 264:8: a 64dp thumbnail at radius md. */
private val ThumbnailSize = 64.dp

/** Divider inset so it starts under the title: 16 (row padding) + 64 (thumbnail) + 12 (gap). */
private val DividerInset = 92.dp

/**
 * Beranda "Pengumuman": the section header with "Lihat semua" over one card (radius lg, bg/surface,
 * Shadow/Light/xs) of the latest announcements, each an "Item / Pengumuman" row separated by a
 * divider inset 92dp. The section never hides itself — only its "Lihat semua" action does, so a
 * signed-in user always sees the section exists even with nothing posted yet.
 */
@Composable
fun AnnouncementSection(
    announcements: List<Announcement>,
    isLoading: Boolean,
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

        when {
            isLoading && announcements.isEmpty() -> AnnouncementCard {
                repeat(2) { index ->
                    if (index > 0) InsetDivider()
                    AnnouncementRowShimmer()
                }
            }

            announcements.isEmpty() -> AnnouncementEmptyState()

            else -> AnnouncementCard {
                announcements.forEachIndexed { index, item ->
                    if (index > 0) InsetDivider()
                    AnnouncementRow(
                        announcement = item,
                        onClick = { onAnnouncementClick(item.slug) }
                    )
                }
            }
        }
    }
}

/** The card the rows sit in, 16dp in from the screen edges. Clipped so a row's ripple stays inside. */
@Composable
private fun AnnouncementCard(content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(BorderRadius.lg)
    Column(
        modifier = Modifier
            .padding(horizontal = Spacing.md)
            .fillMaxWidth()
            .shadowLightXs(shape)
            .clip(shape)
            .background(BackgroundPaperLight),
        content = content
    )
}

@Composable
private fun InsetDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = DividerInset),
        thickness = 1.dp,
        color = DividerLight
    )
}

/**
 * Figma "Item / Pengumuman": thumbnail, then the title in Title/Small (two lines at most) over the
 * category in brand and the date in text/secondary (Label/Small, "·" between), then a caret in
 * text/disabled. Padding 12 above and below, 16 at the sides.
 */
@Composable
private fun AnnouncementRow(
    announcement: Announcement,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = Spacing.md, vertical = Spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AnnouncementThumbnail(announcement)

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(Spacing.xxs)
        ) {
            Text(
                text = announcement.title,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimaryLight,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = announcementMeta(
                    category = announcement.category?.name ?: "Info",
                    date = DateUtils.formatDate(DateUtils.parseIsoToMillis(announcement.publishedAt))
                ),
                style = CustomTypography.rowMeta,
                color = TextSecondaryLight
            )
        }

        Icon(
            painter = painterResource(id = AttendanceR.drawable.ic_ph_caret_right),
            contentDescription = null,
            tint = TextDisabledLight,
            modifier = Modifier.size(20.dp)
        )
    }
}

/**
 * "Pengumuman · 26 Jul 2026": the category in brand, the dot and the date in text/secondary. One
 * text rather than three side by side, so at a large font it wraps instead of pushing the date off
 * the row.
 */
@Composable
private fun announcementMeta(category: String, date: String): AnnotatedString {
    val brand = Primary
    return buildAnnotatedString {
        withStyle(SpanStyle(color = brand)) { append(category) }
        append(" · ")
        append(date)
    }
}

/**
 * The 64dp thumbnail: the cover image, or the Figma placeholder (ph-image in text/disabled on
 * bg/body). A pinned announcement keeps its pin on the corner, as before.
 */
@Composable
private fun AnnouncementThumbnail(announcement: Announcement) {
    Box(
        modifier = Modifier
            .size(ThumbnailSize)
            .clip(RoundedCornerShape(BorderRadius.md))
            .background(BackgroundBodySolid),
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
                painter = painterResource(id = R.drawable.ic_ph_image),
                contentDescription = null,
                tint = TextDisabledLight,
                modifier = Modifier.size(24.dp)
            )
        }

        if (announcement.pinned) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(Spacing.xxs)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(Primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_push_pin_fill_24),
                    contentDescription = "Disematkan",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(10.dp)
                )
            }
        }
    }
}

@Composable
private fun AnnouncementEmptyState() {
    AnnouncementCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = Spacing.xxl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.xs)
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_megaphone_regular),
                contentDescription = null,
                tint = TextSecondaryLight,
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = "Belum ada Pengumuman",
                style = CustomTypography.rowBody,
                color = TextSecondaryLight
            )
        }
    }
}

@Composable
private fun AnnouncementRowShimmer() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.md, vertical = Spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(ThumbnailSize)
                .clip(RoundedCornerShape(BorderRadius.md))
                .shimmerEffect()
        )
        Column(modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .clip(RoundedCornerShape(BorderRadius.xs))
                    .shimmerEffect()
            )
            Box(
                modifier = Modifier
                    .padding(top = Spacing.xs)
                    .width(100.dp)
                    .height(10.dp)
                    .clip(RoundedCornerShape(BorderRadius.xs))
                    .shimmerEffect()
            )
        }
    }
}
