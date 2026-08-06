package com.android.core.notification.push

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import com.android.core.notification.R

/**
 * The single channel every Core push lands on. Its id is fixed by the server payload
 * (`android.notification.channelId = "core-default"`), so renaming it here silently sends every
 * background notification to the SDK's "Miscellaneous" fallback instead.
 *
 * Created from `Application.onCreate` so it exists before the first push arrives: the FCM SDK draws
 * background notifications itself, without ever entering this process's code.
 */
object PushNotificationChannel {

    const val ID = "core-default"

    fun ensure(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        // IMPORTANCE_HIGH matches the payload's `android.priority = "high"`: these are outcomes the
        // user is waiting on (a letter verdict, a deadline hours away), not ambient chatter.
        val channel = NotificationChannel(
            ID,
            context.getString(R.string.core_push_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.core_push_channel_description)
        }
        manager.createNotificationChannel(channel)
    }
}
