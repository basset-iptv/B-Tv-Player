package com.btvplayer.tv.alerts

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import com.btvplayer.tv.data.AlertKind
import com.btvplayer.tv.data.DynamicAlert
import com.btvplayer.tv.data.LocalStore

class MatchReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra("title") ?: "B Tv Player"
        val subtitle = intent.getStringExtra("subtitle") ?: ""
        val badge = intent.getStringExtra("badge") ?: "5m"
        val matchId = intent.getStringExtra("match_id") ?: ""

        AlertBus.emit(
            DynamicAlert(
                kind = AlertKind.REMINDER,
                title = title,
                subtitle = subtitle,
                badge = badge
            )
        )

        val settings = LocalStore(context).loadSettings()
        val channelId = "btv_match_reminders_v2"
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Match Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                setSound(
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                    android.media.AudioAttributes.Builder()
                        .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                enableVibration(false)
            }
            manager.createNotificationChannel(channel)
        }

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)

        if (settings.reminderSoundEnabled) {
            builder.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))
            builder.setDefaults(NotificationCompat.DEFAULT_SOUND)
        }

        runCatching {
            manager.notify(matchId.hashCode(), builder.build())
        }
    }
}
