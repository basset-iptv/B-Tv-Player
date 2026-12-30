package com.btvplayer.tv.alerts

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import com.btvplayer.tv.data.AlertKind
import com.btvplayer.tv.data.DynamicAlert

/**
 * Match events (kick-off, goal, penalties, full time) go out twice: as the in-app island alert and
 * as a real system notification, so they are seen even when the app is not on screen.
 */
object SportsNotifier {

    // A new channel id: a channel's sound is fixed when it is created, so an old silent channel
    // would keep swallowing every match sound on this box.
    private const val CHANNEL_ID = "btv_sports_events_v2"

    fun post(
        context: Context,
        id: String,
        title: String,
        body: String,
        badge: String,
        kind: AlertKind,
        sound: Boolean
    ) {
        AlertBus.emit(DynamicAlert(kind = kind, title = title, subtitle = body, badge = badge))

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Sports events",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                setSound(
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                enableVibration(false)
            }
            manager.createNotificationChannel(channel)
        }
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
        if (sound) {
            builder.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))
            builder.setDefaults(NotificationCompat.DEFAULT_SOUND)
        }
        runCatching { manager.notify(id.hashCode(), builder.build()) }
    }
}
