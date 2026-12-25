package com.missngoc.mobile.feature.imports

import com.missngoc.mobile.data.remote.ImportErrorDto
import com.missngoc.mobile.data.remote.ImportPreviewDto
import com.missngoc.mobile.data.remote.ImportRowDto
import com.missngoc.mobile.data.remote.ImportSummaryDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** ImportModal.tsx: row order, summary tags, errors and the "Cập nhật" tag. */
class ImportRulesTest {
    private fun row(n: Int, error: Boolean = false, action: String? = "create") =
        ImportRowDto(n, mapOf("Họ tên" to "HS $n"), if (error) listOf(ImportErrorDto("Mã HS", "Trùng")) else emptyList(), action)

    @Test
    fun `rows with errors come first, each part by row number`() {
        val rows = listOf(row(2), row(5, error = true), row(3), row(4, error = true))
        assertEquals(listOf(4, 5, 2, 3), invalidFirst(rows).map { it.rowNumber })
    }

    @Test
    fun `summary chips as the web's tags`() {
        val clean = ImportPreviewDto(summary = ImportSummaryDto(total = 3, valid = 3, create = 3))
        assertEquals(listOf(ChipKind.Total, ChipKind.Valid, ChipKind.Create), summaryChips(clean, ImportType.STUDENTS).map { it.kind })
        // Answer keys never show "Tạo mới": every row is a create there
        assertEquals(listOf(ChipKind.Total, ChipKind.Valid), summaryChips(clean, ImportType.ANSWER_KEYS).map { it.kind })

        val mixed = ImportPreviewDto(summary = ImportSummaryDto(total = 4, valid = 2, invalid = 2, update = 1))
        assertEquals(
            listOf(SummaryChip(ChipKind.Total, 4), SummaryChip(ChipKind.Valid, 2), SummaryChip(ChipKind.Invalid, 2), SummaryChip(ChipKind.Update, 1)),
            summaryChips(mixed, ImportType.STUDENTS),
        )
    }

    @Test
    fun `errors joined and the update tag only on clean rows`() {
        val bad = ImportRowDto(7, errors = listOf(ImportErrorDto("Mã HS", "Trùng"), ImportErrorDto("SĐT", "Sai")), action = "update")
        assertEquals("Mã HS: Trùng; SĐT: Sai", rowErrorText(bad))
        assertFalse(showsUpdateTag(bad))
        assertTrue(showsUpdateTag(row(1, action = "update")))
        assertFalse(showsUpdateTag(row(1)))
    }

    @Test
    fun `examples skip empty ones`() {
        assertEquals("HS001 · HS002", examplesText(listOf("HS001", "HS002")))
        assertEquals("HS001", examplesText(listOf("HS001", "")))
        assertEquals("", examplesText(listOf(null, "")))
    }
}
