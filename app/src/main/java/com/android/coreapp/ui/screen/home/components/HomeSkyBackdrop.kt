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
import com.android.core.designsystem.theme.DarkAppColors
import com.android.core.designsystem.theme.LocalAppColors
import com.android.coreapp.R
import kotlinx.coroutines.delay
import kotlin.random.Random

@Composable
fun HomeSkyBackdrop(modifier: Modifier = Modifier) {
    val isDark = LocalAppColors.current === DarkAppColors

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        if (isDark) {
            StarsLayer()
        }

        CloudsLayer(containerWidth = maxWidth, isDark = isDark)

        if (isDark) {
            ShootingStarLayer(
                containerWidth = maxWidth,
                xFraction = 0.80f,
                yFraction = 0.29f,
                sizeFraction = 0.74f
            )
            ShootingStarLayer(
                containerWidth = maxWidth,
                xFraction = 0.25f,
                yFraction = 0.16f,
                sizeFraction = 0.5f
            )
        }
    }
}

private data class CloudSpec(
    val size: Dp,
    val y: Dp,
    val durationMs: Int,
    val phase: Float,
    val flip: Boolean
)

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
