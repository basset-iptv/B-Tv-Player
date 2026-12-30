package com.btvplayer.tv.player

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.PixelCopy
import android.view.View
import android.view.Window
import java.io.File
import java.io.FileOutputStream

/**
 * Captures what is actually on the video surface, without the system screen-capture dialog:
 * PixelCopy reads the app's own window, so no MediaProjection consent is needed. A stream the box
 * marks as secure (DRM) still comes back black, which the caller reports as a failed shot instead
 * of saving an empty picture.
 */
object Screenshot {

    fun capture(window: Window, anchor: View, onResult: (String?) -> Unit) {
        val loc = IntArray(2)
        anchor.getLocationInWindow(loc)
        val w = anchor.width
        val h = anchor.height
        if (w <= 0 || h <= 0) {
            onResult(null)
            return
        }
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val handler = Handler(Looper.getMainLooper())
        runCatching {
            PixelCopy.request(
                window,
                android.graphics.Rect(loc[0], loc[1], loc[0] + w, loc[1] + h),
                bitmap,
                { result ->
                    if (result != PixelCopy.SUCCESS) {
                        onResult(null)
                    } else {
                        val blank = bitmap.getPixel(w / 2, h / 2) == 0 && isMostlyBlack(bitmap)
                        onResult(if (blank) null else save(anchor.context, bitmap))
                    }
                },
                handler
            )
        }.onFailure { onResult(null) }
    }

    private fun isMostlyBlack(bmp: Bitmap): Boolean {
        var dark = 0
        var total = 0
        val stepX = (bmp.width / 24).coerceAtLeast(1)
        val stepY = (bmp.height / 14).coerceAtLeast(1)
        var y = 0
        while (y < bmp.height) {
            var x = 0
            while (x < bmp.width) {
                val p = bmp.getPixel(x, y)
                if ((p and 0xFFFFFF) == 0) dark++
                total++
                x += stepX
            }
            y += stepY
        }
        return total > 0 && dark.toFloat() / total > 0.98f
    }

    private fun save(context: Context, bitmap: Bitmap): String? {
        val name = "B-Tv-Player-${System.currentTimeMillis()}.png"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/B Tv Player")
            }
            val uri = runCatching {
                context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            }.getOrNull() ?: return saveToFiles(context, bitmap, name)
            val ok = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                } != null
            }.getOrDefault(false)
            return if (ok) "Pictures/B Tv Player/$name" else saveToFiles(context, bitmap, name)
        }
        return saveToFiles(context, bitmap, name)
    }

    private fun saveToFiles(context: Context, bitmap: Bitmap, name: String): String? {
        val dir = File(
            context.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: context.filesDir,
            "Screenshots"
        )
        runCatching { dir.mkdirs() }
        val file = File(dir, name)
        return runCatching {
            FileOutputStream(file).use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
            file.absolutePath
        }.getOrNull()
    }
}
