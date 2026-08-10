package com.android.feature.lms.ui.components

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VideoCall
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil3.compose.AsyncImage
import com.android.core.common.Resource
import com.android.core.common.files.ResolveAssetUrlUseCase
import kotlinx.coroutines.delay
import org.koin.compose.koinInject

/**
 * Per-type renderers for a material's body.
 *
 * A material is not always a PDF: the backend serves TEXT, PDF, AUDIO, VIDEO and MEET_LINK, and
 * feeding any of the latter to `PdfRenderer` only produced a blank screen. Each type now gets the
 * renderer it needs — the same split iOS makes with `PDFKitView` / `MaterialAudioPlayer` /
 * `MaterialVideoPlayer` / a join-meeting button.
 *
 * Playback uses the platform `MediaPlayer` / `VideoView` (the twins of iOS's `AVPlayer`), so no
 * media library is pulled into the build for it.
 */

/** A stored reference resolved to a URL a plain media consumer can actually fetch. */
internal sealed interface MediaSource {
    data object Loading : MediaSource
    data class Ready(val url: String) : MediaSource
    data class Failed(val message: String) : MediaSource
}

/**
 * Exchanges a stored reference for a directly loadable URL. Private objects answer `403` on the
 * CDN, so they're presigned first; a public asset or an absolute link passes straight through.
 *
 * Shared with the inline images in [HtmlText]: an `<img>` inside authored HTML carries the same
 * reference shapes as a material's own file, and Coil can fetch a bare key or an `/api/files/…`
 * route no better than `MediaPlayer` can.
 */
@Composable
internal fun rememberMediaSource(
    reference: String,
    resolveAssetUrl: ResolveAssetUrlUseCase = koinInject(),
): MediaSource = produceState<MediaSource>(MediaSource.Loading, reference) {
    if (reference.isBlank()) {
        value = MediaSource.Failed("Tautan materi tidak tersedia.")
        return@produceState
    }
    value = when (val resolved = resolveAssetUrl(reference)) {
        is Resource.Success -> MediaSource.Ready(resolved.data.orEmpty())
        else -> MediaSource.Failed(resolved.message ?: "Gagal memuat materi")
    }
}.value

/** Inline audio player: play/pause, a scrubber and elapsed/total time — iOS `MaterialAudioPlayer`. */
@Composable
fun MaterialAudioPlayer(reference: String, modifier: Modifier = Modifier) {
    when (val source = rememberMediaSource(reference)) {
        MediaSource.Loading -> MediaLoading(modifier)
        is MediaSource.Failed -> MediaNote(source.message, modifier)
        is MediaSource.Ready -> AudioTransport(url = source.url, modifier = modifier)
    }
}

@Composable
private fun AudioTransport(url: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val player = remember(url) { MediaPlayer() }
    var isPlaying by remember(url) { mutableStateOf(false) }
    var isPrepared by remember(url) { mutableStateOf(false) }
    var isScrubbing by remember(url) { mutableStateOf(false) }
    var durationMs by remember(url) { mutableIntStateOf(0) }
    var positionMs by remember(url) { mutableIntStateOf(0) }
    var errorMessage by remember(url) { mutableStateOf<String?>(null) }

    DisposableEffect(player) {
        player.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build(),
        )
        player.setOnPreparedListener {
            isPrepared = true
            durationMs = it.duration.coerceAtLeast(0)
        }
        player.setOnCompletionListener {
            isPlaying = false
            positionMs = durationMs
        }
        player.setOnErrorListener { _, _, _ ->
            errorMessage = "Audio gagal diputar."
            isPlaying = false
            true
        }
        try {
            player.setDataSource(context, url.toUri())
            player.prepareAsync()
        } catch (e: Exception) {
            errorMessage = "Audio gagal dimuat."
        }
        onDispose { player.release() }
    }

    // Polled rather than observed: MediaPlayer has no position callback, and a 300ms tick is enough
    // to keep the scrubber honest without spinning while paused or while the user is dragging it.
    LaunchedEffect(isPlaying, isScrubbing) {
        while (isPlaying && !isScrubbing) {
            positionMs = player.currentPosition
            delay(300)
        }
    }

    // Audio must not keep playing over whatever the student switches to — there is no notification
    // to stop it from.
    PauseWhenStopped(isPlaying) {
        player.pause()
        isPlaying = false
    }

    if (errorMessage != null) {
        MediaNote(errorMessage!!, modifier)
        return
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
                .clickable(enabled = isPrepared) {
                    if (isPlaying) {
                        player.pause()
                        isPlaying = false
                    } else {
                        if (durationMs > 0 && positionMs >= durationMs) player.seekTo(0)
                        player.start()
                        isPlaying = true
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            if (isPrepared) {
                Icon(
                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (isPlaying) "Jeda" else "Putar",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(24.dp),
                )
            } else {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            }
        }
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Slider(
                value = positionMs.toFloat(),
                onValueChange = {
                    isScrubbing = true
                    positionMs = it.toInt()
                },
                onValueChangeFinished = {
                    player.seekTo(positionMs)
                    isScrubbing = false
                },
                valueRange = 0f..durationMs.coerceAtLeast(1).toFloat(),
                enabled = isPrepared && durationMs > 0,
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TimeLabel(positionMs)
                TimeLabel(durationMs)
            }
        }
    }
}

@Composable
private fun TimeLabel(millis: Int) {
    val totalSeconds = (millis / 1000).coerceAtLeast(0)
    Text(
        text = "%d:%02d".format(totalSeconds / 60, totalSeconds % 60),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * Inline video player. A YouTube link is not a media stream — `VideoView` can't play it and an
 * in-app embed is blocked by YouTube's embedder-identity enforcement — so it renders as a thumbnail
 * with a play badge that opens the YouTube app (or the browser). An uploaded file plays in place.
 */
@Composable
fun MaterialVideoPlayer(reference: String, modifier: Modifier = Modifier) {
    val youTubeId = remember(reference) { youTubeVideoId(reference) }
    if (youTubeId != null) {
        YouTubeThumbnail(videoId = youTubeId, url = reference, modifier = modifier)
        return
    }
    when (val source = rememberMediaSource(reference)) {
        MediaSource.Loading -> MediaLoading(modifier)
        is MediaSource.Failed -> MediaNote(source.message, modifier)
        is MediaSource.Ready -> NativeVideoPlayer(url = source.url, modifier = modifier)
    }
}

@Composable
private fun NativeVideoPlayer(url: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var errorMessage by remember(url) { mutableStateOf<String?>(null) }
    val videoView = remember(url) {
        VideoView(context).apply {
            setOnErrorListener { _, _, _ ->
                errorMessage = "Video gagal diputar."
                true
            }
            // Park on the first frame so the card shows a poster instead of a black box.
            setOnPreparedListener { seekTo(1) }
            setVideoURI(url.toUri())
        }
    }

    DisposableEffect(videoView) {
        val controller = MediaController(context)
        controller.setAnchorView(videoView)
        videoView.setMediaController(controller)
        onDispose { videoView.stopPlayback() }
    }

    PauseWhenStopped(true) { if (videoView.isPlaying) videoView.pause() }

    if (errorMessage != null) {
        MediaNote(errorMessage!!, modifier)
        return
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        AndroidView(factory = { videoView }, modifier = Modifier.fillMaxSize())
    }
}

@Composable
private fun YouTubeThumbnail(videoId: String, url: String, modifier: Modifier = Modifier) {
    val openLink = rememberLinkOpener()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .background(Color.Black)
            .clickable { openLink(url) },
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = "https://img.youtube.com/vi/$videoId/hqdefault.jpg",
            contentDescription = "Buka di YouTube",
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .size(60.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.6f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(34.dp),
            )
        }
    }
}

/**
 * A meeting link is an external CTA, not embeddable content. The label names the provider so the
 * student knows what will open — iOS `meetingLabel(for:)`.
 */
@Composable
fun MeetLinkButton(url: String, modifier: Modifier = Modifier) {
    if (url.isBlank()) {
        MediaNote("Tautan pertemuan tidak tersedia.", modifier)
        return
    }
    val openLink = rememberLinkOpener()
    Button(
        onClick = { openLink(url) },
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp),
        shape = RoundedCornerShape(12.dp),
    ) {
        Icon(Icons.Filled.VideoCall, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(text = meetingLabel(url), fontWeight = FontWeight.SemiBold)
    }
}

private fun meetingLabel(url: String): String {
    val host = runCatching { url.toUri().host }.getOrNull().orEmpty().lowercase()
    return when {
        host.contains("meet.google") -> "Gabung Google Meet"
        host.contains("zoom.") -> "Gabung Zoom"
        host.contains("webex.") -> "Gabung Webex"
        host.contains("teams.") -> "Gabung Microsoft Teams"
        else -> "Gabung Pertemuan"
    }
}

/** The video id in a watch/short/embed/youtu.be URL, or null when this isn't a YouTube link. */
private fun youTubeVideoId(url: String): String? {
    val uri = runCatching { url.toUri() }.getOrNull() ?: return null
    val host = uri.host?.lowercase()?.removePrefix("www.") ?: return null
    val path = uri.path.orEmpty()
    val id = when {
        host == "youtu.be" -> path.trim('/').substringBefore('/')
        host.endsWith("youtube.com") || host.endsWith("youtube-nocookie.com") -> when {
            path == "/watch" -> uri.getQueryParameter("v")
            path.startsWith("/embed/") || path.startsWith("/shorts/") || path.startsWith("/live/") ->
                path.trim('/').substringAfter('/').substringBefore('/')

            else -> null
        }

        else -> null
    }
    return id?.takeIf { it.isNotBlank() }
}

/** Runs [onStop] when the screen leaves the foreground, so media never plays on unseen. */
@Composable
private fun PauseWhenStopped(enabled: Boolean, onStop: () -> Unit) {
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, enabled) {
        val observer = LifecycleEventObserver { _, event ->
            if (enabled && event == Lifecycle.Event.ON_STOP) onStop()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
}

@Composable
private fun MediaLoading(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(120.dp),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
    }
}

/** The "nothing to play here" line — an unresolvable reference or a player that gave up. */
@Composable
private fun MediaNote(message: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
