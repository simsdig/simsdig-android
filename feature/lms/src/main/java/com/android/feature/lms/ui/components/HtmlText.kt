package com.android.feature.lms.ui.components

import android.widget.TextView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.text.HtmlCompat
import coil3.compose.SubcomposeAsyncImage
import com.android.core.question.ui.LatexPlainText
import com.android.core.question.ui.QuestionRichContent
import com.android.core.question.ui.RichNode

/**
 * Renders authored HTML — a material body, an assignment's instructions, a submitted answer.
 *
 * These strings come out of the web's rich-text editor, which has an image button and a math button
 * next to the formatting ones, so the markup holds more than text: an `<img>` pointing at storage,
 * and an **empty** `<span data-latex="…">`. A TextView drew neither. `HtmlCompat.fromHtml` has no
 * image getter, so a picture became blank space, and a formula span has no body to print at all —
 * in both cases the page simply lost the thing the teacher put there, with nothing to show that
 * anything was missing.
 *
 * The markup is therefore split into nodes by the shared question parser — the same contract the
 * exam and quiz engines already read — and each kind is drawn by what fits it. Text runs stay on
 * TextView rather than moving to Compose's `AnnotatedString.fromHtml`: a material body is a
 * document, and the platform renderer is the one that keeps its bullets and headings.
 */
@Composable
fun HtmlText(
    html: String,
    modifier: Modifier = Modifier,
) {
    val nodes = remember(html) { QuestionRichContent.parse(html) }
    if (nodes.isEmpty()) return

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        nodes.forEach { node ->
            when (node) {
                is RichNode.Html -> HtmlBlock(html = node.html)
                is RichNode.Image -> ContentImage(src = node.src, alt = node.alt)
                is RichNode.Formula -> FormulaChip(latex = node.latex)
            }
        }
    }
}

/** A run of ordinary markup: paragraphs, emphasis, lists, headings. */
@Composable
private fun HtmlBlock(html: String) {
    val textColor = MaterialTheme.colorScheme.onSurface.toArgb()
    AndroidView(
        modifier = Modifier.fillMaxWidth(),
        factory = { context -> TextView(context) },
        update = { tv ->
            tv.setTextColor(textColor)
            // Larger body + roomier line spacing for comfortable reading of material content.
            tv.textSize = 16f
            tv.setLineSpacing(0f, 1.55f)
            tv.text = HtmlCompat.fromHtml(html, HtmlCompat.FROM_HTML_MODE_COMPACT)
        },
    )
}

/**
 * An image embedded in the body. It keeps its own aspect ratio across the full width — this is a
 * figure in a document, not a thumbnail, so nothing is cropped to a fixed box.
 *
 * The `src` is resolved before Coil sees it: an editor image can be an absolute CDN URL, a bare
 * object key, or the same-origin `/api/files/…` route a private object is promoted to, and Coil can
 * fetch only the first of those.
 */
@Composable
private fun ContentImage(src: String, alt: String?) {
    when (val source = rememberMediaSource(src)) {
        MediaSource.Loading -> ImageNotice(text = null, isLoading = true)

        is MediaSource.Failed -> ImageNotice(text = alt?.takeIf { it.isNotBlank() } ?: source.message)

        is MediaSource.Ready -> SubcomposeAsyncImage(
            model = source.url,
            contentDescription = alt,
            contentScale = ContentScale.FillWidth,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp)),
            loading = { ImageNotice(text = null, isLoading = true) },
            // A picture that will not load says so, rather than collapsing to nothing the way the
            // dropped `<img>` used to.
            error = { ImageNotice(text = alt?.takeIf { it.isNotBlank() } ?: "Gambar gagal dimuat") },
        )
    }
}

/** Placeholder occupying an image's slot while it loads, or explaining why it never will. */
@Composable
private fun ImageNotice(text: String?, isLoading: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(120.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isLoading) {
            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
        } else {
            Icon(
                imageVector = Icons.Filled.BrokenImage,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = text.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}

/**
 * A `data-latex` formula. There is no KaTeX pass on Android, so the source is read into Unicode as
 * far as it goes and shown as itself beyond that — legible either way, and never the blank the
 * empty span would otherwise leave behind.
 */
@Composable
private fun FormulaChip(latex: String) {
    val text = remember(latex) { LatexPlainText.render(latex) }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.06f))
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontFamily = FontFamily.Serif,
                fontStyle = FontStyle.Italic,
            ),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
