package com.example.core.player

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.example.data.local.TrackEntity
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max
import kotlin.math.min

/**
 * Produces high-resolution (512x512) compressed JPEG artwork bytes for Media3 MediaMetadata so Android 13-16
 * MediaStyle notifications always display lush HD album covers and rich ambient tinting — even for local FLAC
 * tracks that lack embedded album artwork.
 */
object NotificationArtworkLoader {

    private const val TARGET_SIZE_PX = 512
    private val memoryCache = ConcurrentHashMap<String, ByteArray>()

    private val artworkHttpClient: okhttp3.OkHttpClient by lazy {
        okhttp3.OkHttpClient.Builder()
            .connectTimeout(8, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
            .build()
    }

    fun loadArtworkBytes(context: Context, track: TrackEntity): ByteArray? {
        memoryCache[track.id]?.let { return it }

        // 1. Prefer real embedded album artwork extracted from the audio file
        val embeddedPath = track.artworkPath
        if (!embeddedPath.isNullOrBlank()) {
            val file = File(embeddedPath)
            if (file.exists() && file.length() > 0L) {
                val scaledBytes = decodeAndCompressToJpeg(file)
                if (scaledBytes != null && scaledBytes.isNotEmpty()) {
                    memoryCache[track.id] = scaledBytes
                    return scaledBytes
                }
            }
        }

        val cacheDir = File(context.cacheDir, "notif_covers").apply { mkdirs() }
        val safeKey = track.id.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(96)
        val cachedFile = File(cacheDir, "$safeKey.jpg")
        if (cachedFile.exists() && cachedFile.length() > 0L) {
            val cached = runCatching { cachedFile.readBytes() }.getOrNull()
            if (cached != null && cached.isNotEmpty()) {
                memoryCache[track.id] = cached
                return cached
            }
        }

        // 2. For online tracks, download and cache the real HD album cover
        val remoteUrl = track.coverUrl
        if (!remoteUrl.isNullOrBlank() && remoteUrl.startsWith("http")) {
            val downloaded = runCatching {
                val req = okhttp3.Request.Builder().url(remoteUrl).build()
                artworkHttpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val rawBytes = resp.body?.bytes() ?: return@use null
                    val bmp = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size) ?: return@use null
                    val finalBmp = if (bmp.width > TARGET_SIZE_PX || bmp.height > TARGET_SIZE_PX) {
                        val scale = TARGET_SIZE_PX.toFloat() / max(bmp.width, bmp.height).toFloat()
                        Bitmap.createScaledBitmap(
                            bmp,
                            (bmp.width * scale).toInt().coerceAtLeast(1),
                            (bmp.height * scale).toInt().coerceAtLeast(1),
                            true
                        ).also { if (it !== bmp) bmp.recycle() }
                    } else bmp
                    val baos = ByteArrayOutputStream()
                    finalBmp.compress(Bitmap.CompressFormat.JPEG, 88, baos)
                    finalBmp.recycle()
                    baos.toByteArray()
                }
            }.getOrNull()
            if (downloaded != null && downloaded.isNotEmpty()) {
                runCatching { FileOutputStream(cachedFile).use { it.write(downloaded) } }
                memoryCache[track.id] = downloaded
                return downloaded
            }
        }

        // 3. Fallback: render rich album-tinted iridescent vinyl-wave artwork
        val generated = renderVibrantFallbackArtwork(track)
        if (generated != null) {
            runCatching {
                FileOutputStream(cachedFile).use { it.write(generated) }
            }
            memoryCache[track.id] = generated
        }
        return generated
    }

    private fun decodeAndCompressToJpeg(file: File): ByteArray? = runCatching {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, opts)
        val maxDim = max(opts.outWidth, opts.outHeight)
        val sampleSize = if (maxDim > TARGET_SIZE_PX) {
            var s = 1
            while (maxDim / (s * 2) >= TARGET_SIZE_PX) s *= 2
            s
        } else 1

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val raw = BitmapFactory.decodeFile(file.absolutePath, decodeOpts) ?: return null
        val finalBmp = if (raw.width > TARGET_SIZE_PX || raw.height > TARGET_SIZE_PX) {
            val scale = TARGET_SIZE_PX.toFloat() / max(raw.width, raw.height).toFloat()
            val w = (raw.width * scale).toInt().coerceAtLeast(1)
            val h = (raw.height * scale).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(raw, w, h, true).also {
                if (it !== raw) raw.recycle()
            }
        } else {
            raw
        }

        val baos = ByteArrayOutputStream()
        finalBmp.compress(Bitmap.CompressFormat.JPEG, 88, baos)
        finalBmp.recycle()
        baos.toByteArray()
    }.getOrNull()

    private fun renderVibrantFallbackArtwork(track: TrackEntity): ByteArray? = runCatching {
        val size = TARGET_SIZE_PX
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val primary = brightenIfTooDark(track.primaryColor, 0.16f)
        val secondary = brightenIfTooDark(track.secondaryColor, 0.24f)
        val accent = track.accentColor

        // Diagonal velvety album gradient base
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, size.toFloat(), size.toFloat(),
                intArrayOf(primary, secondary, blendColors(secondary, accent, 0.35f)),
                floatArrayOf(0f, 0.56f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), bgPaint)

        // Luminous radial orb glow for rich Android MediaStyle palette extraction
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                size * 0.72f, size * 0.28f, size * 0.62f,
                intArrayOf(withAlpha(accent, 155), withAlpha(accent, 35), Color.TRANSPARENT),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(size * 0.72f, size * 0.28f, size * 0.62f, glowPaint)

        // Translucent frosted acoustic vinyl ring
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = Color.argb(56, 255, 255, 255)
        }
        canvas.drawCircle(size * 0.5f, size * 0.5f, size * 0.36f, ringPaint)
        ringPaint.color = Color.argb(32, 255, 255, 255)
        canvas.drawCircle(size * 0.5f, size * 0.5f, size * 0.43f, ringPaint)

        // Crisp 5-bar acoustic soundwave emblem in center
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(235, 255, 255, 255)
        }
        val heights = floatArrayOf(0.13f, 0.25f, 0.36f, 0.22f, 0.14f)
        val barWidth = size * 0.044f
        val barGap = size * 0.036f
        val totalW = heights.size * barWidth + (heights.size - 1) * barGap
        val startX = (size - totalW) / 2f
        val centerY = size * 0.5f
        heights.forEachIndexed { idx, frac ->
            val halfH = (size * frac) / 2f
            val left = startX + idx * (barWidth + barGap)
            val rect = RectF(left, centerY - halfH, left + barWidth, centerY + halfH)
            canvas.drawRoundRect(rect, barWidth / 2f, barWidth / 2f, barPaint)
        }

        // Subtle luminous bubble accents
        val bubblePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(120, 255, 255, 255)
        }
        canvas.drawCircle(size * 0.24f, size * 0.26f, size * 0.022f, bubblePaint)
        bubblePaint.color = Color.argb(80, 255, 255, 255)
        canvas.drawCircle(size * 0.78f, size * 0.72f, size * 0.032f, bubblePaint)

        val baos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 90, baos)
        bitmap.recycle()
        baos.toByteArray()
    }.getOrNull()

    private fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))

    private fun blendColors(c1: Int, c2: Int, ratio: Float): Int {
        val inv = 1f - ratio
        val r = (Color.red(c1) * inv + Color.red(c2) * ratio).toInt().coerceIn(0, 255)
        val g = (Color.green(c1) * inv + Color.green(c2) * ratio).toInt().coerceIn(0, 255)
        val b = (Color.blue(c1) * inv + Color.blue(c2) * ratio).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }

    private fun brightenIfTooDark(color: Int, boost: Float): Int {
        val r = min(255, (Color.red(color) + 255 * boost).toInt())
        val g = min(255, (Color.green(color) + 255 * boost).toInt())
        val b = min(255, (Color.blue(color) + 255 * boost).toInt())
        return Color.rgb(r, g, b)
    }
}
