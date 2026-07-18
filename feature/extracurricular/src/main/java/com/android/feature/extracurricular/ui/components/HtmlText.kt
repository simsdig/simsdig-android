package com.android.feature.extracurricular.ui.components

import android.widget.TextView
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.text.HtmlCompat

/** Renders server HTML (content/vision/mission bodies) via a TextView + HtmlCompat. */
@Composable
fun HtmlText(
    html: String,
    modifier: Modifier = Modifier,
) {
    val textColor = MaterialTheme.colorScheme.onSurface.toArgb()
    AndroidView(
        modifier = modifier,
        factory = { context -> TextView(context) },
        update = { tv ->
            tv.setTextColor(textColor)
            tv.textSize = 15f
            tv.setLineSpacing(0f, 1.3f)
            tv.text = HtmlCompat.fromHtml(html, HtmlCompat.FROM_HTML_MODE_COMPACT)
        },
    )
}
