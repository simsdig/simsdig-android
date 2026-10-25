package com.android.feature.studentcard.ui.card.components

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.studentcard.domain.model.StudentCardDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private const val RENDER_SCALE = 4

private const val ID_1_ASPECT_RATIO = 85.6f / 54f

private const val TWO_UP_ASPECT_RATIO = 2.2f

private const val BLANK_CHANNEL_FLOOR = 245

private val PAGE_CORNER_RADIUS = 12.dp

private const val MIN_SCALE = 1f
private const val MAX_SCALE = 6f

private const val DOUBLE_TAP_SCALE = 3f

private val VIEWER_INSET = 16.dp

@Composable
fun CardPreview(
    document: StudentCardDocument,
    modifier: Modifier = Modifier,
) {
    val pages = rememberCardPages(document)
    var zoomed by remember(document) { mutableStateOf<ImageBitmap?>(null) }

    if (pages == null) {
        PageFrame(aspectRatio = ID_1_ASPECT_RATIO, modifier = modifier) {
            CircularProgressIndicator(strokeWidth = 2.dp)
        }
        return
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        pages.forEachIndexed { index, page ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (pages.size > 1) {
                    Text(
                        text = sideLabel(index),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = CustomFontFamily,
                        color = TextSecondaryLight,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
                PageFrame(
                    aspectRatio = page.width.toFloat() / page.height.toFloat(),
                    modifier = Modifier.clickable(onClickLabel = "Perbesar kartu") { zoomed = page },
                ) {
                    Image(
                        bitmap = page,
                        contentDescription = "Kartu pelajar",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit,
                    )
                }
            }
        }

        ZoomHint()
    }

    zoomed?.let { page ->
        FullScreenPage(page = page, onDismiss = { zoomed = null })
    }
}

@Composable
private fun ZoomHint() {
    Row(
        modifier = Modifier.padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Default.ZoomIn,
            contentDescription = null,
            tint = Primary,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = "Ketuk kartu untuk memperbesar",
            fontSize = 12.sp,
            fontFamily = CustomFontFamily,
            color = TextSecondaryLight,
        )
    }
}

@Composable
private fun FullScreenPage(
    page: ImageBitmap,
    onDismiss: () -> Unit,
) {
    val pageRatio = page.width.toFloat() / page.height.toFloat()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f)),
            contentAlignment = Alignment.Center,
        ) {
            val turned = pageRatio > 1f && maxHeight > maxWidth

            Box(
                modifier = if (turned) {
                    Modifier
                        .requiredSize(width = maxHeight - VIEWER_INSET * 2, height = maxWidth)
                        .graphicsLayer { rotationZ = 90f }
                } else {
                    Modifier
                        .fillMaxSize()
                        .padding(VIEWER_INSET)
                },
                contentAlignment = Alignment.Center,
            ) {
                ZoomablePage(page = page, aspectRatio = pageRatio)
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.TopEnd),
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Tutup",
                    tint = Color.White,
                )
            }
        }
    }
}

@Composable
private fun ZoomablePage(page: ImageBitmap, aspectRatio: Float) {
    var scale by remember(page) { mutableFloatStateOf(MIN_SCALE) }
    var offset by remember(page) { mutableStateOf(Offset.Zero) }

    // Only the double-tap is animated. A pinch is already the reader's own finger movement, and
    // animating that would put the page a frame behind where they are holding it.
    var animate by remember(page) { mutableStateOf(false) }
    val settledScale by animateFloatAsState(targetValue = scale, label = "cardZoom")
    val drawnScale = if (animate) settledScale else scale

    fun clamp(candidate: Offset, forScale: Float, width: Float, height: Float): Offset {
        if (forScale <= MIN_SCALE) return Offset.Zero
        val maxX = width * (forScale - 1f) / 2f
        val maxY = height * (forScale - 1f) / 2f
        return Offset(candidate.x.coerceIn(-maxX, maxX), candidate.y.coerceIn(-maxY, maxY))
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(aspectRatio)
            .background(Color.White)
            .pointerInput(page) {
                detectTapGestures(
                    onDoubleTap = {
                        animate = true
                        scale = if (scale > MIN_SCALE) MIN_SCALE else DOUBLE_TAP_SCALE
                        offset = Offset.Zero
                    },
                )
            }
            .pointerInput(page) {
                detectTransformGestures { _, pan, zoom, _ ->
                    animate = false
                    val next = (scale * zoom).coerceIn(MIN_SCALE, MAX_SCALE)
                    offset = clamp(offset + pan, next, size.width.toFloat(), size.height.toFloat())
                    scale = next
                }
            },
    ) {
        Image(
            bitmap = page,
            contentDescription = "Kartu pelajar",
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = drawnScale
                    scaleY = drawnScale
                    translationX = offset.x
                    translationY = offset.y
                },
            contentScale = ContentScale.Fit,
        )
    }
}

private fun sideLabel(index: Int): String = when (index) {
    0 -> "Tampak depan"
    1 -> "Tampak belakang"
    else -> "Halaman ${index + 1}"
}

@Composable
private fun PageFrame(
    aspectRatio: Float,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(aspectRatio)
            .clip(RoundedCornerShape(PAGE_CORNER_RADIUS))
            // White, not a theme surface: this is paper, and the PDF is rendered onto it. A card
            // tinted by dark mode would misrepresent what comes out of the printer.
            .background(Color.White),
        contentAlignment = Alignment.Center,
        content = { content() },
    )
}

/**
 * Rasterises the PDF, once per document. [PdfRenderer] can only read a seekable file descriptor, so
 * the bytes are staged in the app's cache directory — and deleted again the moment the screen goes
 * away.
 */
@Composable
private fun rememberCardPages(document: StudentCardDocument): List<ImageBitmap>? {
    val context = LocalContext.current
    var pages by remember(document) { mutableStateOf<List<ImageBitmap>?>(null) }

    LaunchedEffect(document) {
        pages = withContext(Dispatchers.IO) { renderPages(File(context.cacheDir, STAGING_FILE_NAME), document) }
    }

    return pages
}

private fun renderPages(staging: File, document: StudentCardDocument): List<ImageBitmap> = try {
    staging.writeBytes(document.bytes)

    ParcelFileDescriptor.open(staging, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
        PdfRenderer(descriptor).use { renderer ->
            (0 until renderer.pageCount)
                .flatMap { index ->
                    renderer.openPage(index).use { page ->
                        Bitmap.createBitmap(
                            page.width * RENDER_SCALE,
                            page.height * RENDER_SCALE,
                            Bitmap.Config.ARGB_8888,
                        ).also { bitmap ->
                            // The PDF's own background is transparent where nothing is drawn;
                            // without this the card would render onto black in dark mode.
                            bitmap.eraseColor(AndroidColor.WHITE)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        }.let(::sides)
                    }
                }
                .map { it.asImageBitmap() }
        }
    }
} catch (_: Exception) {
    emptyList()
} finally {
    staging.delete()
}

private fun sides(sheet: Bitmap): List<Bitmap> {
    val scan = SheetScan(sheet)

    val spans = if (sheet.width.toFloat() / sheet.height >= TWO_UP_ASPECT_RATIO) {
        scan.aroundTheGutter()
    } else {
        listOf(0 until sheet.width)
    }

    return spans.map { span -> scan.crop(span) }
}

private class SheetScan(private val sheet: Bitmap) {

    private val width = sheet.width
    private val height = sheet.height
    private val pixels = IntArray(width * height).also {
        sheet.getPixels(it, 0, width, 0, 0, width, height)
    }

    fun aroundTheGutter(): List<IntRange> {
        val middle = width / 2
        if (!isBlankColumn(middle)) return listOf(0 until middle, middle until width)

        var start = middle
        while (start > 0 && isBlankColumn(start - 1)) start--
        var end = middle
        while (end < width - 1 && isBlankColumn(end + 1)) end++

        return listOf(0 until start, (end + 1) until width)
    }

    fun crop(span: IntRange): Bitmap {
        var left = span.first
        var right = span.last
        while (left < right && isBlankColumn(left)) left++
        while (right > left && isBlankColumn(right)) right--
        if (left >= right) return Bitmap.createBitmap(sheet, span.first, 0, span.count(), height)

        var top = 0
        var bottom = height - 1
        while (top < bottom && isBlankRow(top, left, right)) top++
        while (bottom > top && isBlankRow(bottom, left, right)) bottom--

        return Bitmap.createBitmap(sheet, left, top, right - left + 1, bottom - top + 1)
    }

    private fun isBlankColumn(x: Int): Boolean {
        for (y in 0 until height) if (!isBlank(pixels[y * width + x])) return false
        return true
    }

    private fun isBlankRow(y: Int, left: Int, right: Int): Boolean {
        val row = y * width
        for (x in left..right) if (!isBlank(pixels[row + x])) return false
        return true
    }

    private fun isBlank(pixel: Int): Boolean =
        (pixel shr 16 and 0xFF) >= BLANK_CHANNEL_FLOOR &&
            (pixel shr 8 and 0xFF) >= BLANK_CHANNEL_FLOOR &&
            (pixel and 0xFF) >= BLANK_CHANNEL_FLOOR
}

private const val STAGING_FILE_NAME = "student-card-preview.pdf"
