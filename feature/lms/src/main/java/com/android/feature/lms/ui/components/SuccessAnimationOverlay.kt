package com.android.feature.lms.ui.components

import android.media.MediaPlayer
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.airbnb.lottie.RenderMode
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import com.android.feature.lms.R
import kotlinx.coroutines.delay

@Composable
fun SuccessAnimationOverlay(
    visible: Boolean,
    onFinished: () -> Unit,
    message: String? = null,
    modifier: Modifier = Modifier,
) {
    if (!visible) return

    val context = LocalContext.current
    val reduceMotion = remember {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    }

    DisposableEffect(Unit) {
        var player: MediaPlayer? = MediaPlayer.create(context, R.raw.success_sound)
        player?.setOnCompletionListener {
            it.release()
            player = null
        }
        player?.start()
        onDispose {
            player?.let {
                try {
                    it.stop()
                } catch (_: IllegalStateException) {
                    // Already released.
                }
                it.release()
            }
            player = null
        }
    }

    val confetti by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.confeti))
    val success by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.success))

    val confettiProgress by animateLottieCompositionAsState(
        composition = confetti,
        iterations = 1,
        isPlaying = !reduceMotion,
    )
    val successProgress by animateLottieCompositionAsState(
        composition = success,
        iterations = 1,
        isPlaying = !reduceMotion,
    )

    val containerAlpha = remember { Animatable(if (reduceMotion) 1f else 0f) }
    var dismissed by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (!reduceMotion) containerAlpha.animateTo(1f, tween(durationMillis = 300))
    }

    val animationsDone = !reduceMotion &&
        confetti != null && success != null &&
        confettiProgress >= 1f && successProgress >= 1f

    LaunchedEffect(animationsDone) {
        if (!animationsDone || dismissed) return@LaunchedEffect
        dismissed = true
        containerAlpha.animateTo(0f, tween(durationMillis = 400))
        onFinished()
    }

    LaunchedEffect(Unit) {
        if (reduceMotion) {
            delay(900)
            if (!dismissed) {
                dismissed = true
                onFinished()
            }
        }
    }

    // Dismiss even if an asset fails to load, so the overlay cannot trap the screen.
    LaunchedEffect(Unit) {
        delay(6000)
        if (!dismissed) {
            dismissed = true
            containerAlpha.snapTo(0f)
            onFinished()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = containerAlpha.value }
            .background(Color.Black.copy(alpha = 0.5f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {},
        contentAlignment = Alignment.Center,
    ) {
        if (!reduceMotion) {
            LottieAnimation(
                composition = confetti,
                progress = { confettiProgress },
                modifier = Modifier.fillMaxSize(),
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            LottieAnimation(
                composition = success,
                progress = { if (reduceMotion) 1f else successProgress },
                // Software: some GPUs draw a green glitch on this asset's `gf` layers.
                renderMode = RenderMode.SOFTWARE,
                modifier = Modifier.size(200.dp),
            )
            if (message != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
            }
        }
    }
}
