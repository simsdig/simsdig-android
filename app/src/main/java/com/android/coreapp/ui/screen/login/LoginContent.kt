package com.android.coreapp.ui.screen.login

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.android.coreapp.ui.components.LoadingAnimation
import com.android.coreapp.ui.components.LoginWebView
import com.android.coreapp.ui.theme.BackgroundDefaultLight
import com.android.domain.common.Constant

@Composable
fun LoginContent(
    uiState: LoginUiState,
    onEvent: (LoginEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val loginUrl = "${Constant.BASE_URL}/login?isMobile=true"

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundDefaultLight),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp)),
            shadowElevation = 8.dp,
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(600.dp)
            ) {
                LoginWebView(
                    modifier = Modifier.fillMaxSize(),
                    url = loginUrl,
                    onSessionTokenReceived = { token, data ->
                        onEvent(LoginEvent.OnSessionReceived(token, data))
                    },
                    onPageStarted = { url ->
                        Log.d("LoginContent", "Page started: $url")
                        val path = url.toUri().path ?: ""
                        Log.d("LoginContent", "Path: $path")
                    },
                    onPageFinished = { url ->
                        Log.d("LoginContent", "Page finished: $url")
                    },
                    onError = { error ->
                        Log.e("LoginContent", "WebView error: $error")
                        // Optional: onEvent(LoginEvent.ShowError(error))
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
                
                // Auto clear error effect could be handled in parent, 
                // or we can add a clickable to dismiss
            }
        }
    }
}
