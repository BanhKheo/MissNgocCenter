package com.missngoc.mobile.feature.classes

import androidx.compose.ui.graphics.Color
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.components.fiveMinutes
import com.missngoc.mobile.core.designsystem.theme.serverColor
import com.missngoc.mobile.core.util.UiText
import com.missngoc.mobile.core.util.dateOfEpochDay
import com.missngoc.mobile.core.util.dateOfUtcMillis
import com.missngoc.mobile.core.util.epochDay
import com.missngoc.mobile.core.util.utcMillisOf
import com.missngoc.mobile.core.util.weekdayLabel
import com.missngoc.mobile.core.util.weekdayOf
import com.missngoc.mobile.data.remote.GenerateResult
import com.missngoc.mobile.data.remote.GradebookTemplateDto
import com.missngoc.mobile.data.repository.AttendanceItem
import com.missngoc.mobile.testing.TEMPLATE
import com.missngoc.mobile.testing.classDto
import com.missngoc.mobile.testing.session
import com.missngoc.mobile.testing.sessionStudent
import com.missngoc.mobile.testing.student
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Rules of Lớp and Buổi học, with the examples in the web's ClassScheduleTab.tsx, ClassStudentsTab.tsx and SessionPage.tsx. */
class ClassroomRulesTest {
    // ───── Dates ─────

    @Test
    fun epochDaysMatchTheCalendar() {
        assertEquals(0L, epochDay("1970-01-01"))
        assertEquals(-1L, epochDay("1969-12-31"))
        assertEquals(19782L, epochDay("2024-02-29"))
        assertEquals(20781L, epochDay("2026-11-24T00:00:00.000Z"))
        for (day in listOf(-1L, 0L, 11017L, 19782L, 20781L)) assertEquals(day, epochDay(dateOfEpochDay(day)))
    }

    @Test
    fun weekdaysAreMondayOneToSundaySeven() {
        assertEquals(4, weekdayOf("1970-01-01"))
        assertEquals(2, weekdayOf("2026-11-24"))
        assertEquals(7, weekdayOf("2026-11-29"))
        assertEquals("T3", weekdayLabel("2026-11-24"))
        assertEquals("CN", weekdayLabel("2026-11-29"))
    }

    @Test
    fun pickerMillisAreUtcMidnight() {
        assertEquals("2026-11-24", dateOfUtcMillis(utcMillisOf("2026-11-24")))
        assertEquals("2026-11-24", dateOfUtcMillis(utcMillisOf("2026-11-24") + 23 * 3_600_000L))
    }

    @Test
    fun pickedTimesRoundDownToFiveMinutes() {
        assertEquals("18:00", fiveMinutes(18, 0))
        assertEquals("18:05", fiveMinutes(18, 7))
        assertEquals("07:55", fiveMinutes(7, 59))
    }

    @Test
    fun templateColorsAreHashRgb() {
        assertEquals(Color(0xFFD9F7BE), serverColor("#D9F7BE"))
        assertEquals(Color(0xFFA8071A), serverColor("#a8071a"))
        assertNull(serverColor(null))
        assertNull(serverColor("red"))
        assertNull(serverColor("#FFF"))
    }

    // ───── Lịch học ─────

    @Test
    fun scheduleIsDirtyOnlyWhenItDiffers() {
        val cls = classDto("c1").copy(scheduleDays = listOf(2, 4), scheduleStart = "18:00", scheduleEnd = "19:30")
        assertFalse(scheduleDirty(listOf(4, 2), "18:00", "19:30", cls))
        assertTrue(scheduleDirty(listOf(2), "18:00", "19:30", cls))
        assertTrue(scheduleDirty(listOf(2, 4), "18:00", "20:00", cls))
    }

    @Test
    fun recentOrderMixesLastAndNextSessions() {
        // "sắp theo số ngày cách hôm nay (buổi vừa học và buổi sắp tới xen kẽ), không dồn hết buổi tương lai lên đầu"
        val list = listOf(
            session("a", "2026-11-10", 1),
            session("b", "2026-11-17", 2),
            session("c", "2026-11-24", 3),
            session("d", "2026-11-26", 4),
            session("e", "2026-12-01", 5),
        )
        assertEquals(listOf("c", "d", "b", "e", "a"), sessionsInOrder(list, SessionOrder.Recent, "2026-11-23").map { it.id })
        // Same distance: the earlier one first
        assertEquals(listOf("c", "d", "e", "b", "a"), sessionsInOrder(list, SessionOrder.Recent, "2026-11-25").map { it.id })
        assertEquals(listOf("a", "b", "c", "d", "e"), sessionsInOrder(list.reversed(), SessionOrder.Number, "2026-11-23").map { it.id })
    }

    @Test
    fun nextSessionAndCountsUseToday() {
        val list = listOf(session("a", "2026-11-17", 1, attendance = 12), session("b", "2026-11-24", 2), session("c", "2026-11-26", 3))
        assertEquals("b", nextSessionId(list, "2026-11-24"))
        assertEquals("c", nextSessionId(list, "2026-11-25"))
        assertNull(nextSessionId(list, "2026-11-27"))
        assertTrue(isPlanned(list[2], "2026-11-24"))
        assertFalse(isPlanned(list[1], "2026-11-24"))
        assertEquals(2, heldCount(list, "2026-11-24"))
        assertEquals(1, recordedCount(list))
    }

    @Test
    fun generateMessagesAreTheWebs() {
        assertEquals(UiText.Res(R.string.sessions_none_to_create), generateMessage(GenerateResult(0, 0)))
        assertEquals(UiText.Res(R.string.sessions_created, listOf(3)), generateMessage(GenerateResult(3, 0)))
        assertEquals(UiText.Res(R.string.sessions_created_removed, listOf(3, 1)), generateMessage(GenerateResult(3, 1)))
        assertEquals(UiText.Res(R.string.sessions_created_removed, listOf(0, 2)), generateMessage(GenerateResult(0, 2)))
    }

    // ───── Học sinh ─────

    @Test
    fun leftStudentsShowOnlyWhenAsked() {
        val list = listOf(student("s1", "Nguyễn Văn An"), student("s2", "Trần Thị Bình"), student("s3", "Lê Minh Châu", left = true))
        assertEquals(listOf("s1", "s2"), visibleStudents(list, showLeft = false, keyword = "").map { it.id })
        assertEquals(listOf("s1", "s2", "s3"), visibleStudents(list, showLeft = true, keyword = "").map { it.id })
        // The search ignores accents and matches the code
        assertEquals(listOf("s2"), visibleStudents(list, false, "binh").map { it.id })
        assertEquals(listOf("s3"), visibleStudents(list, true, "S3").map { it.id })
        assertEquals(1, leftCount(list))
    }

    @Test
    fun parentPhoneIsTenDigitsFromZero() {
        assertTrue(validParentPhone(""))
        assertTrue(validParentPhone("0912345678"))
        assertFalse(validParentPhone("912345678"))
        assertFalse(validParentPhone("1912345678"))
        assertFalse(validParentPhone("09123456789"))
    }

    @Test
    fun codesAreCappedAndClassCodeIsCapitals() {
        assertEquals("IE22", classCodeInput("ie22"))
        assertEquals(30, classCodeInput("a".repeat(40)).length)
        assertEquals("hs01", studentCodeInput("hs01"))
    }

    // ───── Buổi học ─────

    private val students = listOf(
        sessionStudent("s1", "Nguyễn Văn An", status = "P", homework = "D"),
        sessionStudent("s2", "Trần Thị Bình", status = "A"),
        sessionStudent("s3", "Lê Minh Châu"),
    )

    @Test
    fun anEditKeyOverridesTheSavedCodeEvenWhenNull() {
        assertEquals("P", codeOf("P", emptyMap(), "s1"))
        assertEquals("L", codeOf("P", mapOf("s1" to "L"), "s1"))
        assertNull(codeOf("P", mapOf("s1" to null), "s1"))
    }

    @Test
    fun countsUseEditsButNotTheRestBox() {
        assertEquals(AttendanceCounts(3, 1, 1, 1), attendanceCounts(students, emptyMap(), TEMPLATE))
        // L counts as present; clearing s2 makes it Chưa ghi nhận
        assertEquals(AttendanceCounts(3, 2, 0, 1), attendanceCounts(students, mapOf("s3" to "L", "s2" to null), TEMPLATE))
    }

    @Test
    fun restBoxesUseTheFirstCodes() {
        assertEquals("P", presentCode(TEMPLATE))
        assertEquals("D", doneCode(TEMPLATE))
        assertNull(presentCode(GradebookTemplateDto()))
        assertNull(doneCode(GradebookTemplateDto()))
    }

    @Test
    fun changesHoldOnlyStudentsThatDiffer() {
        assertEquals(emptyList<AttendanceItem>(), attendanceChanges(students, emptyMap(), emptyMap(), false, false, TEMPLATE))
        // A tap back to the saved code is no change
        assertEquals(emptyList<AttendanceItem>(), attendanceChanges(students, mapOf("s1" to "P"), emptyMap(), false, false, TEMPLATE))
        // Clearing sends null; the other code is kept as saved
        assertEquals(listOf(AttendanceItem("s1", null, "D")), attendanceChanges(students, mapOf("s1" to null), emptyMap(), false, false, TEMPLATE))
    }

    @Test
    fun restBoxesFillOnlyEmptyCodes() {
        val changes = attendanceChanges(students, emptyMap(), emptyMap(), restPresent = true, restHomework = true, template = TEMPLATE)
        assertEquals(
            listOf(AttendanceItem("s2", "A", "D"), AttendanceItem("s3", "P", "D")),
            changes,
        )
        // A cleared code is empty, so the box fills it again: back to the saved P, no change for s1
        assertEquals(
            listOf(AttendanceItem("s3", "P", null)),
            attendanceChanges(students, mapOf("s1" to null), emptyMap(), restPresent = true, restHomework = false, template = TEMPLATE),
        )
    }

    @Test
    fun tappingTheSelectedCodeClearsIt() {
        assertEquals("P", tapCode(null, "P"))
        assertEquals("A", tapCode("P", "A"))
        assertNull(tapCode("P", "P"))
    }

    @Test
    fun editedMeansAKeyOfItsOwn() {
        assertTrue(isEdited("s1", mapOf("s1" to null), emptyMap()))
        assertTrue(isEdited("s1", emptyMap(), mapOf("s1" to "N")))
        assertFalse(isEdited("s2", mapOf("s1" to "P"), emptyMap()))
    }

    @Test
    fun sessionSearchMatchesNameOrCode() {
        assertEquals(listOf("s3"), shownStudents(students, "chau").map { it.studentId })
        assertEquals(listOf("s2"), shownStudents(students, "s2").map { it.studentId })
        assertEquals(3, shownStudents(students, " ").size)
    }
}
