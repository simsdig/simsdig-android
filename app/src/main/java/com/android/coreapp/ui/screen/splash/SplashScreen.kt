package com.android.coreapp.ui.screen.splash

import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.android.coreapp.R
import com.android.coreapp.ui.navigation.Screen
import kotlinx.coroutines.delay
import org.koin.androidx.compose.koinViewModel

@Composable
fun SplashScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: SplashViewModel = koinViewModel()
) {
    val splashState by viewModel.splashState.collectAsState()
    var startAnimation by remember { mutableStateOf(false) }
    var shouldFadeOut by remember { mutableStateOf(false) }

    val transition = updateTransition(targetState = startAnimation, label = "Splash Animation")

    val alphaAnim by transition.animateFloat(
        transitionSpec = { tween(durationMillis = 1000) },
        label = "Alpha Animation"
    ) { state -> if (state) 1f else 0f }

    val scaleAnim by transition.animateFloat(
        transitionSpec = { tween(durationMillis = 1000, easing = EaseOutCubic) },
        label = "Scale Animation"
    ) { state -> if (state) 1f else 0.8f }

    val fadeOutAlpha by animateFloatAsState(
        targetValue = if (shouldFadeOut) 0f else 1f,
        animationSpec = tween(durationMillis = 500),
        label = "Fade Out Animation"
    )

    LaunchedEffect(key1 = true) {
        startAnimation = true
    }

    LaunchedEffect(splashState) {
        when (splashState) {
            is SplashState.NavigateToSchoolSelection -> {
                delay(1500)
                shouldFadeOut = true
                delay(500)
                navController.navigate(Screen.SchoolSelection.route) {
                    popUpTo(Screen.Splash.route) { inclusive = true }
                }
            }
            is SplashState.NavigateToLogin -> {
                delay(1500)
                shouldFadeOut = true
                delay(500)
                navController.navigate(Screen.Login.route) {
                    popUpTo(Screen.Splash.route) { inclusive = true }
                }
            }
            is SplashState.NavigateToHome -> {
                delay(1500)
                shouldFadeOut = true
                delay(500)
                navController.navigate("main_screen") {
                    popUpTo(Screen.Splash.route) { inclusive = true }
                }
            }
            is SplashState.Error -> {
                delay(1500)
                shouldFadeOut = true
                delay(500)
                navController.navigate(Screen.SchoolSelection.route) {
                    popUpTo(Screen.Splash.route) { inclusive = true }
                }
            }
            else -> {}
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.simsdig_full),
            contentDescription = "Logo Core",
            modifier = Modifier
                .size(200.dp)
                .graphicsLayer {
                    scaleX = scaleAnim
                    scaleY = scaleAnim
                }
                .alpha(alphaAnim * fadeOutAlpha)
        )
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun SplashScreenPreview(modifier: Modifier = Modifier) {
    MaterialTheme {
        SplashScreen(navController = NavController(LocalContext.current))
    }
}

