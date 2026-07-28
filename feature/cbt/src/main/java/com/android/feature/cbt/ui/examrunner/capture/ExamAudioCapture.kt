package com.android.feature.cbt.ui.examrunner.capture

import android.Manifest
import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.android.feature.cbt.ui.components.permission.hasPermission
import com.android.feature.cbt.ui.components.permission.rememberMicrophonePermissionRequester
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Records short microphone chunks while the committee has this attempt unmuted (AND-52) and posts
 * each one via [onChunkCaptured]. RECORD_AUDIO is requested lazily — the first time [micUnmuted]
 * actually turns true, not up front — since most students never trigger it. A denial, or any
 * recording failure, just skips that unmute window silently; it never blocks the exam (DoD).
 *
 * Uses [kotlinx.coroutines.delay] (cancellable) rather than a blocking sleep to pace each chunk,
 * so a re-mute mid-segment stops recording promptly: [recordingActive] flipping false cancels this
 * effect's coroutine, and [recordAudioChunk]'s `finally` stops/releases the recorder right away —
 * the in-flight (truncated) chunk is discarded rather than uploaded.
 */
@Composable
fun ExamAudioCapture(active: Boolean, micUnmuted: Boolean, onChunkCaptured: (ByteArray) -> Unit) {
    val context = LocalContext.current

    var hasMicPermission by remember { mutableStateOf(context.hasPermission(Manifest.permission.RECORD_AUDIO)) }
    val requestMicPermission = rememberMicrophonePermissionRequester(
        onPermissionGranted = { hasMicPermission = true },
    )

    LaunchedEffect(active, micUnmuted) {
        if (active && micUnmuted && !hasMicPermission) requestMicPermission()
    }

    val recordingActive = active && micUnmuted && hasMicPermission
    LaunchedEffect(recordingActive) {
        if (!recordingActive) return@LaunchedEffect
        while (isActive) {
            val bytes = try {
                withContext(Dispatchers.IO) { recordAudioChunk(context) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Audio chunk recording failed", e)
                // Avoids a tight retry loop if the failure is persistent (e.g. mic permission
                // revoked mid-exam) — a successful chunk is already paced by its own duration.
                delay(RETRY_BACKOFF_MS)
                null
            }
            if (bytes != null && bytes.isNotEmpty()) onChunkCaptured(bytes)
        }
    }
}

/** Records [CHUNK_DURATION_MS] of WEBM/Opus audio to a temp file and returns its bytes. */
private suspend fun recordAudioChunk(context: Context): ByteArray {
    val outputFile = File.createTempFile("exam_audio_", ".webm", context.cacheDir)
    val recorder = createMediaRecorder(context)
    return try {
        recorder.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.WEBM)
            setAudioEncoder(MediaRecorder.AudioEncoder.OPUS)
            setAudioSamplingRate(AUDIO_SAMPLE_RATE_HZ)
            setAudioEncodingBitRate(AUDIO_BIT_RATE)
            setOutputFile(outputFile.absolutePath)
            prepare()
            start()
        }
        try {
            delay(CHUNK_DURATION_MS)
        } finally {
            // Reached on both a normal segment end and a cancellation (re-mute) — stopping here
            // (rather than after readBytes below) is what makes a re-mute take effect promptly.
            runCatching { recorder.stop() }
        }
        outputFile.readBytes()
    } finally {
        recorder.release()
        outputFile.delete()
    }
}

private fun createMediaRecorder(context: Context): MediaRecorder =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        MediaRecorder(context)
    } else {
        @Suppress("DEPRECATION")
        MediaRecorder()
    }

private const val TAG = "ExamAudioCapture"
private const val CHUNK_DURATION_MS = 5000L
private const val RETRY_BACKOFF_MS = 1000L
private const val AUDIO_SAMPLE_RATE_HZ = 16_000
private const val AUDIO_BIT_RATE = 32_000
