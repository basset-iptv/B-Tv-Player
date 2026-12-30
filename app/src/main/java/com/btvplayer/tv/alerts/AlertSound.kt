package com.btvplayer.tv.alerts

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.os.Build

/**
 * The in-app alert island is drawn by us, so the system's notification sound does not follow it.
 * This plays the box's notification sound ourselves, on the notification stream, so an alert is
 * heard even while a channel is playing on the media stream.
 */
object AlertSound {

    private var ringtone: Ringtone? = null
    private var tone: ToneGenerator? = null

    fun play(context: Context) {
        runCatching {
            if (ringtone?.isPlaying == true) ringtone?.stop()
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            val r = uri?.let { RingtoneManager.getRingtone(context.applicationContext, it) }
            if (r != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    r.audioAttributes = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                }
                ringtone = r
                r.play()
            } else {
                // No notification sound configured on the box: a short beep is better than silence.
                val t = tone ?: ToneGenerator(AudioManager.STREAM_NOTIFICATION, 85).also { tone = it }
                t.startTone(ToneGenerator.TONE_PROP_BEEP2, 500)
            }
        }
    }

    fun release() {
        runCatching { ringtone?.stop() }
        ringtone = null
        runCatching { tone?.release() }
        tone = null
    }
}
