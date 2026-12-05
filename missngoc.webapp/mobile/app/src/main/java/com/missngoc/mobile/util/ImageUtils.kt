package com.missngoc.mobile.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.missngoc.mobile.core.util.CropRect
import com.missngoc.mobile.core.util.PhotoWarning
import com.missngoc.mobile.core.util.QUALITY_SAMPLE_WIDTH
import com.missngoc.mobile.core.util.grayOf
import com.missngoc.mobile.core.util.photoWarnings
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Photos are prepared as on the web (utils/image.ts), so both apps give the AI the same input: upright (EXIF
 * rotation applied), about 2,400 px on the long side, JPEG starting at quality 0.85 and lowered until about 0.6 MB.
 */
object ImageUtils {
    /** Long side after resizing: enough for the AI to read small handwriting, and far below the 15 MB limit. */
    const val MAX_SIDE = 2400

    /** The web's `maxSizeMB: 0.6`. */
    const val MAX_BYTES = 600 * 1024

    const val QUALITY = 85

    /** Quality of a cropped photo, as the web's `cropImage`. */
    const val CROP_QUALITY = 90

    /** The lowest quality tried before giving up on the size target: the photo must stay readable. */
    private const val MIN_QUALITY = 50

    class Prepared(val bytes: ByteArray, val warnings: List<PhotoWarning>)

    /** Reads [uri], makes it upright and small enough, and checks it for darkness and blur. CPU work. */
    fun prepare(context: Context, uri: Uri): Prepared {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Không đọc được ảnh" }

        val options = BitmapFactory.Options().apply { inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, MAX_SIDE) }
        val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: throw IllegalArgumentException("Không đọc được ảnh")
        // Re-encoding drops EXIF, so apply the camera's rotation to the pixels first
        val rotation = runCatching { resolver.openInputStream(uri)?.use { ExifInterface(it).rotationDegrees } }.getOrNull() ?: 0

        val scaled = scaleDown(decoded, MAX_SIDE)
        val upright = if (rotation == 0) scaled else {
            val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
            Bitmap.createBitmap(scaled, 0, 0, scaled.width, scaled.height, matrix, true)
        }
        val bytes = compress(upright)
        val warnings = runCatching { warningsOf(upright) }.getOrDefault(emptyList())
        return Prepared(bytes, warnings)
    }

    /** Only the answer sheet is sent: a smaller photo the AI reads better. A frame of almost the whole photo keeps it as it is. */
    fun crop(source: File, rect: CropRect): ByteArray {
        if (rect.isFull) return source.readBytes()
        val bitmap = BitmapFactory.decodeFile(source.path) ?: throw IllegalArgumentException("Không đọc được ảnh")
        val (x, y, w, h) = cropPixels(rect, bitmap.width, bitmap.height)
        val cropped = Bitmap.createBitmap(bitmap, x, y, w, h)
        return ByteArrayOutputStream().use { out ->
            cropped.compress(Bitmap.CompressFormat.JPEG, CROP_QUALITY, out)
            out.toByteArray()
        }
    }

    /** The frame in pixels, rounded as the web does, never empty and never outside the photo. */
    fun cropPixels(rect: CropRect, width: Int, height: Int): List<Int> {
        val x = (rect.x * width).roundToInt().coerceIn(0, width - 1)
        val y = (rect.y * height).roundToInt().coerceIn(0, height - 1)
        val w = max(1, (rect.w * width).roundToInt()).coerceAtMost(width - x)
        val h = max(1, (rect.h * height).roundToInt()).coerceAtMost(height - y)
        return listOf(x, y, w, h)
    }

    /** Qualities tried in order: 85, 80, … 50. */
    fun qualitySteps(): List<Int> = (QUALITY downTo MIN_QUALITY step 5).toList()

    private fun compress(bitmap: Bitmap): ByteArray {
        var best = ByteArray(0)
        for (quality in qualitySteps()) {
            best = ByteArrayOutputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
                out.toByteArray()
            }
            if (best.size <= MAX_BYTES) break
        }
        return best
    }

    private fun warningsOf(bitmap: Bitmap): List<PhotoWarning> {
        val width = QUALITY_SAMPLE_WIDTH
        val height = max(1, (bitmap.height.toFloat() / bitmap.width * width).roundToInt())
        val small = Bitmap.createScaledBitmap(bitmap, width, height, true)
        val pixels = IntArray(width * height)
        small.getPixels(pixels, 0, width, 0, 0, width, height)
        val gray = FloatArray(pixels.size) { grayOf(pixels[it]) }
        return photoWarnings(gray, width, height)
    }

    /** For the old XML screens. */
    fun resizeAndCompress(context: Context, uri: Uri): ByteArray = prepare(context, uri).bytes

    /** Largest power of two that keeps the decoded image's long side at least [maxSide]. */
    fun sampleSize(width: Int, height: Int, maxSide: Int): Int {
        var sample = 1
        while (max(width, height) / (sample * 2) >= maxSide) sample *= 2
        return sample
    }

    private fun scaleDown(bitmap: Bitmap, maxSide: Int): Bitmap {
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= maxSide) return bitmap
        val ratio = maxSide.toFloat() / longest
        return Bitmap.createScaledBitmap(bitmap, (bitmap.width * ratio).roundToInt(), (bitmap.height * ratio).roundToInt(), true)
    }
}
