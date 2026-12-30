package com.btvplayer.tv.alerts

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import com.btvplayer.tv.data.AlertKind
import com.btvplayer.tv.data.DynamicAlert

/**
 * The result of a package-installer session. The system shows its own confirmation dialog, but when
 * the install is refused (no permission, blocked by the box, bad package) the only trace used to be
 * silence, so this turns it into something he can see on screen.
 */
class InstallResultReceiver : BroadcastReceiver() {

    companion object {
        /** Last outcome, so the settings screen can show it after the system dialog closes. */
        @Volatile
        var lastStatus: String = ""
    }

    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()
        lastStatus = when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> "waiting"
            PackageInstaller.STATUS_SUCCESS -> "success"
            PackageInstaller.STATUS_FAILURE_ABORTED -> "aborted"
            PackageInstaller.STATUS_FAILURE_BLOCKED -> "blocked"
            PackageInstaller.STATUS_FAILURE_CONFLICT -> "conflict"
            PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> "incompatible"
            PackageInstaller.STATUS_FAILURE_INVALID -> "invalid"
            PackageInstaller.STATUS_FAILURE_STORAGE -> "storage"
            else -> "failure: $message"
        }

        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            // The system wants the user to confirm; open its own screen.
            val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
            if (confirm != null) {
                runCatching {
                    confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(confirm)
                }
            }
            return
        }

        if (status != PackageInstaller.STATUS_SUCCESS) {
            AlertBus.emit(
                DynamicAlert(
                    kind = AlertKind.INFO,
                    title = "التركيب مرفوض",
                    subtitle = lastStatus,
                    badge = "APK"
                )
            )
        }
    }
}
