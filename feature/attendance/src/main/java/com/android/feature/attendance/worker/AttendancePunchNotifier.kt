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

    fun cancel(clientRequestId: String) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(notificationId(clientRequestId))
        }
    }

    private fun notificationId(clientRequestId: String): Int = clientRequestId.hashCode()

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
