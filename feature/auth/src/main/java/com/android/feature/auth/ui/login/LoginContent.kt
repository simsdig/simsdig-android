package com.android.feature.auth.ui.login

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.components.LoadingAnimation
import com.android.feature.auth.ui.components.GoogleSignInButton
import com.android.feature.auth.ui.components.LoginWebView
import com.android.core.designsystem.theme.BackgroundBodySolid
import com.android.core.common.SchoolProvider

@Composable
fun LoginContent(
    uiState: LoginUiState,
    onTokenReceived: (String) -> Unit,
    onGoogleSignInClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val baseUrl = SchoolProvider.getCurrentBaseUrl()
    val loginUrl = "${baseUrl}login?isMobile=true"

    Column(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            LoginWebView(
                modifier = Modifier.fillMaxSize(),
                url = loginUrl,
                onTokenReceived = { token ->
                    onTokenReceived(token)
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
                        .background(BackgroundBodySolid),
                    contentAlignment = Alignment.Center
                ) {
                    LoadingAnimation(
                        modifier = Modifier.size(300.dp),
                        shouldFadeOut = false
                    )
                }
            }

            uiState.errorMessage?.let { error ->
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(16.dp)
                        // Wrap content the Box already centres, so a plain cap is enough: the
                        // message wraps at a readable width instead of spanning a tablet.
                        .widthIn(max = Dimens.MAX_CONTENT_WIDTH),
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

        // Native Google sign-in — alternative to the WebView login above.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(BackgroundBodySolid)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
            GoogleSignInButton(
                onClick = onGoogleSignInClick,
                enabled = !uiState.isLoading
            )
        }
    }
}
