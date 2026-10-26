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
}
