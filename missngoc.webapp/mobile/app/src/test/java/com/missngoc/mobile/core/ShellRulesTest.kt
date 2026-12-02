package com.missngoc.mobile.core

import com.missngoc.mobile.core.designsystem.components.LoginArtSheet
import com.missngoc.mobile.core.util.initialsOf
import com.missngoc.mobile.work.UploadWorker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Small rules ported from the web: avatar initials, the Login bulb's timing, the upload resend rule. */
class ShellRulesTest {
    @Test
    fun initialsAreFirstLettersOfFamilyAndGivenName() {
        assertEquals("NK", initialsOf("Nguyễn Tấn Khánh")) // the web's own example
        assertEquals("NL", initialsOf("  Nguyễn   Thị Lan ")) // extra spaces
        assertEquals("ĐA", initialsOf("đặng an")) // uppercased, đ included
        assertEquals("L", initialsOf("Lan"))
        assertEquals("?", initialsOf(""))
    }

    @Test
    fun loginBulbMatchesTheWebSheet() {
        assertEquals(16, LoginArtSheet.LEFT)
        assertEquals(8, LoginArtSheet.TOP)
        // Bottom row of the base starts first, the top of the glass last
        assertEquals(200 + 1 * 55, LoginArtSheet.delayOf(25, 20))
        assertEquals(200 + 18 * 55 + 4 * 24, LoginArtSheet.delayOf(8, 2))
        // About 1.65 s in total, as UI-STYLE.md says
        assertEquals(1646, LoginArtSheet.TOTAL_MS)
        val glass = LoginArtSheet.BULB.sumOf { row -> row.count { it == '#' } }
        val base = LoginArtSheet.BULB.sumOf { row -> row.count { it == '=' } }
        assertEquals(glass + base, LoginArtSheet.dots.size)
    }

    @Test
    fun loginSheetFitsLikeSvgMeet() {
        val view = LoginArtSheet.fit(456f, 504f) // exactly the view box: scale 1
        assertEquals(1f, view.scale, 0.0001f)
        val first = view.toScreen(LoginArtSheet.VIEW_X, LoginArtSheet.VIEW_Y)
        assertEquals(0f, first.x, 0.001f)
        assertEquals(0f, first.y, 0.001f)
    }

    @Test
    fun resendOfAStoredPhotoCountsAsDone() {
        assertTrue(UploadWorker.isAlreadyUploaded("Ảnh này đã tải lên cho học sinh này"))
        assertFalse(UploadWorker.isAlreadyUploaded("Bài đang được chấm"))
    }
}
