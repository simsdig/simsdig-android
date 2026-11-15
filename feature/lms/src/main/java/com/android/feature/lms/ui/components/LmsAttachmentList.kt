package com.android.feature.lms.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.SubcomposeAsyncImage
import com.android.feature.lms.domain.model.AttachmentKind
import com.android.feature.lms.domain.model.LmsAttachment

@Composable
fun LmsAttachmentList(
    attachments: List<LmsAttachment>,
    modifier: Modifier = Modifier,
    style: LmsAttachmentStyle = LmsAttachmentStyle.Tinted,
    onRemove: ((LmsAttachment) -> Unit)? = null,
    removingIds: Set<String> = emptySet(),
) {
    var previewed by remember { mutableStateOf<LmsAttachment?>(null) }
    val openLink = rememberLinkOpener()
    // Out here, not in the dialog: closing the preview must not cancel a download in progress.
    val download = rememberFileDownloader()
    // Keyed by reference, not id: an attachment row from an older schema can come without one.
    var opening by remember { mutableStateOf(emptySet<String>()) }
    // With no app installed for the type, the dialog's notice offers the download instead.
    val openFile = rememberAttachmentOpener(
        onNoApp = { previewed = it },
        onBusyChange = { attachment, busy ->
            opening = if (busy) opening + attachment.url else opening - attachment.url
        },
    )

    Column(modifier = modifier.fillMaxWidth()) {
        attachments.forEachIndexed { index, attachment ->
            if (index > 0) Spacer(Modifier.height(8.dp))
            LmsAttachmentRow(
                attachment = attachment,
                style = style,
                onClick = {
                    when {
                        attachment.kind == AttachmentKind.LINK -> openLink(attachment.url)
                        attachment.isPreviewable -> previewed = attachment
                        attachment.url in opening -> Unit
                        else -> openFile(attachment)
                    }
                },
                trailing = onRemove?.let { remove ->
                    {
                        if (attachment.id in removingIds) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            IconButton(onClick = { remove(attachment) }, modifier = Modifier.size(28.dp)) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Hapus lampiran",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                } ?: if (attachment.url in opening) {
                    { CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp) }
                } else {
                    null
                },
            )
        }
    }

    previewed?.let { attachment ->
        AttachmentPreviewDialog(
            attachment = attachment,
            onDismiss = { previewed = null },
            onDownload = { download(attachment.url, attachment.displayName) },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AttachmentPreviewDialog(attachment: LmsAttachment, onDismiss: () -> Unit, onDownload: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.surface,
            topBar = {
                TopAppBar(
                    title = { Text(text = attachment.displayName.ifBlank { "Lampiran" }, maxLines = 1) },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Filled.Close, contentDescription = "Tutup")
                        }
                    },
                    actions = {
                        IconButton(onClick = onDownload) {
                            Icon(Icons.Filled.Download, contentDescription = "Unduh berkas")
                        }
                    },
                )
            },
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) {
                when {
                    attachment.isImage -> ImagePreview(
                        url = attachment.url,
                        contentDescription = attachment.displayName,
                    )

                    attachment.isPdf -> PdfViewer(url = attachment.url)

                    // Only reached when no installed app opens the file (SG-458).
                    else -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        NoAppNotice(message = attachment.noAppMessage(), onDownload = onDownload)
                    }
                }
            }
        }
    }
}

// The reference is resolved first: private submission files answer 403 on the CDN, so Coil cannot load them directly.
@Composable
private fun ImagePreview(url: String, contentDescription: String) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        scale = (scale * zoomChange).coerceIn(MIN_ZOOM, MAX_ZOOM)
        // Pan resets at 1x so the image cannot be left dragged off-screen.
        offset = if (scale > 1f) offset + panChange else Offset.Zero
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        when (val source = rememberMediaSource(url)) {
            MediaSource.Loading -> CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)

            is MediaSource.Failed -> Text(
                text = source.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(32.dp),
            )

            is MediaSource.Ready -> SubcomposeAsyncImage(
                model = source.url,
                contentDescription = contentDescription,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .transformable(transformState)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    },
                loading = { CircularProgressIndicator(color = MaterialTheme.colorScheme.primary) },
                error = {
                    Text(
                        text = "Gambar gagal dimuat",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
            )
        }
    }
}

private const val MIN_ZOOM = 1f
private const val MAX_ZOOM = 5f

enum class LmsAttachmentStyle { Tinted, Outlined }

@Composable
fun LmsAttachmentRow(
    attachment: LmsAttachment,
    onClick: () -> Unit,
    style: LmsAttachmentStyle = LmsAttachmentStyle.Tinted,
    trailing: @Composable (() -> Unit)? = null,
) {
    val isOutlined = style == LmsAttachmentStyle.Outlined
    val accent = if (isOutlined) LmsColors.Info else MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(12.dp)
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isOutlined) {
                    Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
                } else {
                    Modifier
                },
            ),
        shape = shape,
        color = if (isOutlined) {
            MaterialTheme.colorScheme.surface
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        },
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = attachment.rowIcon(),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = attachment.displayName.ifBlank { "Lampiran" },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = attachment.rowLabel(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(8.dp))
            if (trailing != null) {
                trailing()
            } else {
                Icon(
                    imageVector = if (attachment.isPreviewable) {
                        Icons.Filled.Visibility
                    } else {
                        Icons.AutoMirrored.Filled.OpenInNew
                    },
                    contentDescription = if (attachment.isPreviewable) {
                        "Pratinjau"
                    } else {
                        "Buka di aplikasi lain"
                    },
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

private fun LmsAttachment.rowIcon(): ImageVector = when {
    kind == AttachmentKind.LINK -> Icons.Filled.Link
    isPdf -> Icons.Filled.PictureAsPdf
    isImage -> Icons.Filled.Image
    isOfType("audio") -> Icons.Filled.MusicNote
    isOfType("video") -> Icons.Filled.PlayCircle
    hasExtension(WORD) -> Icons.Filled.Description
    hasExtension(SPREADSHEET) -> Icons.Filled.TableChart
    hasExtension(PRESENTATION) -> Icons.Filled.Slideshow
    else -> Icons.AutoMirrored.Filled.InsertDriveFile
}

private fun LmsAttachment.rowLabel(): String = when {
    kind == AttachmentKind.LINK -> "Tautan"
    isPdf -> "PDF"
    isImage -> "Gambar"
    else -> "${formatName()} · buka di aplikasi lain"
}

private fun LmsAttachment.formatName(): String = when {
    isOfType("audio") -> "Audio"
    isOfType("video") -> "Video"
    hasExtension(WORD) -> "Word"
    hasExtension(SPREADSHEET) -> "Excel"
    hasExtension(PRESENTATION) -> "PowerPoint"
    else -> "Berkas"
}

@Composable
private fun NoAppNotice(message: String, onDownload: () -> Unit) {
    Column(
        modifier = Modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = onDownload) { Text("Unduh berkas") }
    }
}

private fun LmsAttachment.noAppMessage(): String {
    val subject = if (formatName() == "Berkas") "berkas ini" else "berkas ${formatName()}"
    return "Tidak ada aplikasi di HP ini yang bisa membuka $subject. Unduh berkas untuk menyimpannya."
}

private fun LmsAttachment.isOfType(prefix: String): Boolean {
    if (mimeType.startsWith("$prefix/", ignoreCase = true)) return true
    return hasExtension(EXTENSIONS_BY_TYPE[prefix].orEmpty())
}

private fun LmsAttachment.hasExtension(extensions: Set<String>): Boolean =
    displayName.substringAfterLast('.', "").lowercase() in extensions

// No "image" entry: LmsAttachment.isImage decides pictures, so the glyph agrees with the tap routing.
private val EXTENSIONS_BY_TYPE = mapOf(
    "audio" to setOf("mp3", "m4a", "aac", "wav", "ogg", "opus"),
    "video" to setOf("mp4", "mov", "mkv", "webm", "3gp", "avi"),
)

// Matched on extension: Office mime types are long and older rows carry none.
private val WORD = setOf("doc", "docx", "odt", "rtf")
private val SPREADSHEET = setOf("xls", "xlsx", "ods", "csv")
private val PRESENTATION = setOf("ppt", "pptx", "odp")
