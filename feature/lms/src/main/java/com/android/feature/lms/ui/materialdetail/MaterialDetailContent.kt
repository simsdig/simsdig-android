package com.android.feature.lms.ui.materialdetail

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.VideoCall
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.android.core.designsystem.adaptive.readingWidth
import com.android.feature.lms.domain.model.MaterialDetail
import com.android.feature.lms.domain.model.MaterialType
import com.android.feature.lms.ui.components.HtmlText
import com.android.feature.lms.ui.components.LmsAttachmentList
import com.android.feature.lms.ui.components.LmsCard
import com.android.feature.lms.ui.components.LmsColors
import com.android.feature.lms.ui.components.LmsErrorState
import com.android.feature.lms.ui.components.MaterialAudioPlayer
import com.android.feature.lms.ui.components.MaterialVideoPlayer
import com.android.feature.lms.ui.components.MeetLinkButton
import com.android.feature.lms.ui.components.PdfViewer
import com.android.feature.lms.ui.components.SectionContainer
import com.android.feature.lms.ui.components.formatDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MaterialDetailContent(
    uiState: MaterialDetailUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onMarkComplete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    val readingProgress by animateFloatAsState(
        targetValue = if (scrollState.maxValue > 0) {
            scrollState.value.toFloat() / scrollState.maxValue
        } else {
            0f
        },
        label = "readingProgress",
    )

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(text = uiState.material?.title?.ifBlank { "Materi" } ?: "Materi", maxLines = 1)
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                )
                // Reading progress — how far the student has scrolled through the material.
                if (uiState.material != null) {
                    LinearProgressIndicator(
                        progress = { readingProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                    )
                }
            }
        },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when {
                uiState.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))

                uiState.material == null ->
                    LmsErrorState(
                        message = uiState.error ?: "Materi tidak ditemukan",
                        onRetry = onRefresh,
                        modifier = Modifier.fillMaxSize(),
                    )

                else -> {
                    val material = uiState.material
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState)
                            .padding(16.dp)
                            // The reading measure bounds the body text and, with it, the media that
                            // sizes itself off the column: a 16:9 video and the 3:4 PDF preview are
                            // otherwise as tall as they are wide on a tablet.
                            .readingWidth(),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        MaterialHeaderCard(material)

                        MaterialBody(material)

                        // On a non-TEXT material the HTML `content` is an optional description of
                        // the media above it, not the body itself — same split iOS makes.
                        if (material.type != MaterialType.TEXT && material.contentHtml.isNotBlank()) {
                            SectionContainer(title = "Deskripsi") {
                                HtmlText(html = material.contentHtml, modifier = Modifier.fillMaxWidth())
                            }
                        }

                        if (material.attachments.isNotEmpty()) {
                            SectionContainer(title = "Lampiran") {
                                LmsAttachmentList(attachments = material.attachments)
                            }
                        }

                        // Only a TEXT material can be genuinely empty: every other type renders its
                        // own "not available" note when the media reference is missing.
                        if (material.type == MaterialType.TEXT &&
                            material.contentHtml.isBlank() &&
                            material.attachments.isEmpty()
                        ) {
                            EmptyMaterialNote()
                        }

                        MarkCompleteButton(
                            isCompleted = material.isCompleted,
                            isLoading = uiState.isMarkingComplete,
                            onClick = onMarkComplete,
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }
    }
}

/**
 * The material's own payload, rendered by what it actually is. Every type used to be piped into the
 * PDF viewer, which silently rendered nothing for anything but a PDF.
 */
@Composable
private fun MaterialBody(material: MaterialDetail) {
    when (material.type) {
        MaterialType.TEXT ->
            if (material.contentHtml.isNotBlank()) ReadingCard(html = material.contentHtml)

        MaterialType.PDF -> MaterialPdfCard(reference = material.mediaReference)

        MaterialType.AUDIO -> LmsCard(modifier = Modifier.fillMaxWidth()) {
            MaterialAudioPlayer(reference = material.mediaReference)
        }

        // No paper card behind the video: `VideoView` draws on its own surface, which a card's
        // rounded corners can't clip, so the frame is its own black box.
        MaterialType.VIDEO -> MaterialVideoPlayer(
            reference = material.mediaReference,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp)),
        )

        MaterialType.MEET_LINK -> MeetLinkButton(url = material.mediaReference)
    }
}

/**
 * An embedded PDF preview. It sits in a page-shaped box because the screen itself scrolls — an
 * unbounded PDF list inside a scrolling column has no height to lay out in — with a full-screen
 * dialog for actually reading it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MaterialPdfCard(reference: String) {
    var isFullScreen by remember { mutableStateOf(false) }

    if (reference.isBlank()) {
        LmsCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Berkas materi tidak tersedia.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(20.dp),
            )
        }
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LmsCard(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(3f / 4f),
            ) {
                PdfViewer(url = reference)
            }
        }
        TextButton(
            onClick = { isFullScreen = true },
            modifier = Modifier.align(Alignment.End),
        ) {
            Icon(Icons.Filled.Fullscreen, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Buka layar penuh")
        }
    }

    if (isFullScreen) {
        Dialog(
            onDismissRequest = { isFullScreen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.surface,
                topBar = {
                    TopAppBar(
                        title = { Text("Materi") },
                        navigationIcon = {
                            IconButton(onClick = { isFullScreen = false }) {
                                Icon(Icons.Filled.Close, contentDescription = "Tutup")
                            }
                        },
                    )
                },
            ) { padding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        // Full screen, not full width: a rendered page stretched across a tablet is
                        // wider than any measure it was typeset for.
                        .readingWidth(),
                ) {
                    PdfViewer(url = reference)
                }
            }
        }
    }
}

/**
 * Identity header: a type-tinted icon tile, the material type label, the title, author/date meta,
 * and a completion pill — mirroring the course-detail card language.
 */
@Composable
private fun MaterialHeaderCard(material: MaterialDetail) {
    val accent = MaterialTheme.colorScheme.primary
    LmsCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accent.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = material.type.displayIcon(),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(28.dp),
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = material.type.label().uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp,
                        color = accent,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = material.title.ifBlank { "Materi" },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            val hasAuthor = material.authorName.isNotBlank()
            val date = formatDate(material.createdAt)
            val hasDate = material.createdAt.isNotBlank() && date.isNotBlank()
            if (hasAuthor || hasDate) {
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (hasAuthor) MetaItem(Icons.Filled.Person, material.authorName)
                    if (hasDate) MetaItem(Icons.Filled.CalendarToday, date)
                }
            }

            Spacer(Modifier.height(16.dp))
            CompletionPill(isCompleted = material.isCompleted)
        }
    }
}

@Composable
private fun MetaItem(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(15.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CompletionPill(isCompleted: Boolean) {
    val color = if (isCompleted) LmsColors.Success else LmsColors.Muted
    val label = if (isCompleted) "Selesai dibaca" else "Belum selesai"
    val icon = if (isCompleted) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = color,
        )
    }
}

/** A "paper"-like surface that carries the material body for comfortable reading. */
@Composable
private fun ReadingCard(html: String) {
    LmsCard(modifier = Modifier.fillMaxWidth()) {
        HtmlText(
            html = html,
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
        )
    }
}

@Composable
private fun EmptyMaterialNote() {
    LmsCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 32.dp, horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Article,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(36.dp),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Belum ada isi untuk materi ini.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MarkCompleteButton(isCompleted: Boolean, isLoading: Boolean, onClick: () -> Unit) {
    if (isCompleted) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = LmsColors.Success.copy(alpha = 0.12f),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 14.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = LmsColors.Success,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(text = "Materi selesai", color = LmsColors.Success, fontWeight = FontWeight.SemiBold)
            }
        }
    } else {
        Button(
            onClick = onClick,
            enabled = !isLoading,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(),
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            } else {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Tandai Selesai", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

private fun MaterialType.displayIcon(): ImageVector = when (this) {
    MaterialType.TEXT -> Icons.AutoMirrored.Filled.Article
    MaterialType.PDF -> Icons.Filled.PictureAsPdf
    MaterialType.AUDIO -> Icons.Filled.MusicNote
    MaterialType.VIDEO -> Icons.Filled.PlayCircle
    MaterialType.MEET_LINK -> Icons.Filled.VideoCall
}

private fun MaterialType.label(): String = when (this) {
    MaterialType.TEXT -> "Teks"
    MaterialType.PDF -> "PDF"
    MaterialType.AUDIO -> "Audio"
    MaterialType.VIDEO -> "Video"
    MaterialType.MEET_LINK -> "Pertemuan"
}
