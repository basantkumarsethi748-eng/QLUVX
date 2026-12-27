package com.example.qluvx.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.concurrent.ConcurrentHashMap

/**
 * Zero-permission Photo Picker JPEG compression & in-memory decoded Bitmap cache.
 * Keeps Base64 strings well below Firestore's 180 KB rule bound.
 */
object ImageBase64Util {
    private const val MAX_DIM_PX = 520
    private const val MAX_BASE64_LEN = 150_000
    private val cache = ConcurrentHashMap<String, Bitmap>()

    suspend fun uriToBase64(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }
            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return@withContext null

            var sample = 1
            while ((boundsOpts.outWidth / sample) > MAX_DIM_PX * 2 ||
                (boundsOpts.outHeight / sample) > MAX_DIM_PX * 2
            ) {
                sample *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            val raw = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: return@withContext null

            val scale = minOf(
                1f,
                MAX_DIM_PX.toFloat() / maxOf(raw.width, raw.height).toFloat()
            )
            val scaled = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    raw,
                    (raw.width * scale).toInt().coerceAtLeast(1),
                    (raw.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else raw

            var quality = 78
            var encoded = ""
            val stream = ByteArrayOutputStream()
            while (quality >= 35) {
                stream.reset()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, stream)
                encoded = Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
                if (encoded.length <= MAX_BASE64_LEN) break
                quality -= 10
            }
            if (scaled !== raw) raw.recycle()
            if (encoded.length > MAX_BASE64_LEN) null else encoded
        } catch (_: Exception) {
            null
        }
    }

    fun decode(base64: String): Bitmap? {
        if (base64.isBlank()) return null
        val key = base64.hashCode().toString() + ":" + base64.length
        cache[key]?.let { if (!it.isRecycled) return it }
        return try {
            val cleaned = base64.substringAfter("base64,", base64)
            val bytes = Base64.decode(cleaned, Base64.DEFAULT)
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            if (cache.size > 80) cache.clear()
            cache[key] = bmp
            bmp
        } catch (_: Exception) {
            null
        }
    }
}
