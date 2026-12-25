package com.missngoc.mobile.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The file name of "Xuất Excel", read as the web's downloadBlob reads it, from the header the API's fileResponse writes. */
class FileNamesTest {
    @Test
    fun utf8NameWinsOverPlainOne() {
        val header = "attachment; filename=\"So_diem_-_Starters_3A.xlsx\"; filename*=UTF-8''S%E1%BB%95%20%C4%91i%E1%BB%83m%20-%20Starters%203A.xlsx"
        assertEquals("Sổ điểm - Starters 3A.xlsx", fileNameFrom(header))
    }

    @Test
    fun plainNameWhenThereIsNoUtf8One() {
        assertEquals("bang-diem.xlsx", fileNameFrom("attachment; filename=\"bang-diem.xlsx\""))
    }

    @Test
    fun plusStaysAPlus() {
        // encodeURIComponent never writes "+" for a space, so a "+" is a real plus sign
        assertEquals("Lớp 3+.xlsx", fileNameFrom("attachment; filename*=UTF-8''L%E1%BB%9Bp%203+.xlsx"))
    }

    @Test
    fun noNameAtAll() {
        assertNull(fileNameFrom(null))
        assertNull(fileNameFrom("attachment"))
    }

    @Test
    fun cacheNamesLoseFolderSeparators() {
        assertEquals("Bảng điểm - 3A 3B.xlsx", safeCacheName("Bảng điểm - 3A/3B.xlsx"))
        assertEquals("file", safeCacheName("///"))
    }
}
