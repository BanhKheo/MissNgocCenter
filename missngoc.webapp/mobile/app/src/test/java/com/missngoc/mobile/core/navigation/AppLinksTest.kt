package com.missngoc.mobile.core.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppLinksTest {
    @Test
    fun parsesTheTwoNotificationLinks() {
        assertEquals(AppLink.Exam("e1"), parseAppLink("missngoc://app/exams/e1"))
        assertEquals(AppLink.Capture("e1"), parseAppLink("missngoc://app/capture?examId=e1"))
    }

    @Test
    fun ignoresAnythingElse() {
        assertNull(parseAppLink(null))
        assertNull(parseAppLink("https://example.com/exams/e1"))
        assertNull(parseAppLink("missngoc://app/exams/"))
        assertNull(parseAppLink("missngoc://app/exams/e1/edit"))
        assertNull(parseAppLink("missngoc://app/capture"))
        assertNull(parseAppLink("missngoc://app/admin"))
    }

    @Test
    fun captureRequestCarriesTheStudentOnce() {
        val links = AppLinks()
        links.requestCapture("e1", "s1")
        assertEquals("e1", links.captureExam.value)
        assertEquals("s1", links.takeCaptureStudent())
        assertNull(links.takeCaptureStudent())
        links.captureHandled()
        assertNull(links.captureExam.value)
    }
}
