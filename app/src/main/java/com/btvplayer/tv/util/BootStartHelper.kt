package com.btvplayer.tv.util

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

/**
 * Opening the screen the user actually needs for "start on boot".
 *
 * The app declares RECEIVE_BOOT_COMPLETED and its receiver is registered, so plain Android will
 * deliver the boot broadcast. Several OEM builds (Xiaomi/MIUI TV boxes among them) add their own
 * autostart switch on top and drop the broadcast until the user allows it there. An app cannot
 * grant that permission; the most it can do is open the right screen.
 */
object BootStartHelper {

    private data class Entry(val pkg: String, val cls: String)

    private val knownScreens = listOf(
        Entry("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
        Entry("com.miui.securitycenter", "com.miui.powerkeeper.ui.HiddenAppsConfigActivity"),
        Entry("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
        Entry("com.huawei.systemmanager", "com.huawei.systemmanager.optimize.process.ProtectActivity"),
        Entry("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
        Entry("com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"),
        Entry("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
        Entry("com.letv.android.letvsafe", "com.letv.android.letvsafe.AutobootManageActivity")
    )

    /** Returns true when a settings screen was opened. */
    fun openAutostartSettings(context: Context): Boolean {
        for (entry in knownScreens) {
            val intent = Intent().apply {
                component = ComponentName(entry.pkg, entry.cls)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(intent) }.isSuccess) return true
        }
        val appDetails = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { context.startActivity(appDetails) }.isSuccess) return true
        val system = Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(system) }.isSuccess
    }
}
