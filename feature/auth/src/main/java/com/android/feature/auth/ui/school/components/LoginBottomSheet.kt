package com.android.feature.auth.ui.school.components

import android.os.SystemClock
import android.util.Log
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.feature.auth.R
import com.android.feature.auth.ui.components.LoginWebView
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginBottomSheet(
    loginUrl: String,
    schoolName: String,
    openedAtElapsedMs: Long?,
    onDismiss: () -> Unit,
    onTokenReceived: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true
    )

    val perfTag = "LoginBottomSheetPerf"
    var isPageLoading by remember { mutableStateOf(true) }
    var shouldComposeWebView by remember(loginUrl) { mutableStateOf(false) }

    LaunchedEffect(loginUrl, openedAtElapsedMs) {
        isPageLoading = true
        shouldComposeWebView = false
        val openedAt = openedAtElapsedMs ?: SystemClock.elapsedRealtime()
        Log.d(perfTag, "Sheet visible in ${SystemClock.elapsedRealtime() - openedAt}ms")
        delay(180)
        shouldComposeWebView = true
        Log.d(perfTag, "WebView initialization enabled at ${SystemClock.elapsedRealtime() - openedAt}ms")
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Login",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = CustomFontFamily,
                        color = TextPrimaryLight
                    )
                    Text(
                        text = schoolName,
                        fontSize = 13.sp,
                        fontFamily = CustomFontFamily,
                        color = TextSecondaryLight
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_close_24),
                        contentDescription = "Tutup",
                        modifier = Modifier.size(24.dp),
                        tint = TextSecondaryLight
                    )
                }
            }

            HorizontalDivider(color = DividerLight, thickness = 0.5.dp)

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

            // WebView content
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
            ) {
                if (shouldComposeWebView) {
                    LoginWebView(
                        url = loginUrl,
                        modifier = Modifier.fillMaxSize(),
                        onTokenReceived = onTokenReceived,
                        onWebViewCreated = {
                            val openedAt = openedAtElapsedMs
                            if (openedAt != null) {
                                Log.d(
                                    perfTag,
                                    "AndroidView factory created in ${SystemClock.elapsedRealtime() - openedAt}ms"
                                )
                            }
                        },
                        onPageStarted = { url ->
                            isPageLoading = true
                            val openedAt = openedAtElapsedMs
                            if (openedAt != null) {
                                Log.d(
                                    perfTag,
                                    "onPageStarted in ${SystemClock.elapsedRealtime() - openedAt}ms | $url"
                                )
                            } else {
                                Log.d("LoginBottomSheet", "Page started: $url")
                            }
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
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Menyiapkan halaman login...",
                            fontFamily = CustomFontFamily,
                            fontSize = 14.sp,
                            color = TextSecondaryLight
                        )
                    }
                }
            }
        }
    }
}
