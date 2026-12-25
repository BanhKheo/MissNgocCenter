package com.missngoc.mobile.feature.imports

import androidx.lifecycle.SavedStateHandle
import com.missngoc.mobile.R
import com.missngoc.mobile.core.util.UiText
import com.missngoc.mobile.data.remote.AiPreviewDto
import com.missngoc.mobile.data.remote.AiResultDto
import com.missngoc.mobile.data.remote.ImportPreviewDto
import com.missngoc.mobile.data.remote.ImportSummaryDto
import com.missngoc.mobile.data.remote.KeySaveResult
import com.missngoc.mobile.data.remote.PickedFile
import com.missngoc.mobile.feature.answerkeys.AiAnswerEvent
import com.missngoc.mobile.feature.answerkeys.AiAnswerViewModel
import com.missngoc.mobile.testing.FakeAi
import com.missngoc.mobile.testing.FakeImport
import com.missngoc.mobile.testing.keyExam
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

/** Nhập từ Excel (ImportModal.tsx) and Soạn đáp án bằng AI (AiAnswerModal.tsx) against fakes. */
@OptIn(ExperimentalCoroutinesApi::class)
class ImportViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun <T> TestScope.collect(flow: Flow<T>): MutableList<T> {
        val list = mutableListOf<T>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { flow.collect { list += it } }
        return list
    }

    private val file = PickedFile("content://docs/1", "lop 3A.xlsx", 2048)

    // ───── Nhập từ Excel ─────

    @Test
    fun `a chosen file is checked with dryRun and saved only when valid`() = runTest {
        val server = FakeImport()
        server.saved = ImportPreviewDto(canSave = true, saved = true, summary = ImportSummaryDto(total = 12))
        val vm = ImportViewModel(ImportType.STUDENTS, "c1", SavedStateHandle(), server)
        val events = collect(vm.events)
        advanceUntilIdle()
        assertEquals("Học sinh", vm.uiState.value.spec?.title)

        vm.choose(file)
        advanceUntilIdle()
        assertEquals(listOf(file to true), server.uploads)
        assertTrue(vm.uiState.value.canSave)

        vm.save()
        advanceUntilIdle()
        assertEquals(file to false, server.uploads.last())
        assertEquals(listOf(ImportEvent.Message(UiText.Res(R.string.import_saved, listOf(12))), ImportEvent.Saved), events)
    }

    @Test
    fun `still invalid on save shows the new preview`() = runTest {
        val server = FakeImport()
        val refused = ImportPreviewDto(canSave = false, saved = false, fileErrors = listOf("Thiếu cột Họ tên"))
        server.saved = refused
        val vm = ImportViewModel(ImportType.STUDENTS, "c1", SavedStateHandle(), server)
        val events = collect(vm.events)
        vm.choose(file)
        advanceUntilIdle()
        vm.save()
        advanceUntilIdle()
        assertEquals(refused, vm.uiState.value.preview)
        assertFalse(vm.uiState.value.canSave)
        assertEquals(listOf<ImportEvent>(ImportEvent.Message(UiText.Res(R.string.import_still_invalid))), events)
    }

    @Test
    fun `an invalid file cannot be saved, a refused upload says why`() = runTest {
        val server = FakeImport().apply { check = ImportPreviewDto(canSave = false) }
        val vm = ImportViewModel(ImportType.ANSWER_KEYS, "e1", SavedStateHandle(), server)
        val events = collect(vm.events)
        vm.choose(file)
        advanceUntilIdle()
        vm.save()
        advanceUntilIdle()
        assertEquals(1, server.uploads.size)

        server.fail = IOException()
        vm.choose(file)
        advanceUntilIdle()
        assertNull(vm.uiState.value.preview)
        assertTrue((events.single() as ImportEvent.Message).text is UiText.Raw)
    }

    @Test
    fun `the template and the prompt sheet`() = runTest {
        val handle = SavedStateHandle()
        val vm = ImportViewModel(ImportType.STUDENTS, "c1", handle, FakeImport())
        val events = collect(vm.events)
        vm.downloadTemplate()
        vm.openPrompt()
        advanceUntilIdle()
        assertEquals("Mẫu - Học sinh.xlsx", (events.single() as ImportEvent.Exported).file.name)
        // The sheet stays open after process death
        assertTrue(ImportViewModel(ImportType.STUDENTS, "c1", handle, FakeImport()).uiState.value.promptOpen)
    }

    @Test
    fun `after process death the chosen file is checked again`() = runTest {
        val handle = SavedStateHandle()
        val server = FakeImport()
        ImportViewModel(ImportType.STUDENTS, "c1", handle, server).choose(file)
        advanceUntilIdle()
        val again = ImportViewModel(ImportType.STUDENTS, "c1", handle, server)
        advanceUntilIdle()
        assertEquals(file, again.uiState.value.file)
        assertTrue(again.uiState.value.canSave)

        // No longer readable: back to "Chọn file", quietly
        server.fail = IOException()
        val gone = ImportViewModel(ImportType.STUDENTS, "c1", handle, server)
        val events = collect(gone.events)
        advanceUntilIdle()
        assertNull(gone.uiState.value.file)
        assertTrue(events.isEmpty())
    }

    @Test
    fun `rows are shown 50 at a time`() = runTest {
        val vm = ImportViewModel(ImportType.STUDENTS, "c1", SavedStateHandle(), FakeImport())
        assertEquals(ROWS_STEP, vm.uiState.value.shownRows)
        vm.showMoreRows()
        assertEquals(100, vm.uiState.value.shownRows)
    }

    // ───── Soạn đáp án bằng AI ─────

    @Test
    fun `pasted tables are read, then saved and closed`() = runTest {
        val server = FakeAi()
        val vm = AiAnswerViewModel("e1", SavedStateHandle(), server)
        val events = collect(vm.events)
        advanceUntilIdle()
        assertEquals("Bạn là trợ lý…", vm.uiState.value.prompt)

        vm.readText() // empty: nothing to read
        vm.setText("| Câu | Đáp án |\n| 1 | A |")
        vm.readText()
        advanceUntilIdle()
        assertEquals(listOf("| Câu | Đáp án |\n| 1 | A |"), server.texts)
        assertTrue(vm.uiState.value.canApply)

        server.result = KeySaveResult(rescored = 4)
        vm.askApply() // nothing graded: no question
        advanceUntilIdle()
        assertEquals(listOf(server.preview.tables), server.applied)
        assertEquals(listOf(AiAnswerEvent.Message(UiText.Res(R.string.keys_saved_rescored, listOf(4))), AiAnswerEvent.Done), events)
    }

    @Test
    fun `graded papers ask first, errors block saving`() = runTest {
        val server = FakeAi(keyExam().copy(counts = mapOf("GRADED" to 3, "NEEDS_REVIEW" to 1)))
        val vm = AiAnswerViewModel("e1", SavedStateHandle(), server)
        advanceUntilIdle()
        vm.readFile(PickedFile("content://x", "ai.xlsx"))
        advanceUntilIdle()
        vm.askApply()
        assertTrue(vm.uiState.value.confirmApply)
        assertEquals(4, vm.uiState.value.graded)
        vm.dismissApply()
        assertTrue(server.applied.isEmpty())

        server.preview = AiPreviewDto(result = AiResultDto(errors = listOf("Thiếu bảng Đáp án")))
        vm.readFile(PickedFile("content://x", "ai.xlsx"))
        advanceUntilIdle()
        assertFalse(vm.uiState.value.canApply)
        vm.discard()
        assertNull(vm.uiState.value.preview)
    }

    @Test
    fun `the pasted text survives process death`() = runTest {
        val handle = SavedStateHandle()
        AiAnswerViewModel("e1", handle, FakeAi()).setText("bảng")
        assertEquals("bảng", AiAnswerViewModel("e1", handle, FakeAi()).uiState.value.text)
    }
}
