package com.missngoc.mobile.feature.classes

import androidx.lifecycle.ViewModel
import com.missngoc.mobile.R
import com.missngoc.mobile.core.util.UiText
import com.missngoc.mobile.data.remote.toUserMessage
import com.missngoc.mobile.data.repository.ClassroomSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.receiveAsFlow
import androidx.lifecycle.viewModelScope
import com.missngoc.mobile.data.remote.ClassDto
import com.missngoc.mobile.data.remote.OptionDto
import com.missngoc.mobile.data.repository.ClassFilter
import com.missngoc.mobile.data.repository.ClassSource
import com.missngoc.mobile.feature.common.PageState
import com.missngoc.mobile.feature.common.Pager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ClassListUiState(
    /** What is typed; [filter] gets it 300 ms later. */
    val text: String = "",
    val filter: ClassFilter = ClassFilter(),
    val canPickTeacher: Boolean = false,
    val teachers: List<OptionDto> = emptyList(),
    val page: PageState<ClassDto> = PageState(),
    /** CLS.AD: "Thêm lớp học", card menu "Lưu trữ lớp" / "Mở lại lớp". */
    val canEdit: Boolean = false,
    /** "Lưu trữ lớp {name}?" is open. */
    val confirmArchive: ClassDto? = null,
) {
    val filtered: Boolean get() = filter != ClassFilter()
}

/**
 * Quản lý lớp học (web: ClassListPage.tsx): filters sent to the server, 20 classes a page. With CLS.AD, classes are
 * archived and reopened here; a change saved anywhere ([ClassroomSource.changes]) reloads the list.
 */
class ClassListViewModel(
    private val source: ClassSource,
    canPickTeacher: Boolean,
    private val classroom: ClassroomSource? = null,
    canEdit: Boolean = false,
) : ViewModel() {
    private val form = MutableStateFlow(ClassListUiState(canPickTeacher = canPickTeacher, canEdit = canEdit && classroom != null))
    private val _events = Channel<UiText>(Channel.BUFFERED)

    /** Results of actions for the Snackbar. */
    val events: Flow<UiText> = _events.receiveAsFlow()
    private val pager = Pager<ClassFilter, ClassDto>(viewModelScope) { filter, page -> source.listClasses(filter, page) }

    val uiState: StateFlow<ClassListUiState> = combine(form, pager.state) { form, page -> form.copy(page = page) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), form.value)

    init {
        pager.reload(form.value.filter)
        if (classroom != null) viewModelScope.launch { classroom.changes.drop(1).collect { pager.refresh() } }
        if (canPickTeacher) {
            viewModelScope.launch {
                runCatching { source.teacherOptions() }.onSuccess { list -> form.update { it.copy(teachers = list) } }
            }
        }
    }

    fun search(text: String) {
        form.update { it.copy(text = text, filter = it.filter.copy(keyword = text)) }
        pager.reload(form.value.filter, debounceMs = SEARCH_DELAY_MS)
    }

    fun setTeacher(id: String?) = setFilter { it.copy(teacherId = id) }

    fun setStatus(status: String?) = setFilter { it.copy(status = status) }

    fun setTodayOnly(on: Boolean) = setFilter { it.copy(todayOnly = on) }

    /** "Xoá bộ lọc". */
    fun clearFilters() {
        form.update { it.copy(text = "", filter = ClassFilter()) }
        pager.reload(form.value.filter)
    }

    private fun setFilter(change: (ClassFilter) -> ClassFilter) {
        form.update { it.copy(filter = change(it.filter)) }
        pager.reload(form.value.filter)
    }

    fun askArchive(c: ClassDto) = form.update { it.copy(confirmArchive = c) }

    fun dismissArchive() = form.update { it.copy(confirmArchive = null) }

    fun confirmArchive() {
        val c = form.value.confirmArchive ?: return
        form.update { it.copy(confirmArchive = null) }
        setArchived(c, true)
    }

    /** "Mở lại lớp": no confirmation, as on the web. */
    fun reopen(c: ClassDto) = setArchived(c, false)

    private fun setArchived(c: ClassDto, archived: Boolean) {
        val target = classroom ?: return
        viewModelScope.launch {
            try {
                target.setClassArchived(c.id, archived)
                _events.send(UiText.Res(if (archived) R.string.class_archived_done else R.string.class_reopened_done, listOf(c.name)))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(UiText.Raw(e.toUserMessage()))
            }
        }
    }

    fun loadMore() = pager.loadMore()

    fun refresh() = pager.refresh()

    companion object {
        /** Search waits after typing (UI-SCREENS.md section 3). */
        const val SEARCH_DELAY_MS = 300L
    }
}
