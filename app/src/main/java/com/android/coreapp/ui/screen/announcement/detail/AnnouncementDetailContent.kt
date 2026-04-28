package com.android.coreapp.ui.screen.announcement.detail

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil3.compose.AsyncImage
import com.android.coreapp.R
import com.android.coreapp.ui.components.LoadingAnimation
import com.android.coreapp.ui.theme.*
import com.android.domain.common.Constant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnnouncementDetailContent(
    uiState: AnnouncementDetailUiState,
    onEvent: (AnnouncementDetailEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val announcement = uiState.announcement

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Detail Pengumuman",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 18.sp,
                        fontFamily = CustomFontFamily,
                        color = TextPrimaryLight
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { onEvent(AnnouncementDetailEvent.NavigateBack) }) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_back),
                            contentDescription = "Kembali",
                            tint = TextPrimaryLight
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BackgroundPaperLight
                )
            )
        },
        containerColor = BackgroundDefaultLight
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            if (uiState.isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    LoadingAnimation(modifier = Modifier.size(100.dp))
                }
            } else if (announcement != null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                ) {
                    if (!announcement.imageUrl.isNullOrEmpty()) {
                        AsyncImage(
                            model = announcement.imageUrl,
                            contentDescription = announcement.title,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(240.dp),
                            contentScale = ContentScale.Crop
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Surface(
                            color = Primary.copy(alpha = 0.1f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = formatDate(announcement.date),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                fontFamily = CustomFontFamily
                            )
                        }

                        Text(
                            text = announcement.title,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimaryLight,
                            fontFamily = CustomFontFamily,
                            lineHeight = 30.sp
                        )

                        HorizontalDivider(color = DividerLight, thickness = 0.5.dp)

                        HtmlText(html = announcement.content)
                        
                        Spacer(modifier = Modifier.height(32.dp))
                    }
                }
            } else if (uiState.error != null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(text = uiState.error, color = Error)
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun HtmlText(html: String, modifier: Modifier = Modifier) {
    var webViewHeight by remember { mutableStateOf(200) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val styledHtml = remember(html) {
        """
        <!DOCTYPE html>
        <html>
        <head>
            <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
            <style>
                body {
                    font-family: -apple-system, sans-serif;
                    color: #303030;
                    font-size: 15px;
                    line-height: 1.7;
                    margin: 0;
                    padding: 0;
                    background-color: transparent;
                }
                img {
                    max-width: 100%;
                    height: auto !important;
                    border-radius: 12.dp;
                    margin: 16px 0;
                    display: block;
                }
                p { margin-bottom: 16px; }
                a { color: #0088FF; text-decoration: none; font-weight: 600; }
                iframe { max-width: 100%; border-radius: 8px; }
            </style>
            <script>
                function sendHeight() {
                    Android.onHeight(document.body.scrollHeight);
                }
                window.onload = sendHeight;
                window.onresize = sendHeight;
            </script>
        </head>
        <body onload="sendHeight()">
            $html
        </body>
        </html>
        """.trimIndent()
    }

    AndroidView(
        modifier = modifier
            .fillMaxWidth()
            .height(webViewHeight.dp),
        factory = { ctx ->
            WebView(ctx).apply {
                setBackgroundColor(0) // Transparent
                isVerticalScrollBarEnabled = false
                isHorizontalScrollBarEnabled = false
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                
                addJavascriptInterface(object {
                    @JavascriptInterface
                    fun onHeight(height: Int) {
                        scope.launch(Dispatchers.Main) {
                            if (height > 0) {
                                // ScrollHeight in CSS pixels is roughly equivalent to DP
                                webViewHeight = height
                            }
                        }
                    }
                }, "Android")

                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                        val url = request?.url?.toString()
                        if (url != null) {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                            context.startActivity(intent)
                        }
                        return true
                    }
                }
            }
        },
        update = { webView ->
            if (webView.tag != styledHtml) {
                webView.loadDataWithBaseURL(Constant.BASE_URL_WP, styledHtml, "text/html", "utf-8", null)
                webView.tag = styledHtml
            }
        }
    )
}

private fun formatDate(dateStr: String): String {
    return try {
        val inputFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault())
        val outputFormat = SimpleDateFormat("EEEE, d MMMM yyyy", Locale("id", "ID"))
        val date = inputFormat.parse(dateStr)
        outputFormat.format(date ?: Date())
    } catch (e: Exception) {
        dateStr
    }
}
