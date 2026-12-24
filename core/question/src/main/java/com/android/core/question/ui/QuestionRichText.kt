package com.android.core.question.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.text.HtmlCompat
import coil3.compose.SubcomposeAsyncImage
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.components.zoom.LocalImageViewer
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight

@Composable
fun QuestionRichText(
    html: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    color: Color = TextPrimaryLight,
    fontWeight: FontWeight? = null,
    imageMaxHeight: Dp = 220.dp,
    zoomableImages: Boolean = false,
    mergeListItems: Boolean = true,
) {
    val content = remember(html) { QuestionRichContent.parse(html) }
    if (content.isEmpty()) return

    @Composable
    fun Nodes(nodes: List<RichNode>, isItem: Boolean, modifier: Modifier = Modifier) {
        Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            nodes.forEachIndexed { index, node ->
                when (node) {
                    is RichNode.Html -> {
                        val isTight = isItem || nodes.getOrNull(index + 1) is RichNode.ItemList
                        Text(
                            text = remember(node.html, isTight) { styledOrPlain(node.html, isTight) },
                            style = style,
                            fontWeight = fontWeight,
                            color = color,
                        )
                    }

                    is RichNode.Image -> RichImage(
                        src = node.src,
                        alt = node.alt,
                        maxHeight = imageMaxHeight,
                        zoomable = zoomableImages,
                    )

                    is RichNode.Formula -> Formula(latex = node.latex, style = style)

                    is RichNode.ItemList -> RichItemList(
                        items = node.items,
                        mergeItems = mergeListItems,
                        marker = { Text(text = it, style = style, fontWeight = fontWeight, color = color) },
                        content = { Nodes(nodes = it, isItem = true) },
                    )
                }
            }
        }
    }
    Nodes(nodes = content, isItem = false, modifier = modifier)
}

// fromHtml rejects nested paragraph styles (a centred <p> inside a centred <div>) with "Paragraph overlap
// not allowed"; thrown in composition it closes the exam, so such a question shows unstyled (SG-325).
// HtmlCompat keeps its line breaks and every entity; the tag strip is the last resort.
// A paragraph ends in a line break, which would leave an empty line in and above a list: isTight drops it.
private fun styledOrPlain(html: String, isTight: Boolean): AnnotatedString =
    runCatching { AnnotatedString.fromHtml(html) }
        .recoverCatching {
            AnnotatedString(HtmlCompat.fromHtml(html, HtmlCompat.FROM_HTML_MODE_COMPACT).toString().trim())
        }
        .getOrElse { AnnotatedString(QuestionRichContent.plainText(html)) }
        .let { if (isTight) it.subSequence(0, it.text.trimEnd().length) else it }

@Composable
private fun RichImage(
    src: String,
    alt: String?,
    maxHeight: Dp,
    zoomable: Boolean,
) {
    var loaded by remember(src) { mutableStateOf(false) }
    val viewer = if (zoomable) LocalImageViewer.current else null
    val canZoom = viewer != null && loaded

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.INPUT_CORNER_RADIUS))
            .then(
                if (canZoom) Modifier.clickable(onClickLabel = "Perbesar gambar") { viewer?.open(src, alt) } else Modifier,
            ),
    ) {
        SubcomposeAsyncImage(
            model = src,
            contentDescription = alt,
            contentScale = ContentScale.Fit,
            alignment = Alignment.CenterStart,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp, max = maxHeight),
            onLoading = { loaded = false },
            onSuccess = { loaded = true },
            onError = { loaded = false },
            loading = {
                Box(modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Primary)
                }
            },
            error = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 72.dp)
                        .background(DividerLight.copy(alpha = 0.35f))
                        .padding(horizontal = 12.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.BrokenImage,
                        contentDescription = null,
                        tint = TextSecondaryLight,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = alt?.takeIf { it.isNotBlank() } ?: "Gambar gagal dimuat",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondaryLight,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            },
        )

        if (canZoom) {
            // Start, not end: the picture is drawn from the start edge, so a tall narrow one leaves the
            // end of the row empty and a badge there would float beside it.
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.ZoomIn,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun Formula(latex: String, style: TextStyle) {
    val text = remember(latex) { LatexPlainText.render(latex) }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Primary.copy(alpha = 0.06f))
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(
            text = text,
            style = style.copy(fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic),
            color = TextPrimaryLight,
        )
    }
}
