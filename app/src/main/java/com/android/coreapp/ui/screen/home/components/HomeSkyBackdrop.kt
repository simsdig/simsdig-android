package com.android.coreapp.ui.screen.home.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.StartOffsetType
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.theme.DarkAppColors
import com.android.core.designsystem.theme.LocalAppColors
import com.android.coreapp.R
import kotlinx.coroutines.delay
import kotlin.random.Random

/**
 * Decorative sky behind the Home header (mirrors iOS's HomeSkyBackdrop): a few clouds drift
 * left-to-right at their own size/speed; at night a starfield twinkles and two shooting stars
 * streak by at random intervals. Purely ambient — non-interactive, confined to the header's
 * bounds, and meant to sit behind the header content. The daytime leaf ([HomeLeafOverlay]) lives
 * separately, over the Layanan Utama grid further down the screen.
 */
@Composable
fun HomeSkyBackdrop(modifier: Modifier = Modifier) {
    val isDark = LocalAppColors.current === DarkAppColors

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        // The streaks below are sized and placed as fractions of a width, and those fractions were
        // authored against a phone header. Measured against the whole sky on a 1280dp landscape
        // window they make a ~950dp streak whose centre lands ~370dp under a header barely 120dp
        // tall: scaled up, then clipped away to nothing. Measuring them against the width the
        // header content is bounded to keeps them the size and in the place they have on a phone,
        // which is narrower than the cap, so nothing changes there. The clouds still drift across
        // the full sky, which is what they are for.
        val decorationWidth = maxWidth.coerceAtMost(Dimens.MAX_CONTENT_WIDTH)

        if (isDark) {
            StarsLayer()
        }

        CloudsLayer(containerWidth = maxWidth, isDark = isDark)

        if (isDark) {
            // Falls from near the status-bar/battery area down toward the widget row.
            ShootingStarLayer(
                containerWidth = decorationWidth,
                xFraction = 0.80f,
                yFraction = 0.29f,
                sizeFraction = 0.74f
            )
            // Smaller/fainter, above the greeting.
            ShootingStarLayer(
                containerWidth = decorationWidth,
                xFraction = 0.25f,
                yFraction = 0.16f,
                sizeFraction = 0.5f
            )
        }
    }
}

// ---------- Clouds (day & night) ----------

private data class CloudSpec(
    val size: Dp,
    val y: Dp,
    val durationMs: Int,
    val phase: Float,
    val flip: Boolean
)

/**
 * A handful of clouds at varied sizes, heights and speeds so no two read as the same stamp.
 * [CloudSpec.phase] (initial position in the drift cycle) and [CloudSpec.y] are deliberately
 * irregular, not evenly stepped, so the spread reads as an organic sky. Mirrors iOS's `clouds`.
 */
private val CloudSpecs = listOf(
    CloudSpec(size = 78.dp, y = 5.dp, durationMs = 151_000, phase = 0.11f, flip = false),
    CloudSpec(size = 44.dp, y = 18.dp, durationMs = 248_000, phase = 0.71f, flip = true),
    CloudSpec(size = 62.dp, y = (-6).dp, durationMs = 184_000, phase = 0.29f, flip = false),
    CloudSpec(size = 36.dp, y = 24.dp, durationMs = 298_000, phase = 0.87f, flip = true),
    CloudSpec(size = 52.dp, y = 10.dp, durationMs = 214_000, phase = 0.40f, flip = false),
)

@Composable
private fun CloudsLayer(containerWidth: Dp, isDark: Boolean) {
    val rawRes = if (isDark) R.raw.cloud_dark else R.raw.cloud
    val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(rawRes))
    val progress by animateLottieCompositionAsState(
        composition = composition,
        iterations = LottieConstants.IterateForever
    )

    CloudSpecs.forEach { spec ->
        val travel = containerWidth + spec.size
        val transition = rememberInfiniteTransition(label = "cloudDrift")
        val driftProgress by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = spec.durationMs, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
                initialStartOffset = StartOffset(
                    offsetMillis = (spec.phase * spec.durationMs).toInt(),
                    offsetType = StartOffsetType.FastForward
                )
            ),
            label = "cloudDriftProgress"
        )
        val x = -spec.size + travel * driftProgress

        LottieAnimation(
            composition = composition,
            progress = { progress },
            modifier = Modifier
                .size(spec.size)
                .offset(x = x, y = spec.y)
                .graphicsLayer { scaleX = if (spec.flip) -1f else 1f }
        )
    }
}

// ---------- Stars (night) ----------

@Composable
private fun StarsLayer() {
    val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.stars))
    val progress by animateLottieCompositionAsState(
        composition = composition,
        iterations = LottieConstants.IterateForever
    )
    LottieAnimation(
        composition = composition,
        progress = { progress },
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize()
    )
}

// ---------- Shooting stars (night) ----------

/**
 * A pale streak that plays once, then waits a random 5-20s before streaking again — irregular,
 * not a fixed cadence. Positioned as a fraction of the header's bounds so it scales across
 * screen sizes; [xFraction]/[yFraction] locate its center, [sizeFraction] its width/height as a
 * fraction of [containerWidth].
 */
@Composable
private fun ShootingStarLayer(
    containerWidth: Dp,
    xFraction: Float,
    yFraction: Float,
    sizeFraction: Float
) {
    var pass by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(Random.nextLong(5_000, 20_000))
            pass++
        }
    }
    // Only plays after its first random trigger — nothing renders (or streaks) before that.
    if (pass == 0) return

    key(pass) {
        val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.shooting_star))
        val progress by animateLottieCompositionAsState(composition, iterations = 1)
        val size = containerWidth * sizeFraction
        LottieAnimation(
            composition = composition,
            progress = { progress },
            modifier = Modifier
                .size(size)
                .offset(
                    x = containerWidth * xFraction - size / 2,
                    y = containerWidth * yFraction - size / 2
                )
        )
    }
}

// ---------- Leaf (day) ----------

/**
 * A single leaf blown across the Layanan Utama grid — the daytime counterpart to the header's
 * night stars, placed there instead of the header so it drifts behind/between the service tiles.
 * Plays once, then waits [LEAF_REPLAY_INTERVAL_MS] before replaying — a rare accent, not a
 * constant presence. No-ops in dark mode, which has its own night-sky decoration.
 */
@Composable
fun HomeLeafOverlay(modifier: Modifier = Modifier) {
    val isDark = LocalAppColors.current === DarkAppColors
    if (isDark) return

    var pass by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(LEAF_REPLAY_INTERVAL_MS)
            pass++
        }
    }

    key(pass) {
        val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.leaf))
        val progress by animateLottieCompositionAsState(composition, iterations = 1)
        LottieAnimation(
            composition = composition,
            progress = { progress },
            modifier = modifier
                .fillMaxWidth()
                .aspectRatio(1520f / 760f)
        )
    }
}

private const val LEAF_REPLAY_INTERVAL_MS = 50_000L
