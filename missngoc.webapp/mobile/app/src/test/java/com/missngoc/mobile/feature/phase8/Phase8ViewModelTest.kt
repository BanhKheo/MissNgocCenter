package com.missngoc.mobile.feature.phase8

import androidx.lifecycle.SavedStateHandle
import com.missngoc.mobile.R
import com.missngoc.mobile.core.util.UiText
import com.missngoc.mobile.data.remote.DslSimSummary
import com.missngoc.mobile.data.remote.DslSimulateResult
import com.missngoc.mobile.feature.dsl.DslStatus
import com.missngoc.mobile.feature.dsl.ExamDslViewModel
import com.missngoc.mobile.feature.dsl.SaveNote
import com.missngoc.mobile.feature.settings.AiAdminViewModel
import com.missngoc.mobile.feature.settings.AuditViewModel
import com.missngoc.mobile.feature.settings.GradebookSettingsViewModel
import com.missngoc.mobile.feature.settings.ReportTemplateViewModel
import com.missngoc.mobile.testing.FakeAiAdmin
import com.missngoc.mobile.testing.FakeAudit
import com.missngoc.mobile.testing.FakeExamDsl
import com.missngoc.mobile.testing.FakeGradebookSettings
import com.missngoc.mobile.testing.FakeReportTemplate
import com.missngoc.mobile.testing.auditRow
import com.missngoc.mobile.testing.compiled
import com.missngoc.mobile.testing.exam
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.time.Instant

/** ExamDSL editor, Trợ lý AI (quản trị), Mẫu bảng điểm, Sổ điểm và hệ số and Nhật ký thao tác against in-memory servers. */
@OptIn(ExperimentalCoroutinesApi::class)
class Phase8ViewModelTest {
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

    // ───── ExamDSL ─────

    @Test
    fun `opens from the app's keys and checks at once`() = runTest {
        val server = FakeExamDsl()
        val vm = ExamDslViewModel("e1", SavedStateHandle(), server, canTemplate = true)
        advanceUntilIdle()
        val s = vm.uiState.value
        assertFalse(s.loading)
        assertTrue(s.source!!.startsWith("// Tạo từ thông tin"))
        assertTrue(s.unsaved) // never saved in ExamDSL
        assertFalse(s.dirty)
        assertEquals(DslStatus.Valid, s.status)
        assertTrue(s.canSave)
        assertEquals(1, server.compiled.size)
    }

    @Test
    fun `typing is checked 300 ms after the last key, older checks are dropped`() = runTest {
        val server = FakeExamDsl(saved = "exam \"a\" {}")
        val vm = ExamDslViewModel("e1", SavedStateHandle(), server, canTemplate = false)
        advanceUntilIdle()
        server.compiled.clear()
        vm.setSource("exam \"ab\" {}")
        advanceTimeBy(200)
        vm.setSource("exam \"abc\" {\n  optons A B\n}")
        advanceTimeBy(299)
        runCurrent()
        assertTrue(server.compiled.isEmpty())
        advanceTimeBy(2)
        runCurrent()
        assertEquals(listOf("exam \"abc\" {\n  optons A B\n}"), server.compiled)
        assertEquals(DslStatus.Errors(1), vm.uiState.value.status)
        assertFalse(vm.uiState.value.canSave)
        assertTrue(vm.uiState.value.dirty)
    }

    @Test
    fun `the source survives a new ViewModel through the saved state`() = runTest {
        val handle = SavedStateHandle()
        val server = FakeExamDsl(saved = "exam \"a\" {}")
        ExamDslViewModel("e1", handle, server, canTemplate = true).also { advanceUntilIdle() }.setSource("exam \"b\" {}")
        handle["dslWithReport"] = true
        val again = ExamDslViewModel("e1", handle, server, canTemplate = true)
        advanceUntilIdle()
        assertEquals("exam \"b\" {}", again.uiState.value.source)
        assertTrue(again.uiState.value.dirty)
        assertTrue(again.uiState.value.withReport)
        // Without SYS.AD the template box never turns on
        assertFalse(ExamDslViewModel("e1", handle, server, canTemplate = false).uiState.value.withReport)
    }

    @Test
    fun `compiler offline shows the banner and blocks saving`() = runTest {
        val server = FakeExamDsl().apply { compilerDown = true }
        val vm = ExamDslViewModel("e1", SavedStateHandle(), server, canTemplate = false)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.serviceDown)
        assertFalse(vm.uiState.value.canSave)
        server.compilerDown = false
        vm.setSource(vm.uiState.value.source + " ")
        advanceUntilIdle()
        assertFalse(vm.uiState.value.serviceDown)
        assertTrue(vm.uiState.value.canSave)
    }

    @Test
    fun `save writes in the web's order after confirming the notes`() = runTest {
        val server = FakeExamDsl(exam = exam(counts = mapOf("GRADED" to 3, "NEEDS_REVIEW" to 1)))
        server.keys = listOf(server.keys.first().copy(versionCode = "102"))
        server.compileResult = { compiled(questions = 2, versions = listOf("101", "_")) }
        val vm = ExamDslViewModel("e1", SavedStateHandle(), server, canTemplate = true)
        val events = collect(vm.events)
        advanceUntilIdle()
        vm.setWithReport(true)
        server.calls.clear()
        vm.save()
        advanceUntilIdle()
        val plan = vm.uiState.value.confirm
        assertNotNull(plan)
        assertEquals(listOf(SaveNote.Regrade(4), SaveNote.Removed(listOf("102")), SaveNote.Report), plan!!.notes)
        assertEquals(listOf("compile"), server.calls) // nothing written before "Lưu"
        vm.confirmSave()
        advanceUntilIdle()
        assertEquals(listOf("compile", "patch", "put 101", "put _", "delete 102", "report", "source", "reload"), server.calls)
        assertEquals(UiText.Res(R.string.dsl_saved, listOf(2, 2)), events.last())
        val s = vm.uiState.value
        assertFalse(s.unsaved)
        assertFalse(s.dirty)
        assertFalse(s.saving)
    }

    @Test
    fun `nothing to say saves without asking, and without the template when not ticked`() = runTest {
        val server = FakeExamDsl()
        val vm = ExamDslViewModel("e1", SavedStateHandle(), server, canTemplate = true)
        advanceUntilIdle()
        server.calls.clear()
        vm.save()
        advanceUntilIdle()
        assertNull(vm.uiState.value.confirm)
        assertEquals(listOf("compile", "patch", "put _", "source", "reload"), server.calls)
    }

    @Test
    fun `a refusal part way stops the rest and keeps the edit unsaved`() = runTest {
        val server = FakeExamDsl().apply { failOn = "put _" }
        val vm = ExamDslViewModel("e1", SavedStateHandle(), server, canTemplate = false)
        val events = collect(vm.events)
        advanceUntilIdle()
        server.calls.clear()
        vm.save()
        advanceUntilIdle()
        assertEquals(listOf("compile", "patch", "put _"), server.calls)
        assertTrue(events.last() is UiText.Raw)
        assertTrue(vm.uiState.value.unsaved)
        assertFalse(vm.uiState.value.saving)
        assertNull(server.saved)
    }

    @Test
    fun `an error found by the last check refuses to save`() = runTest {
        val server = FakeExamDsl()
        val vm = ExamDslViewModel("e1", SavedStateHandle(), server, canTemplate = false)
        val events = collect(vm.events)
        advanceUntilIdle()
        server.compileResult = { compiled().copy(ok = false) }
        server.calls.clear()
        vm.save()
        advanceUntilIdle()
        assertEquals(listOf("compile"), server.calls)
        assertEquals(UiText.Res(R.string.dsl_save_has_errors), events.last())
    }

    @Test
    fun `manual exams are not compiled, simulate reads the sheets once`() = runTest {
        val manual = FakeExamDsl(exam = exam(mode = "MANUAL"))
        val m = ExamDslViewModel("e1", SavedStateHandle(), manual, canTemplate = false)
        advanceUntilIdle()
        assertTrue(m.uiState.value.manual)
        assertTrue(manual.compiled.isEmpty())

        val server = FakeExamDsl().apply { simulated = DslSimulateResult(DslSimSummary(submissions = 2, needsReview = 1)) }
        val vm = ExamDslViewModel("e1", SavedStateHandle(), server, canTemplate = false)
        advanceUntilIdle()
        vm.loadSheets()
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.simulate.count)
        vm.runSimulate()
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.simulate.result!!.summary.needsReview)
    }

    @Test
    fun `download names the file after the exam`() = runTest {
        val vm = ExamDslViewModel("e1", SavedStateHandle(), FakeExamDsl(), canTemplate = false)
        advanceUntilIdle()
        var name: String? = null
        vm.export { name = it.name }
        advanceUntilIdle()
        assertEquals("Unit 5 Test.exam", name)
    }

    // ───── Trợ lý AI (quản trị) ─────

    @Test
    fun `ai usage switches month, settings save and test`() = runTest {
        val server = FakeAiAdmin()
        val now = Instant.parse("2026-12-08T03:00:00Z").toEpochMilli()
        val vm = AiAdminViewModel(server, now = { now })
        val events = collect(vm.events)
        advanceUntilIdle()
        assertEquals(listOf<String?>(null), server.months)
        vm.setPreviousMonth(true)
        advanceUntilIdle()
        assertEquals("2026-11", server.months.last())
        assertEquals("5", vm.uiState.value.budget)
        assertFalse(vm.uiState.value.dirty)

        vm.setBudget("12,345")
        assertTrue(vm.uiState.value.budgetError)
        vm.save()
        advanceUntilIdle()
        assertTrue(server.saves.isEmpty())
        vm.setBudget("7,5")
        vm.setEnabled(false)
        vm.save()
        advanceUntilIdle()
        assertEquals(listOf(false to 7.5), server.saves)
        assertEquals(UiText.Res(R.string.ai_settings_saved), events.last())
        assertFalse(vm.uiState.value.dirty)

        server.testResult = { throw IOException("down") }
        vm.test()
        advanceUntilIdle()
        assertFalse(vm.uiState.value.testResult!!.ok)
        assertNotNull(vm.uiState.value.testResult!!.error)
    }

    // ───── Mẫu bảng điểm ─────

    @Test
    fun `report template saves bands highest first`() = runTest {
        val server = FakeReportTemplate()
        val vm = ReportTemplateViewModel(server)
        val events = collect(vm.events)
        advanceUntilIdle()
        vm.addBand()
        vm.setBand(3) { it.copy(min = 9.0, label = "Xuất sắc") }
        vm.toggleColumn("rank")
        assertTrue(vm.uiState.value.dirty)
        vm.save()
        advanceUntilIdle()
        val saved = server.saves.single()
        assertEquals(listOf(9.0, 8.0, 5.0, 0.0), saved.scoreBands.map { it.min })
        assertEquals(listOf("stt", "fullName", "score", "rank"), saved.columns)
        assertEquals(UiText.Res(R.string.report_template_saved), events.last())
        assertFalse(vm.uiState.value.dirty)
        // The last band cannot be removed
        repeat(4) { vm.removeBand(0) }
        assertEquals(1, vm.uiState.value.config!!.scoreBands.size)
    }

    // ───── Sổ điểm và hệ số ─────

    @Test
    fun `categories save at once, new ones go last, delete asks first`() = runTest {
        val server = FakeGradebookSettings()
        val vm = GradebookSettingsViewModel(server)
        advanceUntilIdle()
        val k1 = vm.uiState.value.categories.first()
        vm.updateCategory(k1, "name", "  Kiểm tra 15 phút ")
        vm.updateCategory(k1, "weight", 200.0)
        advanceUntilIdle()
        assertTrue(server.updates.isEmpty()) // same name after trim, weight out of range
        vm.updateCategory(k1, "weight", 1.5)
        advanceUntilIdle()
        assertEquals(listOf("k1" to mapOf<String, Any?>("weight" to 1.5)), server.updates)

        vm.openAdd()
        vm.addCategory("Kiểm tra nói", 1.0)
        advanceUntilIdle()
        assertEquals(Triple("Kiểm tra nói", 1.0, 3), server.created.single())
        assertFalse(vm.uiState.value.adding)
        assertEquals(3, vm.uiState.value.categories.size)

        vm.askDelete(vm.uiState.value.categories[1])
        advanceUntilIdle()
        assertTrue(server.calls.none { it.startsWith("delete") })
        vm.confirmDelete()
        advanceUntilIdle()
        assertTrue("delete k2" in server.calls)
        assertEquals(2, vm.uiState.value.categories.size)
    }

    @Test
    fun `a refused category change shows the server's message`() = runTest {
        val server = FakeGradebookSettings().apply { failUpdate = IOException("x") }
        val vm = GradebookSettingsViewModel(server)
        val events = collect(vm.events)
        advanceUntilIdle()
        vm.updateCategory(vm.uiState.value.categories.first(), "name", "Mới")
        advanceUntilIdle()
        assertTrue(events.last() is UiText.Raw)
    }

    @Test
    fun `codes edit in a form and the template saves whole`() = runTest {
        val server = FakeGradebookSettings()
        val vm = GradebookSettingsViewModel(server)
        val events = collect(vm.events)
        advanceUntilIdle()
        vm.openCode(homework = false, index = null)
        vm.editCode { it.copy(code = " bù ", label = "Học bù", present = true, fill = "#FFF2CC") }
        vm.applyCode()
        assertNull(vm.uiState.value.codeDraft)
        val codes = vm.uiState.value.config!!.attendanceCodes
        assertEquals("BÙ", codes.last().code)
        assertTrue(codes.last().present)

        vm.openCode(homework = true, index = 0)
        vm.removeCode() // the only homework code stays
        assertEquals(1, vm.uiState.value.config!!.homeworkCodes.size)

        vm.openCode(homework = false, index = 1)
        vm.removeCode()
        assertEquals(listOf("C", "BÙ"), vm.uiState.value.config!!.attendanceCodes.map { it.code })

        vm.edit { it.copy(averageDecimals = 2) }
        assertTrue(vm.uiState.value.dirty)
        vm.save()
        advanceUntilIdle()
        assertEquals(2, server.templateSaves.single().averageDecimals)
        assertEquals(UiText.Res(R.string.gradebook_template_saved), events.last())
        assertFalse(vm.uiState.value.dirty)
    }

    // ───── Nhật ký thao tác ─────

    @Test
    fun `audit loads 50 a page, searches on the key and clears`() = runTest {
        val server = FakeAudit((1..120).map { auditRow("a$it", if (it % 2 == 0) "exam.update" else "answer-key.save") })
        val vm = AuditViewModel(server)
        collect(vm.uiState)
        advanceUntilIdle()
        assertEquals(50, vm.uiState.value.page.items.size)
        assertTrue(vm.uiState.value.page.hasMore)
        vm.loadMore()
        advanceUntilIdle()
        assertEquals(100, vm.uiState.value.page.items.size)

        vm.setKeyword("exam.update ")
        advanceUntilIdle()
        assertEquals("", server.queries.last().first) // typing alone does not search
        vm.search()
        advanceUntilIdle()
        assertEquals("exam.update" to 1, server.queries.last())
        assertEquals(60, vm.uiState.value.page.total)

        vm.toggle("a2")
        assertEquals(setOf("a2"), vm.uiState.value.expanded)
        vm.toggle("a2")
        assertTrue(vm.uiState.value.expanded.isEmpty())

        vm.clear()
        advanceUntilIdle()
        assertEquals("", vm.uiState.value.keyword)
        assertEquals(120, vm.uiState.value.page.total)
    }
}
