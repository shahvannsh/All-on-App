package com.allonapp.planner

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max

data class WallState(val has: Boolean = false, val version: Int = 0, val dim: Float = 0.55f)

/** A picture the user chooses as the app background. Stored only on this phone (it is not part of backups). */
object WallpaperStore {
    private val state = MutableStateFlow(WallState())
    private var loaded = false

    private fun file(c: Context) = File(c.applicationContext.filesDir, "wallpaper.jpg")
    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("autopilot_prefs", Context.MODE_PRIVATE)

    fun flow(c: Context): StateFlow<WallState> {
        if (!loaded) {
            loaded = true
            state.value = WallState(file(c).exists(), 1, prefs(c).getFloat("pf_wall_dim", 0.55f))
        }
        return state
    }

    fun setDim(c: Context, dim: Float) {
        prefs(c).edit().putFloat("pf_wall_dim", dim).apply()
        state.value = state.value.copy(dim = dim)
    }

    fun clear(c: Context) {
        file(c).delete()
        state.value = state.value.copy(has = false, version = state.value.version + 1)
    }

    /** Copies the picked image into the app (scaled down, rotated upright). Returns false if it could not be read. */
    suspend fun import(c: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val resolver = c.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext false
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / sample > 1800) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            var bmp = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return@withContext false
            val orientation = runCatching {
                resolver.openInputStream(uri)?.use {
                    android.media.ExifInterface(it).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, android.media.ExifInterface.ORIENTATION_NORMAL)
                }
            }.getOrNull() ?: android.media.ExifInterface.ORIENTATION_NORMAL
            val degrees = when (orientation) {
                android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
            if (degrees != 0f) bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(degrees) }, true)
            file(c).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            state.value = state.value.copy(has = true, version = state.value.version + 1)
            true
        } catch (e: Exception) {
            false
        }
    }

    fun load(c: Context): ImageBitmap? = runCatching {
        val f = file(c)
        if (f.exists()) BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() else null
    }.getOrNull()
}

/** The chosen picture, covered by a dimming layer in the theme's background colour so text stays readable. */
@Composable
fun WallpaperBackground(wall: WallState, ground: Color) {
    val context = LocalContext.current
    val bmp by produceState<ImageBitmap?>(null, wall.version) {
        value = withContext(Dispatchers.IO) { WallpaperStore.load(context) }
    }
    Box(Modifier.fillMaxSize().background(ground)) {
        bmp?.let { Image(it, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        Box(Modifier.fillMaxSize().background(ground.copy(alpha = wall.dim)))
    }
}
