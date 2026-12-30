package com.btvplayer.tv.data

import android.content.Context
import java.io.File
import java.util.Locale

/**
 * One-tap cache clearing for Settings.
 *
 * Only the app's own cache directories are touched (downloaded images, temporary files). Logins,
 * playlists, favourites, reminders, watch history and every setting live in SharedPreferences and
 * in files/, so clearing here can never sign the user out or drop a subscription.
 */
object CacheManager {

    fun sizeBytes(context: Context): Long =
        cacheRoots(context).sumOf { dirSize(it) }

    /** Clears the cache directories and returns how many bytes were freed. */
    fun clear(context: Context): Long {
        val before = sizeBytes(context)
        cacheRoots(context).forEach { root ->
            root.listFiles()?.forEach { child ->
                runCatching { child.deleteRecursively() }
            }
        }
        val after = sizeBytes(context)
        return (before - after).coerceAtLeast(0L)
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 MB"
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1.0) {
            String.format(Locale.US, "%.1f MB", mb)
        } else {
            String.format(Locale.US, "%.0f KB", bytes / 1024.0)
        }
    }

    private fun cacheRoots(context: Context): List<File> =
        listOfNotNull(context.cacheDir, context.externalCacheDir).filter { it.exists() }

    private fun dirSize(file: File): Long = when {
        !file.exists() -> 0L
        file.isFile -> file.length()
        else -> file.listFiles()?.sumOf { dirSize(it) } ?: 0L
    }
}
