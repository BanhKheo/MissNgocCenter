package com.missngoc.mobile.util

import org.junit.Assert.assertEquals
import org.junit.Test

class ImageUtilsTest {
    @Test
    fun smallPhotoIsDecodedFullSize() {
        assertEquals(1, ImageUtils.sampleSize(1600, 1200, 2000))
    }

    @Test
    fun phoneCameraPhotoIsHalved() {
        assertEquals(2, ImageUtils.sampleSize(4000, 3000, 2000))
    }

    @Test
    fun hugePhotoKeepsLongSideAboveTarget() {
        assertEquals(4, ImageUtils.sampleSize(9000, 6000, 2000))
    }

    @Test
    fun formatsDateAndScore() {
        assertEquals("16/10/2026", formatDate("2026-10-16T00:00:00.000Z"))
        assertEquals("8.5", formatScore(8.5))
        assertEquals("10", formatScore(10.0))
    }

    @Test
    fun qualityStepsGoFrom85To50ByFive() {
        assertEquals(listOf(85, 80, 75, 70, 65, 60, 55, 50), ImageUtils.qualitySteps())
    }

    @Test
    fun cropInPixelsStaysInsideThePhoto() {
        assertEquals(listOf(0, 0, 400, 300), ImageUtils.cropPixels(com.missngoc.mobile.core.util.CropRect.FULL, 400, 300))
        assertEquals(listOf(40, 30, 200, 150), ImageUtils.cropPixels(com.missngoc.mobile.core.util.CropRect(0.1f, 0.1f, 0.5f, 0.5f), 400, 300))
    }
}
