package com.android.feature.violation.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.android.core.designsystem.components.zoom.LocalImageViewer
import com.android.core.designsystem.theme.SurfaceContainerHigh

/** Turns a stored photo key into a fetchable URL; null while it cannot be resolved, so the slot stays a placeholder. */
fun interface ViolationPhotoUrls {
    suspend fun urlOf(key: String): String?

    companion object {
        val None = ViolationPhotoUrls { null }
    }
}

@Composable
fun ViolationPhotoThumb(
    photoKey: String,
    photoUrls: ViolationPhotoUrls,
    size: Dp,
    modifier: Modifier = Modifier,
    zoomable: Boolean = false
) {
    val url by produceState<String?>(initialValue = null, photoKey, photoUrls) { value = photoUrls.urlOf(photoKey) }
    val viewer = LocalImageViewer.current
    val clickable = if (zoomable && url != null && viewer != null) {
        Modifier.clickable { viewer.open(url.orEmpty(), "Foto bukti pelanggaran") }
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(8.dp))
            .background(SurfaceContainerHigh)
            .then(clickable)
    ) {
        url?.let {
            AsyncImage(
                model = it,
                contentDescription = "Foto bukti pelanggaran",
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size)
            )
        }
    }
}
