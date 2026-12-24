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
import com.android.core.question.ui.RichItemList
import com.android.core.question.ui.RichNode

/**
 * Authored HTML holds `<img>` and empty `<span data-latex>` nodes that a TextView drops silently, so
 * the markup is split by the shared question parser. Text runs stay on TextView: it keeps headings,
 * which `AnnotatedString.fromHtml` does not. Lists are laid out here, as a TextView has no numbers for them.
 */
@Composable
fun HtmlText(
    html: String,
    modifier: Modifier = Modifier,
) {
    val nodes = remember(html) { QuestionRichContent.parse(html) }
    if (nodes.isNotEmpty()) HtmlNodes(nodes = nodes, isItem = false, modifier = modifier)
}

@Composable
private fun HtmlNodes(nodes: List<RichNode>, isItem: Boolean, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        nodes.forEachIndexed { index, node ->
            when (node) {
                is RichNode.Html -> HtmlBlock(
                    html = node.html,
                    isTight = isItem || nodes.getOrNull(index + 1) is RichNode.ItemList,
                    modifier = Modifier.fillMaxWidth(),
                )
                is RichNode.Image -> ContentImage(src = node.src, alt = node.alt)
                is RichNode.Formula -> FormulaChip(latex = node.latex)
                is RichNode.ItemList -> RichItemList(
                    items = node.items,
                    marker = { HtmlBlock(html = it, isTight = true) },
                    content = { HtmlNodes(nodes = it, isItem = true) },
                )
            }
        }
    }
}

// A paragraph ends in a line break, which would leave an empty line in and above a list: isTight drops it.
@Composable
private fun HtmlBlock(html: String, isTight: Boolean, modifier: Modifier = Modifier) {
    val textColor = MaterialTheme.colorScheme.onSurface.toArgb()
    AndroidView(
        modifier = modifier,
        factory = { context -> TextView(context) },
        update = { tv ->
            tv.setTextColor(textColor)
            tv.textSize = 16f
            tv.setLineSpacing(0f, 1.55f)
            val text = HtmlCompat.fromHtml(html, HtmlCompat.FROM_HTML_MODE_COMPACT)
            tv.text = if (isTight) text.trimEnd() else text
        },
    )
}

// The src is resolved first: it can be a bare object key or an `/api/files/…` route, which Coil cannot fetch.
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
            error = { ImageNotice(text = alt?.takeIf { it.isNotBlank() } ?: "Gambar gagal dimuat") },
        )
    }
}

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

// No KaTeX on Android: the source is shown as Unicode where possible, raw otherwise.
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
