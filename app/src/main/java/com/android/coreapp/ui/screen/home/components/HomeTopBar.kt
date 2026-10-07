package com.android.coreapp.ui.screen.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.lerp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomTypography
import com.android.core.designsystem.theme.Spacing
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.shadowLightXs
import kotlin.math.roundToInt

/**
 * How far the content scrolls while the header collapses (Figma "Home / Notes", section 4): over
 * the first 52dp the greeting fades out and the name steps down from Title/Large to Title/Medium.
 */
internal val HeaderCollapseRange = 52.dp

/** The header's progress from expanded (0) to collapsed (1) at [scrollPx] of content scroll. */
internal fun headerCollapseFraction(scrollPx: Int, rangePx: Float): Float =
    if (rangePx <= 0f) 1f else (scrollPx / rangePx).coerceIn(0f, 1f)

/**
 * Beranda header, Figma "Header / Beranda (expanded)" 267:22 collapsing into "(compact)" 270:131.
 *
 * Avatar 40 on the left, the greeting (Body/Medium, text/secondary) over the name (Title/Large) in
 * the middle, the 40dp bell with its badge on the right. As [collapseFraction] goes 0 → 1 the
 * greeting fades and folds away, the name eases to Title/Medium and the bar goes from 70dp to 64dp.
 * Nothing changes side: the avatar stays left and the bell right in both states.
 *
 * The fill follows the content under it, not a separate animation: bg/body while nothing is under
 * the bar, surface with Shadow/Light/xs once content has scrolled beneath it. The status bar strip
 * is part of the bar and changes with it.
 */
@Composable
fun HomeTopBar(
    userName: String,
    userProfile: String?,
    /** "Selamat pagi" and so on, for the hour of the screen's clock; the bar adds the comma. */
    greeting: String,
    onLogoutClick: () -> Unit,
    unreadCount: Int,
    onNotificationClick: () -> Unit,
    collapseFraction: () -> Float,
    modifier: Modifier = Modifier
) {
    // Read here rather than by the caller, so a scroll frame recomposes the bar and not the screen.
    val fraction = collapseFraction().coerceIn(0f, 1f)
    val nameStyle = lerp(
        MaterialTheme.typography.titleLarge,
        MaterialTheme.typography.titleMedium,
        fraction
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadowLightXs(RectangleShape) { fraction }
            .background(lerp(BackgroundDefaultLight, BackgroundPaperLight, fraction))
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.md, vertical = Spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HomeProfileButton(
                userName = userName,
                userProfile = userProfile,
                onLogoutClick = onLogoutClick
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$greeting,",
                    style = CustomTypography.rowBody,
                    color = TextSecondaryLight,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .graphicsLayer { alpha = 1f - fraction }
                        .clipToBounds()
                        // Folds the line away as it fades, sliding it up under the clip, so the
                        // collapsed bar is the 64dp of the compact frame rather than 70dp with a
                        // blank line where the greeting was.
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints)
                            val height = (placeable.height * (1f - fraction)).roundToInt()
                            layout(placeable.width, height) {
                                placeable.placeRelative(0, height - placeable.height)
                            }
                        }
                )
                Text(
                    text = userName.ifEmpty { "Pengguna" },
                    style = nameStyle,
                    color = TextPrimaryLight,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            HomeNotificationButton(
                unreadCount = unreadCount,
                onClick = onNotificationClick
            )
        }
    }
}
