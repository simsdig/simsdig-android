package com.android.feature.lms.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.adaptive.contentWidth

/**
 * Animated shimmer sweep used to build skeleton placeholders. Kept local to :feature:lms because
 * :app's Shimmer isn't importable across the module boundary (same pattern as other feature modules).
 */
fun Modifier.shimmerEffect(): Modifier = composed {
    val base = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    val highlight = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f)
    val shimmerColors = listOf(base, highlight, base)

    val transition = rememberInfiniteTransition(label = "shimmer")
    val translate by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "shimmerTranslate",
    )

    background(
        Brush.linearGradient(
            colors = shimmerColors,
            start = Offset.Zero,
            end = Offset(x = translate, y = translate),
        ),
    )
}

private fun Modifier.shimmerBar(): Modifier = clip(RoundedCornerShape(4.dp)).shimmerEffect()

/** Skeleton mirroring the compact widget [CourseCard] while the course grid loads. */
@Composable
fun CourseCardGridShimmer(modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
        ) {
            // Cover tile.
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).shimmerEffect())
            Spacer(Modifier.height(12.dp))
            // Title.
            Box(Modifier.fillMaxWidth(0.8f).height(16.dp).shimmerBar())
            Spacer(Modifier.height(8.dp))
            // Teacher/rombel.
            Box(Modifier.fillMaxWidth(0.5f).height(11.dp).shimmerBar())
            Spacer(Modifier.height(12.dp))
            // Progress bar.
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
                    .shimmerEffect(),
            )
        }
    }
}

/**
 * A grid of [CourseCardGridShimmer] placeholders on the same [courseGridColumns] as the real course
 * grid, so the skeleton does not reflow the moment the courses arrive.
 */
@Composable
fun CourseGridShimmer(modifier: Modifier = Modifier, count: Int = 6) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(courseGridColumns()),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        userScrollEnabled = false,
    ) {
        items(count) { CourseCardGridShimmer() }
    }
}

/**
 * Skeleton mimicking a material/assignment row while a course-detail tab loads. Bounded to the same
 * width as the rows it stands in for, so the list does not shift sideways when they load.
 */
@Composable
fun LmsRowsShimmer(modifier: Modifier = Modifier, count: Int = 6) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .contentWidth(),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        repeat(count) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(24.dp).clip(RoundedCornerShape(6.dp)).shimmerEffect())
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Box(Modifier.fillMaxWidth(0.8f).height(14.dp).shimmerBar())
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.fillMaxWidth(0.4f).height(11.dp).shimmerBar())
                }
            }
        }
    }
}
