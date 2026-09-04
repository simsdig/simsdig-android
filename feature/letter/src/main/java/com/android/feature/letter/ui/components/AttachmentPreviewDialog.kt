package com.android.feature.letter.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.android.feature.letter.R
import com.android.feature.letter.ui.components.PdfViewer
import com.android.core.common.Resource
import com.android.core.common.files.ResolveAssetUrlUseCase
import com.android.core.designsystem.adaptive.readingWidth
import com.android.core.designsystem.theme.BackgroundBodySolid
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Secondary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.Error as ErrorColor
import org.koin.compose.koinInject

/**
 * @param url the stored reference for the attachment — an object key such as
 *   `core/letters/17-ab/surat.pdf`. Letter attachments live in a private bucket folder, so this is
 *   exchanged for a short-lived presigned URL before anything tries to load it; the CDN URL those
 *   keys used to be pasted onto answers `403`.
 * @param onDownload receives the resolved, directly downloadable URL — never the raw key.
 *
 * The resolve is injected as a use case rather than hoisted into a ViewModel because all three
 * callers (details card, reply card, history timeline) own their own preview state and hand this
 * dialog nothing but a key.
 */
@Composable
fun AttachmentPreviewDialog(
    url: String,
    fileName: String,
    onDismiss: () -> Unit,
    onDownload: (String) -> Unit,
    resolveAssetUrl: ResolveAssetUrlUseCase = koinInject()
) {
    var resolvedUrl by remember(url) { mutableStateOf<String?>(null) }
    var resolveError by remember(url) { mutableStateOf<String?>(null) }

    LaunchedEffect(url) {
        resolvedUrl = null
        resolveError = null
        when (val result = resolveAssetUrl(url)) {
            is Resource.Success -> resolvedUrl = result.data
            is Resource.Error -> resolveError = result.message
            else -> Unit
        }
    }

    // The file type is read off the key, not off the resolved URL: a presigned URL ends in its
    // signature query string, so an extension test against it never matches.
    val referenceForType = url.substringBefore('?')

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
            usePlatformDefaultWidth = false
        )
    ) {
        // usePlatformDefaultWidth is off, so without a cap the card would take the whole window -
        // a 1200dp-wide sheet around a 400dp-tall page. Bounded at the reading measure instead, and
        // centred; on a phone the cap is wider than the screen and does nothing.
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .readingWidth()
                .wrapContentHeight(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = BackgroundPaperLight)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Pratinjau Lampiran",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimaryLight,
                            fontFamily = CustomFontFamily
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = getFileNameFromUrl(fileName),
                            fontSize = 12.sp,
                            color = TextSecondaryLight,
                            fontFamily = CustomFontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_close_24),
                            contentDescription = "Close",
                            tint = TextSecondaryLight,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                
                HorizontalDivider(color = DividerLight, thickness = 0.5.dp)

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(400.dp)
                        .background(BackgroundBodySolid),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        resolveError != null -> {
                            Text(
                                text = resolveError!!,
                                fontSize = 13.sp,
                                color = ErrorColor,
                                fontFamily = CustomFontFamily,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(24.dp)
                            )
                        }
                        resolvedUrl == null -> {
                            CircularProgressIndicator(color = Primary)
                        }
                        referenceForType.endsWith(".pdf", ignoreCase = true) -> {
                            PdfViewer(
                                url = resolvedUrl!!,
                                cacheKey = url,
                                modifier = Modifier.fillMaxWidth().height(400.dp)
                            )
                        }
                        referenceForType.endsWith(".jpg", ignoreCase = true) ||
                        referenceForType.endsWith(".jpeg", ignoreCase = true) ||
                        referenceForType.endsWith(".png", ignoreCase = true) -> {
                            AsyncImage(
                                model = resolvedUrl,
                                contentDescription = fileName,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                                contentScale = ContentScale.Fit
                            )
                        }
                        else -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_folder),
                                    contentDescription = null,
                                    modifier = Modifier.size(64.dp),
                                    tint = Secondary
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = "File Lampiran",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextPrimaryLight,
                                    fontFamily = CustomFontFamily
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Preview tidak tersedia untuk tipe file ini",
                                    fontSize = 12.sp,
                                    color = TextSecondaryLight,
                                    fontFamily = CustomFontFamily,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
                
                HorizontalDivider(color = DividerLight, thickness = 0.5.dp)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = TextPrimaryLight
                        )
                    ) {
                        Text(
                            text = "Tutup",
                            fontFamily = CustomFontFamily,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    
                    Button(
                        onClick = { resolvedUrl?.let(onDownload) },
                        modifier = Modifier.weight(1f),
                        // DownloadManager cannot carry the session, so it can only be handed the
                        // presigned URL — there is nothing to download until the resolve lands.
                        enabled = resolvedUrl != null,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Primary
                        )
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_download),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Download",
                            fontFamily = CustomFontFamily,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

private fun getFileNameFromUrl(url: String): String {
    return url.substringAfterLast('/')
}
