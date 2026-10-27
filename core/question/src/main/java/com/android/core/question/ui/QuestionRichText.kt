package com.android.core.question.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
) {
    val nodes = remember(html) { QuestionRichContent.parse(html) }
    if (nodes.isEmpty()) return

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        nodes.forEach { node ->
            when (node) {
                is RichNode.Html -> Text(
                    text = remember(node.html) { styledOrPlain(node.html) },
                    style = style,
                    fontWeight = fontWeight,
                    color = color,
                )

                is RichNode.Image -> RichImage(
                    src = node.src,
                    alt = node.alt,
                    maxHeight = imageMaxHeight,
                )

                is RichNode.Formula -> Formula(latex = node.latex, style = style)
            }
        }
    }
}

// fromHtml rejects nested paragraph styles (a centred <p> inside a centred <div>) with "Paragraph overlap
// not allowed"; thrown in composition it closes the exam, so such a question shows unstyled (SG-325).
// HtmlCompat keeps its line breaks and every entity; the tag strip is the last resort.
private fun styledOrPlain(html: String): AnnotatedString =
    runCatching { AnnotatedString.fromHtml(html) }
        .recoverCatching {
            AnnotatedString(HtmlCompat.fromHtml(html, HtmlCompat.FROM_HTML_MODE_COMPACT).toString().trim())
        }
        .getOrElse { AnnotatedString(QuestionRichContent.plainText(html)) }

@Composable
private fun RichImage(src: String, alt: String?, maxHeight: Dp) {
    SubcomposeAsyncImage(
        model = src,
        contentDescription = alt,
        contentScale = ContentScale.Fit,
        alignment = Alignment.CenterStart,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp, max = maxHeight)
            .clip(RoundedCornerShape(Dimens.INPUT_CORNER_RADIUS)),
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
