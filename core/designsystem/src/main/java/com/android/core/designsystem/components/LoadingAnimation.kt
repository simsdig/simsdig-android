package com.android.core.designsystem.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.rememberLottieComposition
import com.android.core.designsystem.R

@Composable
fun LoadingAnimation(
    modifier: Modifier = Modifier,
    shouldFadeOut: Boolean = false
) {
    val composition by rememberLottieComposition(
        LottieCompositionSpec.RawRes(R.raw.loading_animation)
    )

    // Fade out animation
    val fadeOutAlpha by animateFloatAsState(
        targetValue = if (shouldFadeOut) 0f else 1f,
        animationSpec = tween(durationMillis = 500),
        label = "Fade Out Animation"
    )

    LottieAnimation(
        composition = composition,
        iterations = LottieConstants.IterateForever,
        modifier = modifier
            .size(300.dp)
            .graphicsLayer(
                scaleX = 1.15f,
                scaleY = 1.15f
            )
            .alpha(fadeOutAlpha)
    )
}
