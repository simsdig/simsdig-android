package com.android.feature.auth.ui.school.components

import android.util.Log
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.feature.auth.R
import com.android.feature.auth.ui.components.LoginWebView
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextSecondaryLight

/**
 * Hosts the school's web login in a bottom sheet with minimal chrome — just a close affordance
 * and a thin loading indicator, no title/header block. This is Android's stand-in for iOS's
 * system browser sheet (ASWebAuthenticationSession), which shows no app-drawn UI of its own
 * either; we keep our own WebView (see project memory on the cookieless exchange) but drop the
 * "Login" + school-name header to read the same way: it's just the login page, not a screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginBottomSheet(
    loginUrl: String,
    onDismiss: () -> Unit,
    onTokenReceived: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true
    )

    var isPageLoading by remember { mutableStateOf(true) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Loading indicator
            AnimatedVisibility(
                visible = isPageLoading,
                enter = fadeIn(animationSpec = tween(200)),
                exit = fadeOut(animationSpec = tween(400))
            ) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = Primary,
                    trackColor = Primary.copy(alpha = 0.15f),
                    strokeCap = StrokeCap.Round
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
            ) {
                LoginWebView(
                    url = loginUrl,
                    modifier = Modifier.fillMaxSize(),
                    onTokenReceived = onTokenReceived,
                    onPageStarted = { url ->
                        isPageLoading = true
                        Log.d("LoginBottomSheet", "Page started: $url")
                    },
                    onPageFinished = { url ->
                        isPageLoading = false
                        Log.d("LoginBottomSheet", "Page finished: $url")
                    },
                    onError = { error ->
                        isPageLoading = false
                        Log.e("LoginBottomSheet", "WebView error: $error")
                    }
                )

                // Minimal close affordance — the sheet has no title/header to hang it off of.
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_close_24),
                        contentDescription = "Tutup",
                        modifier = Modifier.size(24.dp),
                        tint = TextSecondaryLight
                    )
                }
            }
        }
    }
}
