package com.missngoc.mobile.core.util

import com.missngoc.mobile.data.remote.isRetryableStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The web's rules in Kotlin, checked with the web's own examples (text.test.ts, bubbles.test.ts, CropBox.tsx…). */
class UtilRulesTest {
    // text.test.ts
    @Test
    fun foldDropsAccentsCapitalsAndD() {
        assertEquals("nguyen duc anh", fold("Nguyễn Đức Anh"))
        assertEquals("do thi uoc", fold("ĐỖ THỊ ƯỚC"))
    }

    @Test
    fun matchesNameOrCodeWithOrWithoutAccents() {
        assertTrue(matches("duc", "Nguyễn Đức Anh", "HS01"))
        assertTrue(matches("Đức", "Nguyen Duc Anh"))
        assertTrue(matches(" hs01 ", "Nguyễn Đức Anh", "HS01"))
        assertFalse(matches("lan", "Nguyễn Đức Anh", "HS01"))
    }

    @Test
    fun emptyKeywordMatchesEveryRow() {
        assertTrue(matches("  ", "An"))
    }

    // bubbles.test.ts
    @Test
    fun noPaperFillsNoBubble() {
        assertEquals(0, filledBubbles(0, 0, 10))
        assertEquals(0, filledBubbles(0, 30, 10))
    }

    @Test
    fun onePaperShowsOneBubble() = assertEquals(1, filledBubbles(1, 100, 10))

    @Test
    fun oneLeftIsNotFull() = assertEquals(9, filledBubbles(99, 100, 10))

    @Test
    fun allDoneIsFull() = assertEquals(10, filledBubbles(30, 30, 10))

    // schedule.ts
    @Test
    fun scheduleJoinsNeighbourDaysWithHyphen() {
        assertEquals("T3 + T5 (18h00-19h30)", formatSchedule(listOf(2, 4), "18:00", "19:30"))
        assertEquals("T7-CN", formatSchedule(listOf(7, 6)))
        assertEquals("T2-T4 + T6", formatSchedule(listOf(1, 2, 3, 5)))
        assertEquals("", formatSchedule(emptyList()))
    }

    // CropBox.tsx applyDrag
    @Test
    fun movingTheFrameStaysInsideThePhoto() {
        val start = CropRect(0.1f, 0.1f, 0.5f, 0.5f)
        assertEquals(CropRect(0.5f, 0f, 0.5f, 0.5f), applyDrag(CropHandle.Move, start, 0.9f, -0.5f))
    }

    @Test
    fun cornerNeverMakesTheFrameSmallerThanTenPercent() {
        val start = CropRect(0.2f, 0.2f, 0.5f, 0.5f)
        val r = applyDrag(CropHandle.BottomEnd, start, -0.9f, -0.9f)
        assertEquals(MIN_CROP, r.w, 1e-5f)
        assertEquals(MIN_CROP, r.h, 1e-5f)
        assertEquals(0.2f, r.x, 1e-5f)
    }

    @Test
    fun topStartCornerStopsAtTheEdge() {
        val r = applyDrag(CropHandle.TopStart, CropRect(0.2f, 0.2f, 0.5f, 0.5f), -0.5f, -0.5f)
        assertEquals(CropRect(0f, 0f, 0.7f, 0.7f).toString(), r.copy(w = round(r.w), h = round(r.h)).toString())
    }

    private fun round(v: Float) = Math.round(v * 1000) / 1000f

    @Test
    fun almostWholeFrameCountsAsFull() {
        assertTrue(CropRect.FULL.isFull)
        assertTrue(CropRect(0.005f, 0.005f, 0.99f, 0.99f).isFull)
        assertFalse(CropRect(0f, 0f, 0.9f, 1f).isFull)
    }

    // image.ts checkQuality: dark below a mean of 80, blurred below a variance of 40
    @Test
    fun darkFlatPhotoIsDarkAndBlurred() {
        val gray = FloatArray(20 * 20) { 30f }
        assertEquals(listOf(PhotoWarning.Dark, PhotoWarning.Blurred), photoWarnings(gray, 20, 20))
    }

    @Test
    fun brightSharpPhotoHasNoWarning() {
        val gray = FloatArray(20 * 20) { i -> if ((i % 20 + i / 20) % 2 == 0) 250f else 120f }
        assertEquals(emptyList<PhotoWarning>(), photoWarnings(gray, 20, 20))
    }

    @Test
    fun grayUsesTheWebsWeights() {
        assertEquals(255f, grayOf(0xFFFFFFFF.toInt()), 0.5f)
        assertEquals(0f, grayOf(0xFF000000.toInt()), 0.5f)
    }

    // SubmissionsTab.tsx scoreTone, rating
    @Test
    fun scoreToneByShareOfMaximum() {
        assertEquals(ScoreTone.High, scoreTone(8.0, 10.0))
        assertEquals(ScoreTone.Mid, scoreTone(5.0, 10.0))
        assertEquals(ScoreTone.Low, scoreTone(4.9, 10.0))
        assertEquals(ScoreTone.High, scoreTone(80.0, 100.0))
        assertEquals(ScoreTone.Low, scoreTone(5.0, 0.0))
    }

    @Test
    fun ratingOnATenPointScale() {
        assertEquals(Rating.Gioi, rating(8.0, 10.0))
        assertEquals(Rating.Kha, rating(6.5, 10.0))
        assertEquals(Rating.TrungBinh, rating(5.0, 10.0))
        assertEquals(Rating.Yeu, rating(4.99, 10.0))
        assertEquals(Rating.Gioi, rating(16.0, 20.0))
    }

    // api/client.ts isRetryable: no answer, 401, 408, 429, 502, 503, 504
    @Test
    fun retryableStatusesAsTheWeb() {
        listOf(null, 401, 408, 429, 502, 503, 504).forEach { assertTrue("$it", isRetryableStatus(it)) }
        listOf(400, 403, 404, 409, 413, 500).forEach { assertFalse("$it", isRetryableStatus(it)) }
    }
}
