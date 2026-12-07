package com.missngoc.mobile.feature.answerkeys

import androidx.lifecycle.SavedStateHandle
import com.missngoc.mobile.R
import com.missngoc.mobile.core.util.UiText
import com.missngoc.mobile.data.remote.ExamDto
import com.missngoc.mobile.data.remote.ExamPart
import com.missngoc.mobile.data.remote.KeySaveResult
import com.missngoc.mobile.testing.FakeAnswerKeys
import com.missngoc.mobile.testing.key
import com.missngoc.mobile.testing.keyExam
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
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

/**
 * Đáp án against [FakeAnswerKeys]. The first five are the web's AnswerKeyPanel.test.tsx; the rest cover the checks,
 * the messages, the draft and the permissions.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AnswerKeyViewModelTest {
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

    private val exam = MutableStateFlow<ExamDto?>(keyExam())

    private fun TestScope.panel(
        server: FakeAnswerKeys,
        canEdit: Boolean = true,
        handle: SavedStateHandle = SavedStateHandle(),
    ): AnswerKeyViewModel {
        val vm = AnswerKeyViewModel("e1", handle, server, canEdit, exam)
        vm.reload()
        advanceUntilIdle()
        return vm
    }

    private fun AnswerKeyViewModel.chosen(q: Int, letter: String) = letter in uiState.value.grid[q - 1].correct

    private fun messages(events: List<AnswerKeyEvent>) = events.filterIsInstance<AnswerKeyEvent.Message>().map { it.text }

    // ───── AnswerKeyPanel.test.tsx ─────

    @Test
    fun `giữ đáp án đã điền khi gõ mã đề mới sau đó`() = runTest {
        val vm = panel(FakeAnswerKeys(key("101", "C", "D")))
        vm.changeVersion(NEW_VERSION)
        vm.toggle(0, "A")
        vm.toggle(1, "B")
        vm.setNewCode("102")
        advanceUntilIdle()
        assertTrue(vm.chosen(1, "A"))
        assertTrue(vm.chosen(2, "B"))
    }

    @Test
    fun `mã đề mới lưu đúng mã và đáp án`() = runTest {
        val server = FakeAnswerKeys(key("101", "C", "D"))
        val vm = panel(server)
        vm.changeVersion(NEW_VERSION)
        vm.toggle(0, "A")
        vm.toggle(1, "B")
        vm.setNewCode("102")
        vm.save()
        advanceUntilIdle()

        assertEquals(1, server.saves.size)
        val (code, items) = server.saves.single()
        assertEquals("102", code)
        assertEquals(listOf(listOf("A"), listOf("B")), items.map { it.correct })
        // Then the new version is the one shown, as saved
        assertEquals("102", vm.uiState.value.version)
        assertEquals("", vm.uiState.value.newCode)
        assertFalse(vm.uiState.value.dirty)
        assertTrue(vm.chosen(1, "A"))
    }

    @Test
    fun `không cho mã đề mới ghi đè mã đã có`() = runTest {
        val server = FakeAnswerKeys(key("101", "C", "D"))
        val vm = panel(server)
        val events = collect(vm.events)
        vm.changeVersion(NEW_VERSION)
        vm.toggle(0, "A")
        vm.toggle(1, "B")
        vm.setNewCode("101")
        vm.save()
        advanceUntilIdle()

        assertEquals(listOf<UiText>(UiText.Res(R.string.keys_code_exists, listOf("101"))), messages(events))
        assertTrue(server.saves.isEmpty())
    }

    @Test
    fun `đổi sang mã đề khác vẫn nạp đúng đáp án của mã đó`() = runTest {
        val vm = panel(FakeAnswerKeys(key("101", "C", "D"), key("102", "A", "B")))
        assertTrue(vm.chosen(1, "C"))
        vm.changeVersion("102")
        advanceUntilIdle()
        assertTrue(vm.chosen(1, "A"))
        assertTrue(vm.chosen(2, "B"))
    }

    @Test
    fun `đang sửa dở thì hỏi trước khi đổi mã đề`() = runTest {
        val vm = panel(FakeAnswerKeys(key("101", "C", "D"), key("102", "A", "B")))
        vm.toggle(0, "B")
        vm.changeVersion("102")
        assertEquals("102", vm.uiState.value.askVersion)
        vm.dismissVersion() // "Ở lại"
        assertTrue(vm.chosen(1, "B"))
        assertEquals("101", vm.uiState.value.version)

        vm.changeVersion("102")
        vm.confirmVersion() // "Đổi mã đề"
        assertTrue(vm.chosen(1, "A"))
        assertFalse(vm.uiState.value.dirty)
    }

    // ───── Checks before saving ─────

    @Test
    fun `missing questions and a bad code are refused before sending`() = runTest {
        val server = FakeAnswerKeys(key("101", "C", "D"))
        val vm = panel(server)
        val events = collect(vm.events)
        vm.changeVersion(NEW_VERSION)
        vm.toggle(0, "A")
        vm.save()
        vm.toggle(1, "B")
        vm.setNewCode("a b")
        vm.save()
        advanceUntilIdle()
        assertEquals(
            listOf(UiText.Res(R.string.keys_missing, listOf("2")), UiText.Res(R.string.keys_code_invalid)),
            messages(events),
        )
        assertTrue(server.saves.isEmpty())
    }

    @Test
    fun `the code is trimmed and upper case`() = runTest {
        val server = FakeAnswerKeys()
        val vm = panel(server)
        // No version yet: "Mã đề chung" is shown and saved as ""
        assertEquals("", vm.uiState.value.version)
        vm.changeVersion(NEW_VERSION)
        vm.toggle(0, "A")
        vm.toggle(1, "B")
        vm.setNewCode(" de-1 ")
        vm.save()
        advanceUntilIdle()
        assertEquals("DE-1", server.saves.single().first)
    }

    @Test
    fun `saving the common version sends an empty code and the saved points`() = runTest {
        val server = FakeAnswerKeys(key("", "C", "D"))
        val vm = panel(server)
        vm.toggle(0, "A")
        assertTrue(vm.uiState.value.canSave)
        vm.save()
        advanceUntilIdle()
        val (code, items) = server.saves.single()
        assertEquals("", code)
        assertEquals(listOf(5.0, 5.0), items.map { it.points })
    }

    @Test
    fun `results as the web's messages`() = runTest {
        val server = FakeAnswerKeys(key("101", "C", "D"))
        val vm = panel(server)
        val events = collect(vm.events)
        server.result = KeySaveResult(rescored = 3)
        vm.toggle(0, "A")
        vm.save()
        advanceUntilIdle()
        server.result = KeySaveResult(rescored = 3, needRegrade = 2)
        vm.switchKind(1)
        vm.setPart(1, 0, "twice")
        vm.save()
        advanceUntilIdle()
        assertEquals(
            listOf(UiText.Res(R.string.keys_saved_rescored, listOf(3)), UiText.Res(R.string.keys_saved_regrade, listOf(2))),
            messages(events),
        )
        assertTrue(events.filterIsInstance<AnswerKeyEvent.Message>().last().long)
        assertEquals("text", server.saves.last().second[1].kind)
        assertEquals(listOf("twice"), server.saves.last().second[1].correct)
    }

    @Test
    fun `a refusal keeps the edits`() = runTest {
        val server = FakeAnswerKeys(key("101", "C", "D"))
        val vm = panel(server)
        val events = collect(vm.events)
        vm.toggle(0, "A")
        server.fail = IOException()
        vm.save()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.dirty)
        assertFalse(vm.uiState.value.saving)
        assertTrue(messages(events).single() is UiText.Raw)
    }

    // ───── Grid ─────

    @Test
    fun `multi adds letters, text answers have several spellings`() = runTest {
        val vm = panel(FakeAnswerKeys(key("101", "C", "D")))
        vm.toggleMulti()
        vm.toggle(0, "A")
        assertEquals(listOf("A", "C"), vm.uiState.value.grid[0].correct)
        vm.switchKind(1)
        vm.setPart(1, 0, "eight hours")
        vm.addPart(1)
        vm.setPart(1, 1, "8 hours")
        assertEquals("eight hours / 8 hours", vm.uiState.value.grid[1].text)
        vm.removePart(1, 1)
        assertEquals("eight hours", vm.uiState.value.grid[1].text)
    }

    @Test
    fun `quick paste fills what it reads`() = runTest {
        val vm = panel(FakeAnswerKeys(key("101", "C", "D")))
        val events = collect(vm.events)
        vm.setPaste("zzz")
        vm.applyPaste()
        vm.setPaste("1.A 2. twice")
        vm.applyPaste()
        advanceUntilIdle()
        assertEquals(listOf(UiText.Res(R.string.paste_nothing_read), UiText.Res(R.string.paste_filled, listOf(2))), messages(events))
        assertEquals(Cell(CHOICE, listOf("A")), vm.uiState.value.grid[0])
        assertEquals(Cell(TEXT, text = "twice"), vm.uiState.value.grid[1])
        assertEquals("", vm.uiState.value.paste)
    }

    @Test
    fun `view only changes nothing`() = runTest {
        val vm = panel(FakeAnswerKeys(key("101", "C", "D")), canEdit = false)
        vm.toggle(0, "A")
        vm.switchKind(1)
        assertTrue(vm.chosen(1, "C"))
        assertFalse(vm.uiState.value.canSave)
        assertFalse(vm.uiState.value.canDelete)
        assertFalse(vm.uiState.value.guarded)
    }

    @Test
    fun `groups follow the exam's parts`() = runTest {
        exam.value = keyExam(3).copy(structure = listOf(ExamPart("Part 1", "choice", 1, 2, 4.0, firstQ = 1, lastQ = 2), ExamPart("Part 2", "text", 1, 1, 6.0, firstQ = 3, lastQ = 3)))
        val vm = panel(FakeAnswerKeys(key("101", "C", "D", "A")))
        assertEquals(listOf("Part 1", "Part 2"), vm.uiState.value.groups.map { it.part?.name })
    }

    // ───── Delete ─────

    @Test
    fun `deleting a version asks, then shows the next one`() = runTest {
        val server = FakeAnswerKeys(key("101", "C", "D"), key("102", "A", "B"))
        val vm = panel(server)
        val events = collect(vm.events)
        vm.askDelete()
        assertTrue(vm.uiState.value.askDelete)
        vm.confirmDelete()
        advanceUntilIdle()
        assertEquals(listOf("101"), server.deletes)
        assertEquals("102", vm.uiState.value.version)
        assertTrue(vm.chosen(1, "A"))
        assertEquals(listOf<UiText>(UiText.Res(R.string.keys_deleted)), messages(events))
    }

    // ───── Draft, reloads, leaving ─────

    @Test
    fun `the draft comes back after process death and survives a reload`() = runTest {
        val server = FakeAnswerKeys(key("101", "C", "D"))
        val handle = SavedStateHandle()
        val first = panel(server, handle = handle)
        first.toggle(0, "B")
        first.reload()
        advanceUntilIdle()
        assertTrue(first.chosen(1, "B"))

        val again = panel(server, handle = handle)
        assertTrue(again.chosen(1, "B"))
        assertTrue(again.uiState.value.dirty)
    }

    @Test
    fun `keys written elsewhere replace the grid`() = runTest {
        val server = FakeAnswerKeys(key("101", "C", "D"))
        val vm = panel(server)
        vm.toggle(0, "B")
        server.keys = listOf(key("101", "A", "A"))
        server.changed() // "Soạn đáp án bằng AI" saved
        advanceUntilIdle()
        assertTrue(vm.chosen(1, "A"))
        assertFalse(vm.uiState.value.dirty)
    }

    @Test
    fun `a new question count builds a new grid`() = runTest {
        val vm = panel(FakeAnswerKeys(key("101", "C", "D")))
        exam.value = keyExam(3)
        advanceUntilIdle()
        assertEquals(3, vm.uiState.value.grid.size)
    }

    @Test
    fun `back asks only with unsaved edits`() = runTest {
        val vm = panel(FakeAnswerKeys(key("101", "C", "D")))
        val events = collect(vm.events)
        vm.requestLeave()
        advanceUntilIdle()
        assertEquals(listOf<AnswerKeyEvent>(AnswerKeyEvent.Leave), events)

        vm.toggle(0, "A")
        vm.requestLeave()
        assertTrue(vm.uiState.value.askLeave)
        vm.stay()
        assertFalse(vm.uiState.value.askLeave)
        vm.requestLeave()
        vm.leave()
        advanceUntilIdle()
        assertEquals(2, events.count { it == AnswerKeyEvent.Leave })
        assertFalse(vm.uiState.value.dirty)
    }

    @Test
    fun `a failed load shows the error and keeps the grid`() = runTest {
        val server = FakeAnswerKeys(key("101", "C", "D"))
        val vm = panel(server)
        server.fail = IOException()
        vm.reload()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.error != null)
        assertTrue(vm.chosen(1, "C"))
        assertNull(vm.uiState.value.askVersion)
    }
}
