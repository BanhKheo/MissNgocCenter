package com.missngoc.mobile.feature.dsl

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.missngoc.mobile.R
import com.missngoc.mobile.core.util.UiText
import com.missngoc.mobile.data.remote.AnswerKeyGridDto
import com.missngoc.mobile.data.remote.DslCompileResult
import com.missngoc.mobile.data.remote.DslSimulateResult
import com.missngoc.mobile.data.remote.ExamDto
import com.missngoc.mobile.data.remote.toUserMessage
import com.missngoc.mobile.data.repository.ExamDslSource
import com.missngoc.mobile.data.repository.ExportedFile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray

/** Mô phỏng duyệt: the graded papers and the last run. */
data class SimulateState(
    val loading: Boolean = false,
    val loaded: Boolean = false,
    val count: Int = 0,
    val loadError: String? = null,
    val busy: Boolean = false,
    val result: DslSimulateResult? = null,
    /** "Không chạy được mô phỏng…" */
    val failed: Boolean = false,
)

data class ExamDslUiState(
    val loading: Boolean = true,
    val loadError: String? = null,
    val exam: ExamDto? = null,
    val keys: List<AnswerKeyGridDto> = emptyList(),
    /** Null until loaded. */
    val source: String? = null,
    /** The source as opened or last saved: Back asks while [source] differs. */
    val baseline: String? = null,
    /** On the exam; null when never saved in ExamDSL. "Chưa lưu" while [source] differs. */
    val savedSource: String? = null,
    val result: DslCompileResult? = null,
    /** The compiler could not be reached: banner, saving disabled. */
    val serviceDown: Boolean = false,
    val withReport: Boolean = false,
    val saving: Boolean = false,
    /** "Lưu đề vào bài kiểm tra?" with the web's notes. */
    val confirm: DslSavePlan? = null,
    val askingLeave: Boolean = false,
    val simulate: SimulateState = SimulateState(),
) {
    val manual: Boolean get() = exam?.gradingMode == "MANUAL"
    val status: DslStatus get() = dslStatus(result?.diagnostics)
    val unsaved: Boolean get() = source != null && source != (savedSource ?: "")
    val dirty: Boolean get() = source != null && source != baseline
    val canSave: Boolean get() = result?.ok == true && !serviceDown && !saving && source != null
    val prompt: String get() = exam?.let { buildDslPrompt(it.title, it.maxScore) }.orEmpty()
}

/**
 * Soạn đề bằng ExamDSL (web: ExamDslPage.tsx). The source lives in [handle], so it survives rotation and process
 * death. Each edit is checked by the compiler 300 ms after typing stops; a newer check cancels the one before.
 */
class ExamDslViewModel(
    private val examId: String,
    private val handle: SavedStateHandle,
    private val source: ExamDslSource,
    private val canTemplate: Boolean,
    private val debounceMs: Long = 300,
) : ViewModel() {
    private val _state = MutableStateFlow(ExamDslUiState(withReport = canTemplate && (handle.get<Boolean>(KEY_REPORT) ?: false)))
    val uiState: StateFlow<ExamDslUiState> = _state.asStateFlow()
    private val _events = Channel<UiText>(Channel.BUFFERED)
    val events: Flow<UiText> = _events.receiveAsFlow()
    private var compileJob: Job? = null
    private var sheets: JsonObject? = null

    init {
        load()
    }

    fun load() {
        _state.update { it.copy(loading = true, loadError = null) }
        viewModelScope.launch {
            try {
                val exam = source.exam(examId)
                val keys = source.keys(examId)
                val saved = source.savedSource(examId)
                val initial = initialSource(saved, exam, keys)
                val text = handle[KEY_SOURCE] ?: initial
                val baseline = handle[KEY_BASELINE] ?: initial
                handle[KEY_SOURCE] = text
                handle[KEY_BASELINE] = baseline
                _state.update {
                    it.copy(loading = false, exam = exam, keys = keys, source = text, baseline = baseline, savedSource = saved)
                }
                if (exam.gradingMode != "MANUAL") compileSoon(text, 0)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, loadError = e.toUserMessage()) }
            }
        }
    }

    fun setSource(text: String) {
        if (text == _state.value.source) return
        handle[KEY_SOURCE] = text
        _state.update { it.copy(source = text) }
        compileSoon(text, debounceMs)
    }

    private fun compileSoon(text: String, delayMs: Long) {
        compileJob?.cancel()
        compileJob = viewModelScope.launch {
            if (delayMs > 0) delay(delayMs)
            try {
                val result = source.compile(text)
                _state.update { it.copy(result = result, serviceDown = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(serviceDown = true) }
            }
        }
    }

    fun setWithReport(on: Boolean) {
        if (!canTemplate) return
        handle[KEY_REPORT] = on
        _state.update { it.copy(withReport = on) }
    }

    /** "Lưu vào bài kiểm tra": checks once more, then asks with the web's notes, or saves when there is nothing to say. */
    fun save() {
        val s = _state.value
        val text = s.source ?: return
        val exam = s.exam ?: return
        if (!s.canSave) return
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            val fresh = try {
                source.compile(text)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            val graded = (exam.counts["GRADED"] ?: 0) + (exam.counts["NEEDS_REVIEW"] ?: 0)
            val plan = if (fresh?.ok == true) planDslSave(fresh.outputs, s.keys.map { it.versionCode }, graded, s.withReport) else null
            if (plan == null) {
                _state.update { it.copy(saving = false) }
                _events.send(UiText.Res(R.string.dsl_save_has_errors))
                return@launch
            }
            if (plan.notes.isEmpty()) {
                apply(plan, text)
            } else {
                _state.update { it.copy(saving = false, confirm = plan) }
            }
        }
    }

    fun dismissConfirm() = _state.update { it.copy(confirm = null) }

    fun confirmSave() {
        val plan = _state.value.confirm ?: return
        val text = _state.value.source ?: return
        _state.update { it.copy(confirm = null, saving = true) }
        viewModelScope.launch { apply(plan, text) }
    }

    /** The web's order; the first refusal stops the rest and its message shows. */
    private suspend fun apply(plan: DslSavePlan, text: String) {
        _state.update { it.copy(saving = true) }
        try {
            source.patchExam(examId, plan.exam)
            for ((code, body) in plan.keys) source.putKey(examId, code, body)
            for (code in plan.removed) source.deleteKey(examId, code)
            plan.report?.let { source.putReportTemplate(it) }
            source.putSource(examId, text)
            handle[KEY_BASELINE] = text
            _state.update { it.copy(savedSource = text, baseline = text) }
            source.reloadAfterSave(examId)
            runCatching {
                val exam = source.exam(examId)
                val keys = source.keys(examId)
                _state.update { it.copy(exam = exam, keys = keys) }
            }
            _events.send(UiText.Res(R.string.dsl_saved, listOf(plan.questionCount, plan.keys.size)))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _events.send(UiText.Raw(e.toUserMessage()))
        } finally {
            _state.update { it.copy(saving = false) }
        }
    }

    /** Mô phỏng duyệt: the graded papers, read when the tab first opens. */
    fun loadSheets() {
        val sim = _state.value.simulate
        if (sim.loading || sim.loaded) return
        _state.update { it.copy(simulate = it.simulate.copy(loading = true, loadError = null)) }
        viewModelScope.launch {
            try {
                val data = source.sheets(examId)
                sheets = data
                val count = runCatching { data["submissions"]?.jsonArray?.size ?: 0 }.getOrDefault(0)
                _state.update { it.copy(simulate = it.simulate.copy(loading = false, loaded = true, count = count)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(simulate = it.simulate.copy(loading = false, loadError = e.toUserMessage())) }
            }
        }
    }

    /** "Chạy trên N bài đã chấm": grades again and runs the file's review rules; nothing is written. */
    fun runSimulate() {
        val text = _state.value.source ?: return
        val data = sheets ?: return
        if (_state.value.simulate.busy) return
        _state.update { it.copy(simulate = it.simulate.copy(busy = true, failed = false)) }
        viewModelScope.launch {
            try {
                val result = source.simulate(text, data)
                _state.update { it.copy(simulate = it.simulate.copy(busy = false, result = result)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(simulate = it.simulate.copy(busy = false, failed = true)) }
            }
        }
    }

    /** "Tải file .exam": the source as a text file, then the "save to" picker. */
    fun export(onReady: (ExportedFile) -> Unit) {
        val text = _state.value.source ?: return
        val title = _state.value.exam?.title ?: _state.value.result?.preview?.title ?: "de-thi"
        viewModelScope.launch {
            try {
                onReady(source.exportSource(examFileName(title), text))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(UiText.Res(R.string.save_file_failed))
            }
        }
    }

    fun askLeave() = _state.update { it.copy(askingLeave = true) }

    fun stay() = _state.update { it.copy(askingLeave = false) }

    private companion object {
        const val KEY_SOURCE = "dslSource"
        const val KEY_BASELINE = "dslBaseline"
        const val KEY_REPORT = "dslWithReport"
    }
}
