package com.missngoc.mobile.core.util

/** Crop frame as fractions of the photo (0–1) from the top-left corner (web: image.ts `CropRect`). */
data class CropRect(val x: Float, val y: Float, val w: Float, val h: Float) {
    /** The frame covers almost the whole photo: keep it as it is, without encoding it again. */
    val isFull: Boolean get() = w > 0.98f && h > 0.98f

    companion object {
        val FULL = CropRect(0f, 0f, 1f, 1f)
    }
}

/** What a drag moves: the whole frame or one corner. */
enum class CropHandle { Move, TopStart, TopEnd, BottomStart, BottomEnd }

/** The frame is never smaller than 10 % of the photo. */
const val MIN_CROP = 0.1f

/**
 * The frame after dragging [handle] by [dx], [dy] (fractions of the photo), from [start]. Never outside the photo,
 * never below 10 % (web: CropBox.tsx `applyDrag`).
 */
fun applyDrag(handle: CropHandle, start: CropRect, dx: Float, dy: Float): CropRect {
    if (handle == CropHandle.Move) {
        return start.copy(
            x = (start.x + dx).coerceIn(0f, 1f - start.w),
            y = (start.y + dy).coerceIn(0f, 1f - start.h),
        )
    }
    var left = start.x
    var top = start.y
    var right = start.x + start.w
    var bottom = start.y + start.h
    val west = handle == CropHandle.TopStart || handle == CropHandle.BottomStart
    val north = handle == CropHandle.TopStart || handle == CropHandle.TopEnd
    if (west) left = (left + dx).coerceIn(0f, right - MIN_CROP) else right = (right + dx).coerceIn(left + MIN_CROP, 1f)
    if (north) top = (top + dy).coerceIn(0f, bottom - MIN_CROP) else bottom = (bottom + dy).coerceIn(top + MIN_CROP, 1f)
    return CropRect(left, top, right - left, bottom - top)
}
