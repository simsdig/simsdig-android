package com.android.feature.cbt.ui.components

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
import coil3.compose.SubcomposeAsyncImage
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.cbt.ui.util.ExamRichContent
import com.android.feature.cbt.ui.util.ExamRichNode
import com.android.feature.cbt.ui.util.LatexPlainText

/**
 * Renders sanitized exam HTML — a question stem or an answer option (CR-579) — as formatted text,
 * remote images and formulas.
 *
 * Nothing here is clickable, on purpose: an option is selected by tapping its whole row, so this
 * must stay transparent to the parent's `selectable`/`toggleable` modifier no matter what the
 * author put inside it.
 */
@Composable
fun ExamRichText(
    html: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    color: Color = TextPrimaryLight,
    fontWeight: FontWeight? = null,
    imageMaxHeight: Dp = 220.dp,
) {
    val nodes = remember(html) { ExamRichContent.parse(html) }
    if (nodes.isEmpty()) return

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        nodes.forEach { node ->
            when (node) {
                is ExamRichNode.Html -> Text(
                    text = remember(node.html) { AnnotatedString.fromHtml(node.html) },
                    style = style,
                    fontWeight = fontWeight,
                    color = color,
                )

                is ExamRichNode.Image -> RichImage(
                    src = node.src,
                    alt = node.alt,
                    maxHeight = imageMaxHeight,
                )

                is ExamRichNode.Formula -> Formula(latex = node.latex, style = style)
            }
        }
    }
}

/**
 * A remote image inside a stem or an option. It is bounded rather than intrinsic — an option row has
 * to stay a row — and both its loading and its failure states occupy the same space, so the row
 * never resizes underneath a student who is mid-tap.
 */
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

/** A `data-latex` formula, typeset as far as Unicode allows and never left blank — see [LatexPlainText]. */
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
