package com.android.feature.attendance.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.android.feature.attendance.R
import com.android.feature.attendance.data.local.AttendanceFailedPunch

/**
 * Tells the reader that a punch they were promised would be sent automatically was refused.
 *
 * The replay happens with the app closed by definition — that is what the queue is for — so the
 * persisted failure the attendance screen renders is not enough on its own: nobody reopens a screen
 * they believe is already done. This is the only channel that reaches them in time to punch again
 * while the window is still open.
 *
 * Posting is best-effort: `POST_NOTIFICATIONS` is requested once at first launch by `:app` and may
 * simply be denied, in which case the persisted record on the screen is the whole story.
 */
class AttendancePunchNotifier(private val context: Context) {

    companion object {
        private const val CHANNEL_ID = "attendance_punch_failures"
        private const val CHANNEL_NAME = "Presensi gagal terkirim"
    }

    fun notifyFailure(entry: AttendanceFailedPunch) {
        // Inlined rather than kept in a helper: lint only credits a POST_NOTIFICATIONS check when it
        // dominates the notify() call within the same body.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        ensureChannel()

        val gate = if (entry.isCheckIn) "masuk" else "keluar"
        val detail = entry.message?.takeIf { it.isNotBlank() }
            ?: "Presensi ditolak server saat dikirim ulang."

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_warning_24)
            .setContentTitle("Presensi $gate belum tercatat")
            .setContentText(detail)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$detail Buka aplikasi untuk mengeceknya."))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ERROR)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent())
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId(entry.clientRequestId), notification)
        }
    }

    /** Called once the failure has been acknowledged in-app, so the tray doesn't keep repeating it. */
    fun cancel(clientRequestId: String) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(notificationId(clientRequestId))
        }
    }

    /** One notification per queued punch, keyed off the idempotency key it already carries. */
    private fun notificationId(clientRequestId: String): Int = clientRequestId.hashCode()

    /**
     * The launcher intent rather than a deep link: this module has no compile-time handle on `:app`'s
     * activity, and the attendance screen is one tap from home.
     */
    private fun openAppIntent(): PendingIntent? {
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return null
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Pemberitahuan saat presensi yang tersimpan offline ditolak server."
        }
        manager.createNotificationChannel(channel)
    }
}
