package com.android.feature.lms.ui.coursedetail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.android.feature.lms.ui.components.CourseCoverImage
import com.android.feature.lms.ui.components.CourseStatusBadge
import com.android.feature.lms.ui.components.courseStatusStyle

internal val HeroCoverHeight = 180.dp

/**
 * Full-bleed cover banner, shared above the segmented tab bar regardless of which tab is
 * selected — matches iOS, where the stretchy hero cover sits above the Ringkasan/Pembelajaran
 * picker rather than being duplicated per tab. Everything else that used to live in this hero
 * (title, "Diampu oleh", about, stats) now belongs to the Ringkasan tab's own content, since iOS
 * scopes those to its Ringkasan tab too.
 *
 * As the item scrolls past the top of [listState]'s viewport, the cover zooms in slightly and
 * fades — a scroll-linked effect standing in for iOS's stretchy/pull-to-zoom hero (Compose has no
 * direct equivalent to SwiftUI's GeometryReader-driven overscroll stretch).
 */
@Composable
internal fun CoverBanner(coverImage: String, status: String, listState: LazyListState) {
    val background = MaterialTheme.colorScheme.background
    val heroHeightPx = with(LocalDensity.current) { HeroCoverHeight.toPx() }
    val scrollProgress by remember {
        derivedStateOf {
            val offsetPx = if (listState.firstVisibleItemIndex == 0) {
                listState.firstVisibleItemScrollOffset.toFloat()
            } else {
                heroHeightPx
            }
            (offsetPx / heroHeightPx).coerceIn(0f, 1f)
        }
    }

    Box(modifier = Modifier.fillMaxWidth().height(HeroCoverHeight).clipToBounds()) {
        CourseCoverImage(
            coverImage = coverImage,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = 1f - scrollProgress * 0.5f
                    scaleX = 1f + scrollProgress * 0.15f
                    scaleY = 1f + scrollProgress * 0.15f
                },
        )

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(40.dp)
                .background(Brush.verticalGradient(listOf(background.copy(alpha = 0f), background))),
        )

        val style = courseStatusStyle(status)
        if (style != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.8f)),
            ) {
                CourseStatusBadge(style)
            }
        }
    }
}
