package com.missngoc.mobile.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.missngoc.mobile.R
import com.missngoc.mobile.core.util.UiText
import com.missngoc.mobile.data.remote.AiSettingsDto
import com.missngoc.mobile.data.remote.AiTestResultDto
import com.missngoc.mobile.data.remote.AiUsageDto
import com.missngoc.mobile.data.remote.AttendanceCode
import com.missngoc.mobile.data.remote.AuditLogDto
import com.missngoc.mobile.data.remote.CategoryDto
import com.missngoc.mobile.data.remote.GradebookTemplateDto
import com.missngoc.mobile.data.remote.HomeworkCode
import com.missngoc.mobile.data.remote.ReportTemplateDto
import com.missngoc.mobile.data.remote.ScoreBand
import com.missngoc.mobile.data.remote.toUserMessage
import com.missngoc.mobile.data.repository.AiAdminSource
import com.missngoc.mobile.data.repository.AuditSource
import com.missngoc.mobile.data.repository.GradebookSettingsSource
import com.missngoc.mobile.data.repository.ReportTemplateSource
import com.missngoc.mobile.feature.common.PageState
import com.missngoc.mobile.feature.common.Pager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private suspend inline fun <T> attempt(block: () -> T): Result<T> = try {
    Result.success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Result.failure(e)
}

// ───── Trợ lý AI (quản trị) ─────

data class AiAdminUiState(
    /** "Tháng này" (false) or "Tháng trước" (true). */
    val previousMonth: Boolean = false,
    val usageLoading: Boolean = true,
    val usageError: String? = null,
    val usage: AiUsageDto? = null,
    val settingsLoading: Boolean = true,
    val settingsError: String? = null,
    val settings: AiSettingsDto? = null,
    val enabled: Boolean = true,
    val budget: String = "5",
    val saving: Boolean = false,
    val testing: Boolean = false,
    val testResult: AiTestResultDto? = null,
) {
    val budgetValue: Double? get() = parseBudget(budget)
    val budgetError: Boolean get() = budgetValue == null
    val dirty: Boolean get() = settings != null && (enabled != settings.enabled || (budgetValue ?: -1.0) != settings.monthlyBudgetUsd)
}

class AiAdminViewModel(private val source: AiAdminSource, private val now: () -> Long = System::currentTimeMillis) : ViewModel() {
    private val _state = MutableStateFlow(AiAdminUiState())
    val uiState: StateFlow<AiAdminUiState> = _state.asStateFlow()
    private val _events = Channel<UiText>(Channel.BUFFERED)
    val events: Flow<UiText> = _events.receiveAsFlow()
    private var usageJob: Job? = null

    init {
        loadUsage()
        loadSettings()
    }

    fun setPreviousMonth(previous: Boolean) {
        if (previous == _state.value.previousMonth) return
        _state.update { it.copy(previousMonth = previous) }
        loadUsage()
    }

    /** Keeps the shown figures while the other month loads (keepPreviousData). */
    fun loadUsage() {
        val month = if (_state.value.previousMonth) monthKey(1, now()) else null
        usageJob?.cancel()
        _state.update { it.copy(usageLoading = true, usageError = null) }
        usageJob = viewModelScope.launch {
            attempt { source.usage(month) }
                .onSuccess { u -> _state.update { it.copy(usageLoading = false, usage = u) } }
                .onFailure { e -> _state.update { it.copy(usageLoading = false, usageError = e.toUserMessage()) } }
        }
    }

    fun loadSettings() {
        _state.update { it.copy(settingsLoading = true, settingsError = null) }
        viewModelScope.launch {
            attempt { source.settings() }
                .onSuccess { s -> _state.update { it.copy(settingsLoading = false, settings = s, enabled = s.enabled, budget = budgetText(s.monthlyBudgetUsd)) } }
                .onFailure { e -> _state.update { it.copy(settingsLoading = false, settingsError = e.toUserMessage()) } }
        }
    }

    fun setEnabled(on: Boolean) = _state.update { it.copy(enabled = on) }

    fun setBudget(text: String) = _state.update { it.copy(budget = text.filter { c -> c.isDigit() || c == ',' || c == '.' }.take(9)) }

    /** "Lưu cài đặt"; reads the usage again and, through the repository, assistant/status. */
    fun save() {
        val s = _state.value
        val budget = s.budgetValue ?: return
        if (!s.dirty || s.saving) return
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            attempt { source.saveSettings(s.enabled, budget) }
                .onSuccess { saved ->
                    _state.update { it.copy(settings = saved, enabled = saved.enabled, budget = budgetText(saved.monthlyBudgetUsd)) }
                    _events.send(UiText.Res(R.string.ai_settings_saved))
                    loadUsage()
                }
                .onFailure { e -> _events.send(UiText.Raw(e.toUserMessage())) }
            _state.update { it.copy(saving = false) }
        }
    }

    /** "Kiểm tra kết nối": a failed call shows as a failed test with the server's reason. */
    fun test() {
        if (_state.value.testing) return
        _state.update { it.copy(testing = true, testResult = null) }
        viewModelScope.launch {
            val result = attempt { source.test() }.getOrElse { e ->
                AiTestResultDto(ok = false, engine = _state.value.settings?.assistantEngine.orEmpty(), error = e.toUserMessage())
            }
            _state.update { it.copy(testing = false, testResult = result) }
            if (result.ok) loadUsage()
        }
    }
}

// ───── Mẫu bảng điểm ─────

data class ReportTemplateUiState(
    val loading: Boolean = true,
    val loadError: String? = null,
    val config: ReportTemplateDto? = null,
    val saved: ReportTemplateDto? = null,
    val saving: Boolean = false,
    val askingLeave: Boolean = false,
) {
    val dirty: Boolean get() = config != null && config != saved
}

class ReportTemplateViewModel(private val source: ReportTemplateSource) : ViewModel() {
    private val _state = MutableStateFlow(ReportTemplateUiState())
    val uiState: StateFlow<ReportTemplateUiState> = _state.asStateFlow()
    private val _events = Channel<UiText>(Channel.BUFFERED)
    val events: Flow<UiText> = _events.receiveAsFlow()

    init {
        load()
    }

    fun load() {
        _state.update { it.copy(loading = true, loadError = null) }
        viewModelScope.launch {
            attempt { source.reportTemplate() }
                .onSuccess { c -> _state.update { it.copy(loading = false, config = c, saved = c) } }
                .onFailure { e -> _state.update { it.copy(loading = false, loadError = e.toUserMessage()) } }
        }
    }

    fun edit(change: (ReportTemplateDto) -> ReportTemplateDto) = _state.update { s -> s.copy(config = s.config?.let(change)) }

    fun toggleColumn(key: String) = edit { it.copy(columns = toggleColumn(it.columns, key)) }

    fun setBand(index: Int, change: (ScoreBand) -> ScoreBand) =
        edit { c -> c.copy(scoreBands = c.scoreBands.mapIndexed { i, b -> if (i == index) change(b) else b }) }

    fun addBand() = edit { it.copy(scoreBands = it.scoreBands + NEW_BAND) }

    /** The last band cannot go, as on the web. */
    fun removeBand(index: Int) = edit { c -> if (c.scoreBands.size > 1) c.copy(scoreBands = c.scoreBands.filterIndexed { i, _ -> i != index }) else c }

    /** "Lưu": bands highest first, as the web sends them. */
    fun save() {
        val config = _state.value.config ?: return
        if (_state.value.saving) return
        val sorted = forSaving(config)
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            attempt { source.saveReportTemplate(sorted) }
                .onSuccess {
                    _state.update { it.copy(config = sorted, saved = sorted) }
                    _events.send(UiText.Res(R.string.report_template_saved))
                }
                .onFailure { e -> _events.send(UiText.Raw(e.toUserMessage())) }
            _state.update { it.copy(saving = false) }
        }
    }

    fun askLeave() = _state.update { it.copy(askingLeave = true) }

    fun stay() = _state.update { it.copy(askingLeave = false) }
}

// ───── Sổ điểm và hệ số ─────

/** A code being edited in its form: [index] null for "Thêm mã". */
data class CodeDraft(
    val homework: Boolean,
    val index: Int?,
    val code: String = "",
    val label: String = "",
    val present: Boolean = false,
    val fill: String? = null,
    val font: String? = null,
)

data class GradebookSettingsUiState(
    val categoriesLoading: Boolean = true,
    val categoriesError: String? = null,
    val categories: List<CategoryDto> = emptyList(),
    /** "Xoá loại bài …?" */
    val confirmDelete: CategoryDto? = null,
    /** "Thêm loại bài" is open. */
    val adding: Boolean = false,
    val templateLoading: Boolean = true,
    val templateError: String? = null,
    val config: GradebookTemplateDto? = null,
    val saved: GradebookTemplateDto? = null,
    val saving: Boolean = false,
    val codeDraft: CodeDraft? = null,
    val askingLeave: Boolean = false,
) {
    val dirty: Boolean get() = config != null && config != saved
}

class GradebookSettingsViewModel(private val source: GradebookSettingsSource) : ViewModel() {
    private val _state = MutableStateFlow(GradebookSettingsUiState())
    val uiState: StateFlow<GradebookSettingsUiState> = _state.asStateFlow()
    private val _events = Channel<UiText>(Channel.BUFFERED)
    val events: Flow<UiText> = _events.receiveAsFlow()

    init {
        loadCategories()
        loadTemplate()
    }

    fun loadCategories() {
        _state.update { it.copy(categoriesError = null) }
        viewModelScope.launch {
            attempt { source.categories() }
                .onSuccess { list -> _state.update { it.copy(categoriesLoading = false, categories = list) } }
                .onFailure { e -> _state.update { it.copy(categoriesLoading = false, categoriesError = e.toUserMessage()) } }
        }
    }

    fun loadTemplate() {
        _state.update { it.copy(templateLoading = true, templateError = null) }
        viewModelScope.launch {
            attempt { source.gradebookTemplate() }
                .onSuccess { c -> _state.update { it.copy(templateLoading = false, config = c, saved = c) } }
                .onFailure { e -> _state.update { it.copy(templateLoading = false, templateError = e.toUserMessage()) } }
        }
    }

    // Loại bài: each change saves at once, then the list reloads (the web's refresh)

    /** Only a change is sent: an empty name, the same value or a number out of range are ignored. */
    fun updateCategory(c: CategoryDto, field: String, value: Any?) {
        val changed = when (field) {
            "name" -> (value as? String)?.trim()?.takeIf { it.isNotEmpty() && it != c.name }
            "weight" -> (value as? Double)?.takeIf { it != c.weight && it in 0.0..100.0 }
            "sortOrder" -> (value as? Int)?.takeIf { it != c.sortOrder && it in 0..1000 }
            "headerFill" -> (value as? String)?.takeIf { it != c.headerFill }
            "headerFont" -> (value as? String)?.takeIf { it != c.headerFont }
            else -> null
        } ?: return
        viewModelScope.launch {
            attempt { source.updateCategory(c.id, mapOf(field to changed)) }
                .onFailure { e -> _events.send(UiText.Raw(e.toUserMessage())) }
            loadCategories()
        }
    }

    fun openAdd() = _state.update { it.copy(adding = true) }

    fun closeAdd() = _state.update { it.copy(adding = false) }

    /** "Thêm": after the others ([sortOrder] = count + 1). */
    fun addCategory(name: String, weight: Double) {
        if (name.isBlank()) return
        val order = _state.value.categories.size + 1
        viewModelScope.launch {
            attempt { source.createCategory(name, weight, order) }
                .onSuccess { _state.update { it.copy(adding = false) } }
                .onFailure { e -> _events.send(UiText.Raw(e.toUserMessage())) }
            loadCategories()
        }
    }

    fun askDelete(c: CategoryDto) = _state.update { it.copy(confirmDelete = c) }

    fun dismissDelete() = _state.update { it.copy(confirmDelete = null) }

    fun confirmDelete() {
        val c = _state.value.confirmDelete ?: return
        _state.update { it.copy(confirmDelete = null) }
        viewModelScope.launch {
            attempt { source.deleteCategory(c.id) }.onFailure { e -> _events.send(UiText.Raw(e.toUserMessage())) }
            loadCategories()
        }
    }

    // Mẫu sổ điểm: edited here, saved with "Lưu mẫu sổ điểm"

    fun edit(change: (GradebookTemplateDto) -> GradebookTemplateDto) = _state.update { s -> s.copy(config = s.config?.let(change)) }

    fun openCode(homework: Boolean, index: Int?) {
        val c = _state.value.config ?: return
        val draft = if (homework) {
            index?.let { c.homeworkCodes.getOrNull(it) }?.let { CodeDraft(true, index, it.code, it.label, false, it.fill, it.font) } ?: CodeDraft(true, null)
        } else {
            index?.let { c.attendanceCodes.getOrNull(it) }?.let { CodeDraft(false, index, it.code, it.label, it.present, it.fill, it.font) } ?: CodeDraft(false, null)
        }
        _state.update { it.copy(codeDraft = draft) }
    }

    fun editCode(change: (CodeDraft) -> CodeDraft) = _state.update { s -> s.copy(codeDraft = s.codeDraft?.let(change)) }

    fun closeCode() = _state.update { it.copy(codeDraft = null) }

    /** "Xong": the code goes into the template, upper case and trimmed as the web types it. */
    fun applyCode() {
        val d = _state.value.codeDraft ?: return
        val code = d.code.uppercase().trim().take(4)
        edit { c ->
            if (d.homework) {
                val item = HomeworkCode(code, d.label.take(40), d.fill, d.font)
                c.copy(homeworkCodes = replaceAt(c.homeworkCodes, d.index, item))
            } else {
                val item = AttendanceCode(code, d.label.take(40), d.present, d.fill, d.font)
                c.copy(attendanceCodes = replaceAt(c.attendanceCodes, d.index, item))
            }
        }
        closeCode()
    }

    /** "Xoá mã": not the last one of its list. */
    fun removeCode() {
        val d = _state.value.codeDraft ?: return
        val index = d.index ?: return closeCode()
        edit { c ->
            if (d.homework) {
                if (c.homeworkCodes.size > 1) c.copy(homeworkCodes = c.homeworkCodes.filterIndexed { i, _ -> i != index }) else c
            } else {
                if (c.attendanceCodes.size > 1) c.copy(attendanceCodes = c.attendanceCodes.filterIndexed { i, _ -> i != index }) else c
            }
        }
        closeCode()
    }

    fun save() {
        val config = _state.value.config ?: return
        if (_state.value.saving) return
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            attempt { source.saveGradebookTemplate(config) }
                .onSuccess {
                    _state.update { it.copy(saved = config) }
                    _events.send(UiText.Res(R.string.gradebook_template_saved))
                }
                .onFailure { e -> _events.send(UiText.Raw(e.toUserMessage())) }
            _state.update { it.copy(saving = false) }
        }
    }

    fun askLeave() = _state.update { it.copy(askingLeave = true) }

    fun stay() = _state.update { it.copy(askingLeave = false) }

    private fun <T> replaceAt(list: List<T>, index: Int?, item: T): List<T> =
        if (index == null || index !in list.indices) list + item else list.mapIndexed { i, x -> if (i == index) item else x }
}

// ───── Nhật ký thao tác ─────

data class AuditUiState(
    val keyword: String = "",
    val page: PageState<AuditLogDto> = PageState(),
    /** Rows opened to show before and after. */
    val expanded: Set<String> = emptySet(),
)

class AuditViewModel(source: AuditSource) : ViewModel() {
    private val pager = Pager<String, AuditLogDto>(viewModelScope) { keyword, page -> source.auditLogs(keyword, page) }
    private val _state = MutableStateFlow(AuditUiState())
    val uiState: StateFlow<AuditUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch { pager.state.collect { p -> _state.update { it.copy(page = p) } } }
        pager.reload("")
    }

    fun setKeyword(text: String) = _state.update { it.copy(keyword = text) }

    /** The keyboard's search key, as the web's Input.Search. */
    fun search() = pager.reload(_state.value.keyword.trim())

    fun clear() {
        _state.update { it.copy(keyword = "") }
        pager.reload("")
    }

    fun refresh() = pager.refresh()

    /** "Xem thêm": the next 50. */
    fun loadMore() = pager.loadMore()

    fun toggle(id: String) = _state.update { s -> s.copy(expanded = if (id in s.expanded) s.expanded - id else s.expanded + id) }
}
