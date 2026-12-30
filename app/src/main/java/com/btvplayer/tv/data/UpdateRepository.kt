package com.btvplayer.tv.data

import android.content.Context
import android.content.Intent
import android.app.PendingIntent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.btvplayer.tv.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

class UpdateRepository(private val context: Context) {
    companion object {
        /**
         * The downloaded update, kept while he is on the system's "install unknown apps" screen.
         * onResume finishes the install from it instead of making him press update again.
         */
        @Volatile
        var pendingInstallApk: java.io.File? = null
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun checkForUpdate(manifestUrl: String): Result<UpdateInfo?> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = manifestUrl.trim()
            if (clean.isBlank() || clean.contains("USERNAME/")) {
                return@runCatching null
            }
            // raw.githubusercontent.com answers with max-age=300, so a plain request can hand back
            // the previous version.json for up to five minutes after a release. The cache buster
            // and the no-cache headers make every check ask the origin instead.
            val separator = if (clean.contains("?")) "&" else "?"
            val req = Request.Builder()
                .url(clean + separator + "t=" + System.currentTimeMillis())
                .header("User-Agent", "B-Tv-Player/${BuildConfig.VERSION_NAME}")
                .header("Cache-Control", "no-cache")
                .header("Pragma", "no-cache")
                .cacheControl(CacheControl.FORCE_NETWORK)
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val o = JSONObject(resp.body?.string().orEmpty())
                val code = o.optInt("versionCode", 0)
                if (code <= BuildConfig.VERSION_CODE) {
                    null
                } else {
                    UpdateInfo(
                        versionCode = code,
                        versionName = o.optString("versionName", "v$code"),
                        apkUrl = o.optString("apkUrl"),
                        changelogAr = o.optString("changelogAr"),
                        changelogEn = o.optString("changelogEn"),
                        sha256 = o.optString("sha256")
                    )
                }
            }
        }
    }

    suspend fun downloadApk(apkUrl: String, expectedSha256: String = "", onProgress: (Int) -> Unit): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
                val target = File(updatesDir, "BTvPlayer-update.apk")
                if (target.exists()) target.delete()

                val req = Request.Builder().url(apkUrl).build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("HTTP ${resp.code}")
                    val body = resp.body ?: error("Empty download body")
                    val total = body.contentLength()
                    body.byteStream().use { input ->
                        FileOutputStream(target).use { output ->
                            val buf = ByteArray(16 * 1024)
                            var read: Int
                            var sum = 0L
                            var lastPct = -1
                            while (input.read(buf).also { read = it } != -1) {
                                output.write(buf, 0, read)
                                sum += read
                                if (total > 0L) {
                                    val pct = ((sum * 100L) / total).toInt().coerceIn(0, 100)
                                    if (pct != lastPct) {
                                        lastPct = pct
                                        onProgress(pct)
                                    }
                                }
                            }
                            output.flush()
                        }
                    }
                }
                if (expectedSha256.isNotBlank()) {
                    val digest = java.security.MessageDigest.getInstance("SHA-256")
                    target.inputStream().use { inp -> val b = ByteArray(64 * 1024); var r: Int; while (inp.read(b).also { r = it } != -1) digest.update(b, 0, r) }
                    val actual = digest.digest().joinToString("") { "%02x".format(it) }
                    if (!actual.equals(expectedSha256, true)) { target.delete(); error("SHA-256 mismatch") }
                }
                target
            }
        }

    /** The update already downloaded on this device, if it is still there and looks complete. */
    fun cachedUpdateFile(): File? {
        val f = File(File(context.cacheDir, "updates"), "BTvPlayer-update.apk")
        if (!f.exists() || f.length() < 1_000_000L) return null
        // After an update has actually been installed the old file is dead weight: it is not newer
        // than the app any more, so the install button must not keep offering it. Read both versions
        // and delete the file when it is the same or older.
        val cachedCode = runCatching {
            context.packageManager.getPackageArchiveInfo(f.absolutePath, 0)?.let { info ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else info.versionCode.toLong()
            }
        }.getOrNull() ?: 0L
        val installedCode = runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else info.versionCode.toLong()
        }.getOrDefault(0L)
        if (cachedCode in 1..installedCode) {
            f.delete()
            return null
        }
        return f
    }

    /** What happened when the app asked the system to install the downloaded update. */
    enum class InstallAttempt { STARTED, NEEDS_PERMISSION, NO_INSTALLER, FILE_MISSING }

    /**
     * Install the update by every route the box might accept, and say which one applied so the screen
     * can explain a refusal instead of going silent. A package-installer session comes first because
     * it still works on boxes where no app answers an "open this APK" intent.
     */
    fun installUpdate(apkFile: File): InstallAttempt {
        if (!apkFile.exists() || apkFile.length() < 1_000_000L) return InstallAttempt.FILE_MISSING
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            runCatching { openInstallPermissionScreen() }
            return InstallAttempt.NEEDS_PERMISSION
        }
        if (runCatching { installWithSession(apkFile) }.getOrDefault(false)) return InstallAttempt.STARTED
        if (runCatching { launchInstaller(apkFile) }.getOrDefault(false)) return InstallAttempt.STARTED
        if (runCatching { launchLegacyInstaller(apkFile) }.getOrDefault(false)) return InstallAttempt.STARTED
        return InstallAttempt.NO_INSTALLER
    }

    fun openInstallPermissionScreen() {
        val permIntent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val opened = runCatching { context.startActivity(permIntent) }.isSuccess
        if (!opened) {
            // Some boxes have no per-app screen; the app details page still gets him there.
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }

    /** The documented programmatic route; the system still shows its own confirmation. */
    private fun installWithSession(apkFile: File): Boolean {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        val sessionId = installer.createSession(params)
        installer.openSession(sessionId).use { session ->
            apkFile.inputStream().use { input ->
                session.openWrite("btv_update.apk", 0L, apkFile.length()).use { output ->
                    input.copyTo(output)
                    session.fsync(output)
                }
            }
            val resultIntent = Intent(context, com.btvplayer.tv.alerts.InstallResultReceiver::class.java)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            val pending = PendingIntent.getBroadcast(context, sessionId, resultIntent, flags)
            session.commit(pending.intentSender)
        }
        return true
    }

    private fun launchLegacyInstaller(apkFile: File): Boolean {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
        val intent = Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
            data = uri
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(intent) }.isSuccess
    }

    fun launchInstaller(apkFile: File): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(permIntent)
            return false
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        // A TV box can answer this with nothing installed to handle it. That used to be silent, so
        // the button looked dead; the result tells the caller to show what went wrong.
        return runCatching { context.startActivity(intent) }.isSuccess
    }
}
