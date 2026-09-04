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
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Visibility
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
import com.android.core.designsystem.adaptive.readingWidth
import com.android.feature.lms.domain.model.AttachmentKind
import com.android.feature.lms.domain.model.LmsAttachment

/**
 * The attachment list shared by the material and assignment screens, tap handling included.
 *
 * Every attachment used to open the in-app [PdfViewer] regardless of what it was, so a link, an
 * image, a .docx or a video produced an empty dialog. Now the destination follows the attachment:
 * a LINK goes to the browser (or the app that owns its domain), a PDF opens in the viewer, and any
 * other file is handed to an external app — the reference is presigned first, since a private
 * object's CDN URL answers `403`.
 */
@Composable
fun LmsAttachmentList(
    attachments: List<LmsAttachment>,
    modifier: Modifier = Modifier,
    style: LmsAttachmentStyle = LmsAttachmentStyle.Tinted,
    /** Non-null turns each row into an editable one: the "open" affordance becomes a remove button. */
    onRemove: ((LmsAttachment) -> Unit)? = null,
    /** Rows whose removal is in flight — shown busy, and not tappable twice. */
    removingIds: Set<String> = emptySet(),
) {
    var previewed by remember { mutableStateOf<LmsAttachment?>(null) }
    val openFile = rememberFileOpener()
    val openLink = rememberLinkOpener()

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
                        else -> openFile(attachment.url)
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
                },
            )
        }
    }

    previewed?.let { attachment ->
        AttachmentPreviewDialog(attachment = attachment, onDismiss = { previewed = null })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AttachmentPreviewDialog(attachment: LmsAttachment, onDismiss: () -> Unit) {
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
                )
            },
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) {
                if (attachment.isImage) {
                    // Left full-bleed on purpose: this is the pinch-to-zoom view of a photographed
                    // or scanned sheet, so every dp of width is width the student can read at.
                    ImagePreview(
                        url = attachment.url,
                        contentDescription = attachment.displayName,
                    )
                } else {
                    // A rendered PDF page is the opposite case — bounded to a page-like measure.
                    PdfViewer(url = attachment.url, modifier = Modifier.readingWidth())
                }
            }
        }
    }
}

/**
 * A picture attachment shown in place, the way the web previews one, instead of being handed to a
 * gallery app — leaving the app to read one page of a worksheet loses the student's place.
 *
 * It can be pinched, because an attachment is usually a photographed or scanned sheet that is not
 * readable at page width. The reference is resolved first: submission files live in a private
 * bucket folder whose CDN URL answers `403`, so Coil cannot be pointed at it directly.
 */
@Composable
private fun ImagePreview(url: String, contentDescription: String) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        scale = (scale * zoomChange).coerceIn(MIN_ZOOM, MAX_ZOOM)
        // Panning only means anything while zoomed in, and it drops with the zoom, so the image can
        // never be dragged off-screen and left there.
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

/**
 * The two row looks already in use: the material screen's tinted fill, and the assignment screen's
 * outlined row on plain surface. Same behaviour, only the skin differs.
 */
enum class LmsAttachmentStyle { Tinted, Outlined }

@Composable
fun LmsAttachmentRow(
    attachment: LmsAttachment,
    onClick: () -> Unit,
    style: LmsAttachmentStyle = LmsAttachmentStyle.Tinted,
    /** Replaces the default "open externally" glyph — used by the submission editor for remove. */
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
                // The glyph has to match where the tap goes: an eye for what opens here, the
                // leaving-the-app arrow for what does not. One icon for both used to promise every
                // attachment would open elsewhere, including the ones that never left.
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

/** Glyph by what the attachment actually is, read off its mime type (file name as a fallback). */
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

/**
 * The second line of the row. A previewable attachment just names its format; anything else says
 * where the tap is about to take you.
 *
 * Android has no renderer for a Word, Excel or PowerPoint file — neither does the web app or iOS,
 * which hand those off the same way — so the row promises what it can actually deliver instead of
 * letting the tap be the first place anyone finds out.
 */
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

private fun LmsAttachment.isOfType(prefix: String): Boolean {
    if (mimeType.startsWith("$prefix/", ignoreCase = true)) return true
    return hasExtension(EXTENSIONS_BY_TYPE[prefix].orEmpty())
}

private fun LmsAttachment.hasExtension(extensions: Set<String>): Boolean =
    displayName.substringAfterLast('.', "").lowercase() in extensions

// No "image" entry: what counts as a picture is decided by LmsAttachment.isImage, since that is
// also what routes the tap to the preview dialog — the glyph must not disagree with the behaviour.
private val EXTENSIONS_BY_TYPE = mapOf(
    "audio" to setOf("mp3", "m4a", "aac", "wav", "ogg", "opus"),
    "video" to setOf("mp4", "mov", "mkv", "webm", "3gp", "avi"),
)

// Office formats are matched on the extension: their mime types are long, easy to get wrong, and
// older attachment rows carry none at all.
private val WORD = setOf("doc", "docx", "odt", "rtf")
private val SPREADSHEET = setOf("xls", "xlsx", "ods", "csv")
private val PRESENTATION = setOf("ppt", "pptx", "odp")
