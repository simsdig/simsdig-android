package com.android.coreapp.ui.screen.home.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.adaptive.AdaptivePreviews
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CoreAppTheme

/**
 * Shared 1:1 container for the Home widget pair (Presensi + Jadwal): rounded 28dp corners,
 * 16dp inner padding, subtle shadow, content pinned top-start. Mirrors iOS's SquareCard.
 */
@Composable
fun SquareCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(28.dp)
    val colors = CardDefaults.cardColors(containerColor = BackgroundPaperLight)
    val elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)

    if (onClick != null) {
        Card(
            onClick = onClick,
            modifier = modifier.aspectRatio(1f),
            shape = shape,
            colors = colors,
            elevation = elevation
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                horizontalAlignment = Alignment.Start
            ) {
                content()
            }
        }
    } else {
        Card(
            modifier = modifier.aspectRatio(1f),
            shape = shape,
            colors = colors,
            elevation = elevation
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                horizontalAlignment = Alignment.Start
            ) {
                content()
            }
        }
    }
}

/**
 * The Home widget pair at each window width, in the bounded row `HomeContent` gives it.
 *
 * This is the pair worth looking at on a tablet: the cards are 1:1, so every dp of extra width is
 * also a dp of extra height. Unbounded on a 1280dp window they measure about 600dp square each and
 * push the services grid off the first screen entirely.
 */
@AdaptivePreviews
@Composable
private fun HomeWidgetPairPreview() {
    CoreAppTheme {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .contentWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            TodayAttendanceCard(
                attendance = null,
                timeZone = "Asia/Makassar",
                isLoading = false,
                onClick = {},
                modifier = Modifier.weight(1f)
            )
            SchedulePreviewCard(
                entries = emptyList(),
                isLoading = false,
                onClick = {},
                modifier = Modifier.weight(1f)
            )
        }
    }
}
