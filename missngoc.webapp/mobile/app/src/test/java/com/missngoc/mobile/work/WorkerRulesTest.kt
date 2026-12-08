package com.missngoc.mobile.work

import com.missngoc.mobile.work.UploadWorker.Companion.Failure
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The decisions UploadWorker and GradingWatchWorker take on errors; the same rules as the web's photoQueue.ts. */
class WorkerRulesTest {

    @Test
    fun uploadWaitsForLoginOn401() {
        assertEquals(Failure.SignedOut, UploadWorker.failureFor(401, "Phiên đăng nhập hết hạn"))
    }

    @Test
    fun uploadRetriesOnBusyOrGatewayCodes() {
        listOf(408, 429, 502, 503, 504).forEach { code ->
            assertEquals("HTTP $code", Failure.TryLater, UploadWorker.failureFor(code, ""))
        }
    }

    @Test
    fun uploadTreatsAlreadyUploadedAsDone() {
        val message = "Ảnh này đã tải lên cho học sinh này"
        assertEquals(Failure.AlreadyThere, UploadWorker.failureFor(409, message))
    }

    @Test
    fun uploadRefusesOtherErrors() {
        listOf(400, 403, 404, 409, 413, 500).forEach { code ->
            assertEquals("HTTP $code", Failure.Refused, UploadWorker.failureFor(code, "Bài kiểm tra đã lưu trữ"))
        }
    }

    @Test
    fun gradingWatchStopsOnClientErrors() {
        listOf(400, 401, 403, 404, 499).forEach { assertTrue("HTTP $it", GradingWatchWorker.stopsWatching(it)) }
    }

    @Test
    fun gradingWatchRetriesOnNetworkOrServerErrors() {
        listOf(null, 500, 502, 503).forEach { assertFalse("HTTP $it", GradingWatchWorker.stopsWatching(it)) }
    }

    @Test
    fun gradingWatchHasOneUniqueNamePerExam() {
        assertEquals("grading-watch-e1", GradingWatchWorker.nameFor("e1"))
    }
}
