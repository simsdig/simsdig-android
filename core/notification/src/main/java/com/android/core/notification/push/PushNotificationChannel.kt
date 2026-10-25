package com.android.core.notification.push

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import com.android.core.notification.R

object PushNotificationChannel {

    const val ID = "core-default"

    fun ensure(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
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
