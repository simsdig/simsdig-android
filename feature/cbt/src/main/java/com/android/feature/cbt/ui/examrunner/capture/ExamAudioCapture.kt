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
                delay(RETRY_BACKOFF_MS)
                null
            }
            if (bytes != null && bytes.isNotEmpty()) onChunkCaptured(bytes)
        }
    }
}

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
