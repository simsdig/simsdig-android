package com.android.feature.lms.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayCircle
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
                        attachment.isPdf -> previewed = attachment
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
                PdfViewer(url = attachment.url)
            }
        }
    }
}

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
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = "Buka",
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
    isOfType("image") -> Icons.Filled.Image
    isOfType("audio") -> Icons.Filled.MusicNote
    isOfType("video") -> Icons.Filled.PlayCircle
    else -> Icons.Filled.Description
}

private fun LmsAttachment.rowLabel(): String = when {
    kind == AttachmentKind.LINK -> "Tautan"
    isPdf -> "PDF"
    isOfType("image") -> "Gambar"
    isOfType("audio") -> "Audio"
    isOfType("video") -> "Video"
    else -> "Berkas"
}

private fun LmsAttachment.isOfType(prefix: String): Boolean {
    if (mimeType.startsWith("$prefix/", ignoreCase = true)) return true
    val extension = displayName.substringAfterLast('.', "").lowercase()
    return extension in EXTENSIONS_BY_TYPE[prefix].orEmpty()
}

private val EXTENSIONS_BY_TYPE = mapOf(
    "image" to setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "heic"),
    "audio" to setOf("mp3", "m4a", "aac", "wav", "ogg", "opus"),
    "video" to setOf("mp4", "mov", "mkv", "webm", "3gp", "avi"),
)
