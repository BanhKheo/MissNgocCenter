package com.missngoc.mobile.core.util

/** Warnings about a photo; they never block it (web: image.ts `checkQuality`). */
enum class PhotoWarning { Dark, Blurred }

/** Width the photo is scaled to before measuring, as on the web. */
const val QUALITY_SAMPLE_WIDTH = 400

/**
 * Average brightness and sharpness (variance of the Laplacian) of a grayscale image of [width] × [height]:
 * dark below 80, maybe blurred below 40. [gray] holds 0–255 values, row by row.
 */
fun photoWarnings(gray: FloatArray, width: Int, height: Int): List<PhotoWarning> {
    if (width < 3 || height < 3 || gray.size < width * height) return emptyList()
    val mean = gray.take(width * height).average()

    var lapSum = 0.0
    var lapSq = 0.0
    var n = 0
    for (y in 1 until height - 1) {
        for (x in 1 until width - 1) {
            val i = y * width + x
            val lap = (gray[i - width] + gray[i + width] + gray[i - 1] + gray[i + 1] - 4 * gray[i]).toDouble()
            lapSum += lap
            lapSq += lap * lap
            n++
        }
    }
    val variance = lapSq / n - (lapSum / n) * (lapSum / n)

    return buildList {
        if (mean < 80) add(PhotoWarning.Dark)
        if (variance < 40) add(PhotoWarning.Blurred)
    }
}

/** The web's weights: 0.299 R + 0.587 G + 0.114 B. */
fun grayOf(argb: Int): Float {
    val r = (argb shr 16) and 0xFF
    val g = (argb shr 8) and 0xFF
    val b = argb and 0xFF
    return (0.299 * r + 0.587 * g + 0.114 * b).toFloat()
}
