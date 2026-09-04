package com.android.feature.lms.ui.teacher.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.theme.BorderRadius

/** Back button on teacher drill-down app bars (Ringkasan, Detail Kelas) — plain icon, no background, matching the student LMS's back button. */
@Composable
fun TeacherBackButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onClick, modifier = modifier) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Kembali",
            tint = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/**
 * Pill segmented control — same shape/track/selection treatment as the student Detail Kelas tab bar
 * (`CourseTabBar`): `surfaceVariant` track, Primary-filled selection. `surfaceVariant` already
 * resolves through the same light/dark-aware [com.android.core.designsystem.theme.AppColors] tokens
 * as the rest of the design system, so it adapts correctly between themes on its own.
 */
@Composable
fun <T> SegmentedTabs(
    tabs: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            // Capped before the track is drawn: a pill stretched across a tablet leaves four short
            // labels adrift at its far edges. The pinned header's own opaque backing stays full
            // width — that is what stops content showing through it.
            .contentWidth()
            .clip(RoundedCornerShape(BorderRadius.full))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(4.dp),
        // Tabs size to their own label instead of splitting the row equally — with labels this
        // uneven in length ("Nilai" vs "Pembelajaran"), equal-weight squeezes the longest one and
        // wastes space around the shortest. SpaceBetween keeps the track filled edge-to-edge while
        // letting each pill breathe.
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        tabs.forEach { tab ->
            val isSelected = tab == selected
            val bg by animateColorAsState(
                targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                label = "tabBg",
            )
            val fg by animateColorAsState(
                targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                label = "tabFg",
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(BorderRadius.full))
                    .background(bg)
                    .clickable { onSelect(tab) }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label(tab),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
