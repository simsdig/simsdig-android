package com.android.coreapp.ui.screen.login

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.coreapp.ui.components.LoadingAnimation
import com.android.coreapp.ui.components.LoginWebView
import com.android.coreapp.ui.theme.BackgroundDefaultLight
import com.android.domain.common.SchoolProvider

@Composable
fun LoginContent(
    uiState: LoginUiState,
    onEvent: (LoginEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val baseUrl = SchoolProvider.getCurrentBaseUrl()
    val loginUrl = "${baseUrl}login?isMobile=true"

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
        ) {
            LoginWebView(
                modifier = Modifier.fillMaxSize(),
                url = loginUrl,
                onTokenReceived = { token ->
                    onEvent(LoginEvent.OnTokenReceived(token))
                },
                onPageStarted = { url ->
                    Log.d("LoginContent", "Page started: $url")
                },
                onPageFinished = { url ->
                    Log.d("LoginContent", "Page finished: $url")
                },
                onError = { error ->
                    Log.e("LoginContent", "WebView error: $error")
                },
            )

            if (uiState.isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(BackgroundDefaultLight),
                    contentAlignment = Alignment.Center
                ) {
                    LoadingAnimation(
                        modifier = Modifier.size(300.dp),
                        shouldFadeOut = false
                    )
                }
            }
        }

        uiState.errorMessage?.let { error ->
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = error,
                    modifier = Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}
