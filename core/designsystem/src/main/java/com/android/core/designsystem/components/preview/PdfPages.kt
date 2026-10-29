package com.android.core.designsystem.components.preview

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

enum class PdfOpenFailure {
    /** The file is gone or cannot be read, such as a cache entry cleared under the viewer. */
    Unreadable,

    /** The file opens but is not a PDF the platform renderer accepts, such as an HTML error page. */
    NotAPdf,
}

/**
 * Renders every page of a PDF already on disk, each scaled to the width and capped in memory.
 * [onOpenFailed] is called once when [file] cannot be opened; nothing is drawn in that case.
 */
@Composable
fun PdfPages(
    file: File,
    onOpenFailed: (PdfOpenFailure) -> Unit,
    modifier: Modifier = Modifier,
) {
    var pdfRenderer by remember { mutableStateOf<PdfRenderer?>(null) }
    var pageCount by remember { mutableIntStateOf(0) }
    // One lock shared by the renders and by disposal. Not the renderer itself: it is nulled on the
    // way out, and a monitor that can disappear is no monitor at all.
    val renderLock = remember { Any() }
    val currentOnOpenFailed by rememberUpdatedState(onOpenFailed)

    DisposableEffect(file) {
        val fileDescriptor = try {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        } catch (_: Exception) {
            null
        }
        val renderer = fileDescriptor?.let { descriptor ->
            try {
                PdfRenderer(descriptor)
            } catch (_: Exception) {
                runCatching { descriptor.close() }
                null
            }
        }

        pdfRenderer = renderer
        pageCount = renderer?.pageCount ?: 0
        when {
            fileDescriptor == null -> currentOnOpenFailed(PdfOpenFailure.Unreadable)
            renderer == null -> currentOnOpenFailed(PdfOpenFailure.NotAPdf)
        }

        onDispose {
            // Disposal races an in-flight render. Cancelling the page coroutine does not interrupt a
            // thread already inside the synchronized block below, so without taking the same monitor
            // close() can run while a page is still open - which throws (AND-144).
            synchronized(renderLock) {
                runCatching { renderer?.close() }
            }
            runCatching { fileDescriptor?.close() }
        }
    }

    val renderer = pdfRenderer ?: return
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        items(pageCount) { index ->
            PdfPage(pdfRenderer = renderer, renderLock = renderLock, pageIndex = index)
        }
    }
}

@Composable
private fun PdfPage(pdfRenderer: PdfRenderer, renderLock: Any, pageIndex: Int) {
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var failed by remember { mutableStateOf(false) }

    LaunchedEffect(pageIndex) {
        val rendered = withContext(Dispatchers.Default) {
            // PdfRenderer allows one open page at a time per renderer, so concurrent page
            // composition has to be serialised or the second call throws.
            synchronized(renderLock) { renderPage(pdfRenderer, pageIndex) }
        }
        if (rendered == null) failed = true else bitmap = rendered
    }

    val pageBitmap = bitmap
    when {
        pageBitmap != null -> Image(
            bitmap = pageBitmap.asImageBitmap(),
            contentDescription = "Halaman ${pageIndex + 1}",
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .background(Color.White),
            contentScale = ContentScale.FillWidth,
        )

        else -> Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 200.dp)
                .padding(16.dp)
                .background(Color.White),
            contentAlignment = Alignment.Center,
        ) {
            if (failed) {
                Text(
                    text = "Gagal memuat halaman ${pageIndex + 1}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(16.dp),
                )
            } else {
                CircularProgressIndicator(strokeWidth = 2.dp)
            }
        }
    }
}

/** Null when the page cannot be drawn; the caller holds the render lock. */
private fun renderPage(pdfRenderer: PdfRenderer, pageIndex: Int): Bitmap? = try {
    val page = pdfRenderer.openPage(pageIndex)
    // close() in a finally: a page left open makes every later openPage throw, and turns closing
    // the viewer into a guaranteed crash (AND-144).
    try {
        val size = pdfPageBitmapSize(page.width, page.height)
        createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.WHITE)
            page.render(this, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        }
    } finally {
        page.close()
    }
} catch (_: Exception) {
    null
} catch (_: OutOfMemoryError) {
    // Even a capped page can fail on a phone short of memory. On Dispatchers.Default an uncaught
    // Error kills the process, so the page shows a message instead (SG-332).
    null
}
