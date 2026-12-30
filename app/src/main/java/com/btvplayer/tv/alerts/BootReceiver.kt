package com.btvplayer.tv.alerts

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.btvplayer.tv.MainActivity
import com.btvplayer.tv.data.LocalStore

/**
 * Opens the player when the device finishes booting, if the user turned that on in Settings.
 * Android 10+ restricts background activity starts, so this is best effort: on TV boxes that
 * allow it the app opens by itself, otherwise the launcher icon is still there.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != "android.intent.action.QUICKBOOT_POWERON") return
        val settings = runCatching { LocalStore(context).loadSettings() }.getOrNull() ?: return
        if (!settings.launchOnBoot) return
        runCatching {
            context.startActivity(
                Intent(context, MainActivity::class.java).addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                )
            )
        }
    }
}
