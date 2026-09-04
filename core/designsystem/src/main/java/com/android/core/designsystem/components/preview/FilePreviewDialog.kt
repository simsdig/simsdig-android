package com.android.core.designsystem.components.preview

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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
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
import com.android.core.common.Resource
import com.android.core.common.files.ResolveAssetUrlUseCase
import com.android.core.designsystem.R
import com.android.core.designsystem.adaptive.readingWidth
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.theme.BackgroundBodySolid
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Secondary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import org.koin.compose.koinInject
import com.android.core.designsystem.theme.Error as ErrorColor

/**
 * Shows a stored file inside the app instead of handing it to a browser.
 *
 * Images render through Coil and PDFs through [PdfViewer]; anything else says so plainly rather
 * than showing a blank frame. [onDownload] is the escape hatch for the file types that cannot be
 * previewed, and for a reader who wants to keep a copy.
 *
 * @param reference the stored object reference — a bare key, an `api/files/<key>` route, or an
 *   absolute URL. It is exchanged through [ResolveAssetUrlUseCase] before anything loads it, so a
 *   private object works here as well as a public one.
 * @param title what the dialog calls the file. Shown verbatim; pass a display name, not a key.
 * @param onDownload receives the **resolved**, directly downloadable URL — never the raw reference.
 *
 * The resolve is injected as a use case rather than hoisted into a ViewModel because every caller
 * owns its own preview state and hands this dialog nothing but a reference.
 *
 * The dialog turns off `usePlatformDefaultWidth`, so the card is capped at
 * [Dimens.MAX_READING_WIDTH] and centred rather than taking the whole window: on a tablet an
 * uncapped card would be a 1200dp-wide frame around a 400dp-tall page. On a phone the cap is wider
 * than the screen and does nothing.
 */
@Composable
fun FilePreviewDialog(
    reference: String,
    title: String,
    onDismiss: () -> Unit,
    onDownload: (String) -> Unit,
    heading: String = "Pratinjau Berkas",
    resolveAssetUrl: ResolveAssetUrlUseCase = koinInject()
) {
    var resolvedUrl by remember(reference) { mutableStateOf<String?>(null) }
    var resolveError by remember(reference) { mutableStateOf<String?>(null) }

    LaunchedEffect(reference) {
        resolvedUrl = null
        resolveError = null
        when (val result = resolveAssetUrl(reference)) {
            is Resource.Success -> resolvedUrl = result.data
            is Resource.Error -> resolveError = result.message
            else -> Unit
        }
    }

    // The file type is read off the reference, not off the resolved URL: a presigned URL ends in
    // its signature query string, so an extension test against it never matches.
    val referenceForType = reference.substringBefore('?')

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
            usePlatformDefaultWidth = false
        )
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .readingWidth()
                .wrapContentHeight(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = BackgroundPaperLight)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = heading,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimaryLight,
                            fontFamily = CustomFontFamily
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = title,
                            fontSize = 12.sp,
                            color = TextSecondaryLight,
                            fontFamily = CustomFontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_close_24),
                            contentDescription = "Tutup",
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

                        resolvedUrl == null -> CircularProgressIndicator(color = Primary)

                        referenceForType.endsWith(".pdf", ignoreCase = true) -> {
                            PdfViewer(
                                url = resolvedUrl!!,
                                cacheKey = reference,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(400.dp)
                            )
                        }

                        referenceForType.endsWith(".jpg", ignoreCase = true) ||
                            referenceForType.endsWith(".jpeg", ignoreCase = true) ||
                            referenceForType.endsWith(".png", ignoreCase = true) ||
                            referenceForType.endsWith(".webp", ignoreCase = true) -> {
                            AsyncImage(
                                model = resolvedUrl,
                                contentDescription = title,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                                contentScale = ContentScale.Fit
                            )
                        }

                        else -> UnsupportedPreview()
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
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimaryLight)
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
                        // resolved URL — there is nothing to download until the resolve lands.
                        enabled = resolvedUrl != null,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Primary)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_download),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Unduh",
                            fontFamily = CustomFontFamily,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UnsupportedPreview() {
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
            text = "Berkas Lampiran",
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextPrimaryLight,
            fontFamily = CustomFontFamily
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Pratinjau tidak tersedia untuk tipe berkas ini. Gunakan Unduh untuk membukanya.",
            fontSize = 12.sp,
            color = TextSecondaryLight,
            fontFamily = CustomFontFamily,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp)
        )
    }
}
