package com.btvplayer.tv.alerts

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.btvplayer.tv.data.AppLanguage
import com.btvplayer.tv.data.MatchItem

object ReminderScheduler {
    fun scheduleFiveMinutesBefore(context: Context, match: MatchItem, language: AppLanguage) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val triggerAt = match.kickoffEpochMs - (5L * 60L * 1000L)
        if (triggerAt <= System.currentTimeMillis() - 60_000L) return

        val safeTrigger = maxOf(triggerAt, System.currentTimeMillis() + 3_000L)
        val pending = pendingIntentFor(context, match, language)

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTrigger, pending)
            } else {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTrigger, pending)
            }
        }
    }

    fun cancel(context: Context, matchId: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, MatchReminderReceiver::class.java)
        val pending = PendingIntent.getBroadcast(
            context,
            matchId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pending)
    }

    private fun pendingIntentFor(context: Context, match: MatchItem, language: AppLanguage): PendingIntent {
        val title = if (language == AppLanguage.AR) {
            "باقي 5 دقائق: ${match.homeTeam} × ${match.awayTeam}"
        } else {
            "5 min left: ${match.homeTeam} vs ${match.awayTeam}"
        }
        val subtitle = if (language == AppLanguage.AR) {
            "تبدأ ${match.displayTime} • افتح قسم الرياضة للمتابعة"
        } else {
            "Kickoff ${match.displayTime} • Follow live in Sports"
        }
        val intent = Intent(context, MatchReminderReceiver::class.java).apply {
            putExtra("match_id", match.id)
            putExtra("title", title)
            putExtra("subtitle", subtitle)
            putExtra("badge", if (language == AppLanguage.AR) "تذكير" else "5m")
        }
        return PendingIntent.getBroadcast(
            context,
            match.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
