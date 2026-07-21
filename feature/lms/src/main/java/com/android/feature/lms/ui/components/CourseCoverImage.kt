package com.android.feature.lms.ui.components

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import coil3.compose.AsyncImage
import com.android.feature.lms.R

/**
 * Course cover renderer shared by the list card and the detail overview — same branded fallback
 * banner either way. Fills whatever frame the caller gives it; the caller applies size/clip last.
 */
@Composable
fun CourseCoverImage(coverImage: String, modifier: Modifier = Modifier) {
    if (coverImage.isNotBlank()) {
        AsyncImage(
            model = coverImage,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier,
        )
    } else {
        Image(
            painter = painterResource(id = R.drawable.classroom_default_banner),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier,
        )
    }
}
