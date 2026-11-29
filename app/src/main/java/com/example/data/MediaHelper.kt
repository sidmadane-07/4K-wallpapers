package com.example.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import android.util.LruCache
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

data class CompressedMediaResult(
    val dataUri: String,
    val aspectRatio: Double
)

object MediaHelper {
    private val bitmapCache = LruCache<String, Bitmap>(24)

    fun resolveDrawableResId(mediaRef: String): Int? = when (mediaRef) {
        "drawable:img_pin_architecture" -> R.drawable.img_pin_architecture
        "drawable:img_pin_fashion" -> R.drawable.img_pin_fashion
        "drawable:img_pin_interior" -> R.drawable.img_pin_interior
        "drawable:img_pin_botanical" -> R.drawable.img_pin_botanical
        else -> null
    }

    fun decodeDataUriBitmap(dataUri: String): Bitmap? {
        if (!dataUri.startsWith("data:image/")) return null
        val key = dataUri.hashCode().toString()
        bitmapCache.get(key)?.let { return it }
        return try {
            val comma = dataUri.indexOf(',')
            if (comma <= 0) return null
            val bytes = Base64.decode(dataUri.substring(comma + 1), Base64.DEFAULT)
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            if (bmp != null) bitmapCache.put(key, bmp)
            bmp
        } catch (_: Exception) {
            null
        }
    }

    suspend fun compressImageUriToDataUri(
        context: Context,
        uri: Uri,
        maxDimension: Int = 720,
        quality: Int = 72
    ): Result<CompressedMediaResult> = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }
            val srcW = max(1, boundsOpts.outWidth)
            val srcH = max(1, boundsOpts.outHeight)
            var sampleSize = 1
            while ((srcW / sampleSize) > maxDimension * 2 || (srcH / sampleSize) > maxDimension * 2) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: return@withContext Result.failure(IllegalArgumentException("Unable to read selected image"))

            val scale = maxDimension.toFloat() / max(decoded.width, decoded.height).toFloat()
            val scaled = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    decoded,
                    max(1, (decoded.width * scale).roundToInt()),
                    max(1, (decoded.height * scale).roundToInt()),
                    true
                )
            } else {
                decoded
            }

            val ratio = (scaled.width.toDouble() / max(1, scaled.height).toDouble()).coerceIn(0.55, 1.8)
            var q = quality
            var encodedBytes: ByteArray
            do {
                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, q, out)
                encodedBytes = out.toByteArray()
                q -= 10
            } while (encodedBytes.size > 160_000 && q >= 35)

            if (scaled !== decoded) decoded.recycle()
            val b64 = Base64.encodeToString(encodedBytes, Base64.NO_WRAP)
            Result.success(CompressedMediaResult("data:image/jpeg;base64,$b64", ratio))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun extractVideoThumbnailDataUri(
        context: Context,
        videoUri: Uri
    ): Result<CompressedMediaResult> = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, videoUri)
            val frame = retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.frameAtTime
                ?: return@withContext Result.failure(IllegalArgumentException("Could not extract video frame"))
            val scale = 640f / max(frame.width, frame.height).toFloat()
            val scaled = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    frame,
                    max(1, (frame.width * scale).roundToInt()),
                    max(1, (frame.height * scale).roundToInt()),
                    true
                )
            } else {
                frame
            }
            val ratio = (scaled.width.toDouble() / max(1, scaled.height).toDouble()).coerceIn(0.55, 1.8)
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 70, out)
            if (scaled !== frame) frame.recycle()
            val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            Result.success(CompressedMediaResult("data:image/jpeg;base64,$b64", ratio))
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    suspend fun savePinImageToGallery(
        context: Context,
        pin: PinPost
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val bitmap: Bitmap = when {
                pin.mediaRef.startsWith("data:image/") -> {
                    decodeDataUriBitmap(pin.mediaRef)
                        ?: return@withContext Result.failure(IllegalStateException("Image data unreadable"))
                }
                resolveDrawableResId(pin.mediaRef) != null -> {
                    val resId = resolveDrawableResId(pin.mediaRef)!!
                    BitmapFactory.decodeResource(context.resources, resId)
                        ?: return@withContext Result.failure(IllegalStateException("Asset unreadable"))
                }
                else -> renderEditorialArtBitmap(pin)
            }

            val safeTitle = pin.title.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(32).ifBlank { "pin" }
            val filename = "Pinspiration_${safeTitle}_${System.currentTimeMillis()}.jpg"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Pinspiration")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext Result.failure(IllegalStateException("Could not create MediaStore entry"))

            resolver.openOutputStream(uri)?.use { stream ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 92, stream)
            } ?: return@withContext Result.failure(IllegalStateException("Could not write image file"))

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            Result.success("Saved to Pictures/Pinspiration/$filename")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun renderEditorialArtBitmap(pin: PinPost): Bitmap {
        val w = 900
        val h = 1200
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val colors = when (pin.mediaRef) {
            "art:wallpaper_eclipse" -> intArrayOf(Color.parseColor("#0D0D10"), Color.parseColor("#990018"))
            "art:ai_ribbon" -> intArrayOf(Color.parseColor("#18181B"), Color.parseColor("#E60023"))
            "art:tech_grid" -> intArrayOf(Color.parseColor("#111318"), Color.parseColor("#2A2E39"))
            "art:brand_playbook" -> intArrayOf(Color.parseColor("#F5F0EB"), Color.parseColor("#E6D5C8"))
            else -> intArrayOf(Color.parseColor("#111111"), Color.parseColor("#2D0A10"))
        }
        bgPaint.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), colors[0], colors[1], Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (pin.mediaRef == "art:brand_playbook") Color.parseColor("#111111") else Color.WHITE
            textSize = 64f
            isFakeBoldText = true
        }
        canvas.drawText(pin.title.take(24), 72f, h / 2f, textPaint)
        return bmp
    }

    fun shareText(context: Context, subject: String, body: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        context.startActivity(Intent.createChooser(intent, "Share via Pinspiration"))
    }
}
