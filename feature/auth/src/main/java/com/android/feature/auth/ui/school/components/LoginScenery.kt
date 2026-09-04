package com.android.feature.auth.ui.school.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.theme.DarkAppColors
import com.android.core.designsystem.theme.LocalAppColors
import com.android.core.designsystem.theme.SkyGradientBottom
import com.android.core.designsystem.theme.SkyGradientTop
import com.android.feature.auth.R
import kotlinx.coroutines.delay
import kotlin.random.Random

/**
 * The Login scene's backdrop: a top-lit vertical gradient canvas (day) / starfield (night), plus
 * a drifting leaf by day or an occasional shooting star by night. Mirrors iOS's
 * OnboardingBackground — day and night are exact counterparts of each other, so only one of
 * leaf/stars ever shows.
 */
@Composable
fun LoginBackdrop(modifier: Modifier = Modifier, showLeaf: Boolean = true, leafTopInset: Dp = 0.dp) {
    val isDark = LocalAppColors.current === DarkAppColors

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(SkyGradientTop, SkyGradientBottom)))
    ) {
        if (isDark) {
            // The starfield and the leaf are fixed artboards drawn at whatever width they are
            // given. Capped, they keep roughly their phone size over the sign-in column instead of
            // being blown up to a tablet's full width and clipped by the bottom of the window.
            StarsBackdrop(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .contentWidth()
            )
            ShootingStarBackdrop(modifier = Modifier.matchParentSize())
        } else if (showLeaf) {
            LeafBackdrop(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .contentWidth()
                    .padding(top = leafTopInset)
            )
        }
    }
}

@Composable
private fun StarsBackdrop(modifier: Modifier = Modifier) {
    val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.stars))
    val progress by animateLottieCompositionAsState(
        composition = composition,
        iterations = LottieConstants.IterateForever
    )
    LottieAnimation(
        composition = composition,
        progress = { progress },
        modifier = modifier.aspectRatio(1f)
    )
}

/** A pale streak that plays once, then waits a random 6-18s before streaking again. */
@Composable
private fun ShootingStarBackdrop(modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier = modifier) {
        var pass by remember { mutableIntStateOf(0) }
        LaunchedEffect(Unit) {
            while (true) {
                delay(Random.nextLong(6_000, 18_000))
                pass++
            }
        }
        if (pass == 0) return@BoxWithConstraints

        key(pass) {
            val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.shooting_star))
            val progress by animateLottieCompositionAsState(composition, iterations = 1)
            // Sized and placed off the shorter edge rather than off the width. On a phone that is
            // still the width, so nothing moves; on a landscape tablet the streak stays inside the
            // window instead of being thrown off the right edge and down past the card.
            val basis = minOf(maxWidth, maxHeight)
            val size = basis * 0.6f
            LottieAnimation(
                composition = composition,
                progress = { progress },
                modifier = Modifier
                    .size(size)
                    .offset(x = basis * 0.5f, y = basis * 0.16f)
            )
        }
    }
}

/** One leaf blown across the sky, replayed every 45s — a rare accent, not a constant presence. */
@Composable
private fun LeafBackdrop(modifier: Modifier = Modifier) {
    var pass by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(45_000L)
            pass++
        }
    }
    key(pass) {
        val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.leaf))
        val progress by animateLottieCompositionAsState(composition, iterations = 1)
        LottieAnimation(
            composition = composition,
            progress = { progress },
            modifier = modifier.aspectRatio(1520f / 760f)
        )
    }
}

/**
 * The band above the mascots: clouds on the leading edge, sun or moon on the trailing one.
 * A third cloud fills the day sky (night has the starfield instead).
 */
@Composable
fun SkylineView(modifier: Modifier = Modifier, cloudSize: Dp = 64.dp, skySize: Dp = 56.dp) {
    val isDark = LocalAppColors.current === DarkAppColors

    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        CloudCluster(
            isDark = isDark,
            baseSize = cloudSize,
            modifier = Modifier.weight(1f)
        )
        SkyOrb(isDark = isDark, size = skySize)
    }
}

@Composable
private fun CloudCluster(isDark: Boolean, baseSize: Dp, modifier: Modifier = Modifier) {
    val rawRes = if (isDark) R.raw.cloud_dark else R.raw.cloud
    val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(rawRes))
    val progress by animateLottieCompositionAsState(
        composition = composition,
        iterations = LottieConstants.IterateForever
    )

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(baseSize * 0.06f)
    ) {
        LottieAnimation(
            composition = composition,
            progress = { progress },
            modifier = Modifier.size(baseSize)
        )
        LottieAnimation(
            composition = composition,
            progress = { progress },
            modifier = Modifier
                .padding(top = baseSize * 0.42f)
                .size(baseSize * 0.68f)
                .graphicsLayer { scaleX = -1f }
        )
        if (!isDark) {
            LottieAnimation(
                composition = composition,
                progress = { progress },
                modifier = Modifier
                    .padding(top = baseSize * 0.14f)
                    .size(baseSize * 0.45f)
            )
        }
    }
}

/** Sun by day, moon by night — both square artboards, so the size holds across the swap. */
@Composable
private fun SkyOrb(isDark: Boolean, size: Dp, modifier: Modifier = Modifier) {
    val rawRes = if (isDark) R.raw.moon else R.raw.sun
    val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(rawRes))
    val progress by animateLottieCompositionAsState(
        composition = composition,
        iterations = LottieConstants.IterateForever
    )
    LottieAnimation(
        composition = composition,
        progress = { progress },
        modifier = modifier.size(size)
    )
}

/**
 * A mascot hugging each side of the container, facing inward toward the card. Separate dark
 * artboards rather than a runtime tint — the shading is baked into the art.
 */
@Composable
fun MascotPairView(modifier: Modifier = Modifier, height: Dp = 140.dp) {
    val isDark = LocalAppColors.current === DarkAppColors

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Mascot(
            rawRes = if (isDark) R.raw.mascot_ball_dark else R.raw.mascot_ball,
            aspectRatio = 720f / 832f,
            height = height
        )
        Mascot(
            rawRes = if (isDark) R.raw.mascot_flag_dark else R.raw.mascot_flag,
            aspectRatio = 942f / 728f,
            height = height
        )
    }
}

@Composable
private fun Mascot(rawRes: Int, aspectRatio: Float, height: Dp) {
    val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(rawRes))
    val progress by animateLottieCompositionAsState(
        composition = composition,
        iterations = LottieConstants.IterateForever
    )
    LottieAnimation(
        composition = composition,
        progress = { progress },
        modifier = Modifier
            .height(height)
            .aspectRatio(aspectRatio)
    )
}
