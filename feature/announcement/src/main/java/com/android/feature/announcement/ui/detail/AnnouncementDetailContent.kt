package com.android.feature.announcement.ui.detail

import android.annotation.SuppressLint
import android.content.Intent
import android.provider.Settings
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import androidx.core.text.HtmlCompat
import coil3.compose.AsyncImage
import com.android.core.designsystem.components.LoadingAnimation
import com.android.core.designsystem.components.toast.ToastManager
import com.android.core.designsystem.components.toast.ToastType
import com.android.core.designsystem.theme.*
import com.android.feature.announcement.R
import com.android.feature.announcement.domain.model.PostAttachment
import com.android.feature.announcement.ui.components.AttachmentDocumentList
import com.android.feature.announcement.ui.components.AttachmentGallery
import com.android.feature.announcement.ui.components.CategoryBadge
import com.android.feature.announcement.ui.components.PinnedBadge
import com.android.feature.announcement.ui.components.SectionHeader
import com.android.feature.announcement.ui.components.TagChip
import com.android.feature.announcement.ui.components.estimateReadingTime
import com.android.feature.announcement.ui.components.formatIsoDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnnouncementDetailContent(
    uiState: AnnouncementDetailUiState,
    onBack: () -> Unit,
    onOpenAttachment: (PostAttachment) -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val context = LocalContext.current
    val announcement = uiState.announcement

    val progressFraction by remember {
        derivedStateOf {
            val max = scrollState.maxValue
            if (max <= 0) 0f else (scrollState.value.toFloat() / max).coerceIn(0f, 1f)
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            Column {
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
                        IconButton(onClick = { onBack() }) {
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
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(BackgroundPaperLight)
                ) {
                    if (progressFraction > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progressFraction)
                                .fillMaxHeight()
                                .background(Primary)
                        )
                    }
                }
            }
        },
        containerColor = BackgroundDefaultLight
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            when {
                uiState.isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        LoadingAnimation(modifier = Modifier.size(100.dp))
                    }
                }

                announcement != null -> {
                    // Skipped when system animations are off (reduced motion), and in a preview, which has no settings.
                    val inspection = LocalInspectionMode.current
                    val animationsEnabled = remember {
                        !inspection && Settings.Global.getFloat(
                            context.contentResolver,
                            Settings.Global.ANIMATOR_DURATION_SCALE,
                            1f
                        ) != 0f
                    }
                    var appeared by remember { mutableStateOf(!animationsEnabled) }
                    LaunchedEffect(Unit) { appeared = true }
                    val enter by animateFloatAsState(
                        targetValue = if (appeared) 1f else 0f,
                        animationSpec = tween(durationMillis = 280),
                        label = "bodyEnter"
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(280.dp)
                        ) {
                            if (!announcement.coverImageUrl.isNullOrEmpty()) {
                                AsyncImage(
                                    model = announcement.coverImageUrl,
                                    contentDescription = announcement.title,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop,
                                    placeholder = painterResource(R.drawable.placeholder_img),
                                    fallback = painterResource(R.drawable.placeholder_img),
                                    error = painterResource(R.drawable.placeholder_img)
                                )
                            } else {
                                NoCoverBackdrop()
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colorStops = arrayOf(
                                                0.0f to Color.Black.copy(alpha = 0.28f),
                                                0.30f to Color.Transparent,
                                                0.55f to Color.Transparent,
                                                1.0f to Color.Black.copy(alpha = 0.88f)
                                            )
                                        )
                                    )
                            )

                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (announcement.category != null || announcement.pinned) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        announcement.category?.let { category ->
                                            CategoryBadge(name = category.name)
                                        }
                                        if (announcement.pinned) {
                                            PinnedBadge()
                                        }
                                    }
                                }
                                Text(
                                    text = announcement.title,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = WhiteNeutral,
                                    fontFamily = CustomFontFamily,
                                    lineHeight = 32.sp,
                                    maxLines = 4
                                )
                                MetaRow(
                                    publishedAt = announcement.publishedAt,
                                    contentHtml = announcement.contentHtml
                                )
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    alpha = enter
                                    translationY = (1f - enter) * 12.dp.toPx()
                                }
                                .padding(horizontal = 20.dp, vertical = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            HtmlText(html = announcement.contentHtml)

                            if (announcement.tags.isNotEmpty()) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    announcement.tags.forEach { tag ->
                                        TagChip(name = tag.name)
                                    }
                                }
                            }

                            val photos = announcement.photos
                            val documents = announcement.documents
                            if (photos.isNotEmpty() || documents.isNotEmpty()) {
                                HorizontalDivider(color = DividerLight, thickness = 0.5.dp)
                                SectionHeader(title = "Lampiran")
                                AttachmentGallery(photos = photos, onPhotoClick = onOpenAttachment)
                                AttachmentDocumentList(documents = documents, onDocumentClick = onOpenAttachment)
                            }

                            Spacer(modifier = Modifier.height(32.dp))
                        }
                    }
                }

                uiState.isNotFound -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_megaphone),
                            contentDescription = null,
                            tint = TextSecondaryLight,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Pengumuman tidak ditemukan",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimaryLight,
                            fontFamily = CustomFontFamily
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Pengumuman ini mungkin sudah dihapus, belum terbit, atau tidak ditujukan untuk Anda.",
                            fontSize = 14.sp,
                            color = TextSecondaryLight,
                            textAlign = TextAlign.Center,
                            fontFamily = CustomFontFamily
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        TextButton(onClick = onBack) {
                            Text(text = "Kembali", fontFamily = CustomFontFamily)
                        }
                    }
                }

                uiState.error != null -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(text = uiState.error, color = Error, fontFamily = CustomFontFamily)
                    }
                }
            }
        }
    }
}

@Composable
private fun NoCoverBackdrop(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(Primary, Primary900)
                )
            )
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_megaphone),
            contentDescription = null,
            tint = WhiteNeutral.copy(alpha = 0.08f),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(200.dp)
                .offset(x = 40.dp, y = (-30).dp)
                .rotate(-15f)
        )
    }
}

@Composable
private fun MetaRow(publishedAt: String, contentHtml: String) {
    val date = if (publishedAt.isNotBlank()) {
        formatIsoDate(publishedAt, "EEEE, d MMMM yyyy")
    } else ""
    val readingTime = if (contentHtml.isNotBlank()) estimateReadingTime(contentHtml) else ""

    val parts = listOf(date, readingTime).filter { it.isNotBlank() }
    if (parts.isEmpty()) return

    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        parts.forEachIndexed { index, part ->
            if (index > 0) {
                Text(
                    text = "·",
                    fontSize = 12.sp,
                    color = WhiteNeutral.copy(alpha = 0.7f),
                    fontFamily = CustomFontFamily
                )
            }
            Text(
                text = part,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = WhiteNeutral.copy(alpha = 0.9f),
                fontFamily = CustomFontFamily
            )
        }
    }
}

// The WebView cannot read Compose colors, so the sheet is rebuilt from hex literals on theme change.
private data class HtmlPalette(
    val text: String,
    val heading: String,
    val muted: String,
    val accent: String,
    val divider: String,
    val quoteBg: String,
    val tableHeaderBg: String,
    val codeBg: String,
)

private fun Color.toCssHex(): String =
    String.format(Locale.ROOT, "#%06X", toArgb() and 0xFFFFFF)

@Composable
private fun rememberHtmlPalette(): HtmlPalette {
    val text = TextPrimaryLight
    val heading = MainColor
    val muted = TextSecondaryLight
    val accent = Primary
    val divider = DividerLight
    val quoteBg = BackgroundChatLight
    val tableHeaderBg = TableHeaderLight
    val codeBg = BackgroundBodySolid
    return remember(text, heading, muted, accent, divider, quoteBg, tableHeaderBg, codeBg) {
        HtmlPalette(
            text = text.toCssHex(),
            heading = heading.toCssHex(),
            muted = muted.toCssHex(),
            accent = accent.toCssHex(),
            divider = divider.toCssHex(),
            quoteBg = quoteBg.toCssHex(),
            tableHeaderBg = tableHeaderBg.toCssHex(),
            codeBg = codeBg.toCssHex(),
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun HtmlText(html: String, modifier: Modifier = Modifier) {
    var webViewHeight by remember { mutableStateOf(200) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val palette = rememberHtmlPalette()

    // A preview cannot host a WebView, so it shows the body as plain text.
    if (LocalInspectionMode.current) {
        Text(
            text = HtmlCompat.fromHtml(html, HtmlCompat.FROM_HTML_MODE_COMPACT).toString().trim(),
            modifier = modifier.fillMaxWidth(),
            fontSize = 16.sp,
            color = TextPrimaryLight,
            fontFamily = CustomFontFamily
        )
        return
    }

    val styledHtml = remember(html, palette) {
        """
        <!DOCTYPE html>
        <html>
        <head>
            <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
            <style>
                @font-face {
                    font-family: 'Inter';
                    font-weight: 400;
                    src: url('file:///android_asset/fonts/inter_regular.ttf');
                }
                @font-face {
                    font-family: 'Inter';
                    font-weight: 600;
                    src: url('file:///android_asset/fonts/inter_semibold.ttf');
                }
                @font-face {
                    font-family: 'Jakarta';
                    font-weight: 700;
                    src: url('file:///android_asset/fonts/plus_jakarta_sans_bold.ttf');
                }
                body {
                    font-family: 'Inter', -apple-system, sans-serif;
                    color: ${palette.text};
                    font-size: 16px;
                    line-height: 1.75;
                    margin: 0;
                    padding: 0;
                    background-color: transparent;
                    word-wrap: break-word;
                    overflow-wrap: break-word;
                }
                h1, h2, h3, h4 {
                    font-family: 'Jakarta', -apple-system, sans-serif;
                    font-weight: 700;
                    color: ${palette.heading};
                    line-height: 1.3;
                    margin: 28px 0 12px;
                }
                h1 { font-size: 24px; }
                h2 {
                    font-size: 20px;
                    padding-left: 12px;
                    border-left: 3px solid ${palette.accent};
                }
                h3 { font-size: 17px; }
                p { margin: 0 0 16px; }
                p:first-of-type {
                    font-size: 17px;
                    font-weight: 500;
                    color: ${palette.heading};
                }
                a {
                    color: ${palette.accent};
                    text-decoration: underline;
                    text-underline-offset: 2px;
                    font-weight: 600;
                }
                strong, b { font-weight: 600; color: ${palette.heading}; }
                ul, ol { padding-left: 22px; margin: 0 0 16px; }
                li { margin-bottom: 8px; }
                li::marker { color: ${palette.accent}; }
                blockquote {
                    margin: 0 0 16px;
                    padding: 8px 16px;
                    border-left: 3px solid ${palette.accent};
                    background-color: ${palette.quoteBg};
                    border-radius: 0 8px 8px 0;
                    color: ${palette.muted};
                    font-style: italic;
                }
                img {
                    max-width: 100%;
                    height: auto !important;
                    border-radius: 12px;
                    border: 1px solid ${palette.divider};
                    margin: 16px 0;
                    display: block;
                }
                figure { margin: 16px 0; }
                figcaption {
                    font-size: 13px;
                    color: ${palette.muted};
                    text-align: center;
                    margin-top: 6px;
                }
                hr {
                    border: none;
                    border-top: 1px solid ${palette.divider};
                    margin: 24px 0;
                }
                .table-wrap { overflow-x: auto; margin: 0 0 16px; }
                table {
                    border-collapse: collapse;
                    width: 100%;
                    font-size: 14px;
                    border: 1px solid ${palette.divider};
                    border-radius: 8px;
                    overflow: hidden;
                }
                th, td {
                    border: 1px solid ${palette.divider};
                    padding: 8px 12px;
                    text-align: left;
                }
                th { background-color: ${palette.tableHeaderBg}; font-weight: 600; color: ${palette.heading}; }
                code {
                    font-family: monospace;
                    background-color: ${palette.codeBg};
                    padding: 2px 6px;
                    border-radius: 6px;
                    font-size: 14px;
                }
                pre {
                    background-color: ${palette.codeBg};
                    padding: 12px;
                    border-radius: 8px;
                    overflow-x: auto;
                }
                pre code { background: none; padding: 0; }
                iframe { max-width: 100%; border-radius: 8px; }
            </style>
            <script>
                // Wrap bare tables so wide ones scroll horizontally instead of
                // stretching the WebView beyond the screen.
                function wrapTables() {
                    var tables = document.querySelectorAll('table');
                    for (var i = 0; i < tables.length; i++) {
                        var t = tables[i];
                        if (t.parentNode && t.parentNode.className === 'table-wrap') continue;
                        var wrap = document.createElement('div');
                        wrap.className = 'table-wrap';
                        t.parentNode.insertBefore(wrap, t);
                        wrap.appendChild(t);
                    }
                }
                function sendHeight() {
                    Android.onHeight(document.body.scrollHeight);
                }
                window.onload = function () { wrapTables(); sendHeight(); };
                window.onresize = sendHeight;
            </script>
        </head>
        <body onload="wrapTables(); sendHeight();">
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
                setBackgroundColor(0)
                isVerticalScrollBarEnabled = false
                isHorizontalScrollBarEnabled = false
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                // Needed for the bundled @font-face files to load.
                settings.allowFileAccess = true

                addJavascriptInterface(object {
                    @JavascriptInterface
                    fun onHeight(height: Int) {
                        scope.launch(Dispatchers.Main) {
                            if (height > 0) {
                                webViewHeight = height
                            }
                        }
                    }
                }, "Android")

                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                        val url = request?.url?.toString() ?: return true
                        val opened = openExternalLink(url) { link ->
                            context.startActivity(Intent(Intent.ACTION_VIEW, link.toUri()))
                        }
                        if (!opened) {
                            scope.launch {
                                ToastManager.showToast("Tautan tidak dapat dibuka", ToastType.WARNING)
                            }
                        }
                        return true
                    }
                }
            }
        },
        update = { webView ->
            if (webView.tag != styledHtml) {
                // The asset-root base URL lets the file:///android_asset font URLs resolve.
                webView.loadDataWithBaseURL(
                    "file:///android_asset/",
                    styledHtml,
                    "text/html",
                    "utf-8",
                    null
                )
                webView.tag = styledHtml
            }
        }
    )
}
