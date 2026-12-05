package com.missngoc.mobile.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.missngoc.mobile.data.remote.ClassDto
import com.missngoc.mobile.data.remote.ExamDto
import com.missngoc.mobile.data.remote.Paged
import com.missngoc.mobile.data.repository.OpenExamsSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val canClasses: Boolean,
    val canExams: Boolean,
    /** Active classes; null before the first load. */
    val classes: List<ClassDto>? = null,
    val classTotal: Int? = null,
    val exams: List<ExamDto>? = null,
    val examTotal: Int? = null,
    /** A part that never loaded shows "—"; a part that failed to refresh keeps its data under a warning. */
    val classesFailed: Boolean = false,
    val examsFailed: Boolean = false,
    val refreshing: Boolean = false,
) {
    val summary: HomeSummary? get() = exams?.let(::homeSummary)
    val anyFailed: Boolean get() = classesFailed || examsFailed
}

/**
 * Tổng quan (web: DashboardPage.tsx): active classes and open exams, 100 of each, as the web asks. Each part loads
 * only with its permission.
 */
class HomeViewModel(
    canClasses: Boolean,
    canExams: Boolean,
    private val loadClasses: suspend () -> Paged<ClassDto>,
    private val openExams: OpenExamsSource,
    private val examTotal: () -> Int?,
) : ViewModel() {
    private val _state = MutableStateFlow(HomeUiState(canClasses, canExams))
    val uiState: StateFlow<HomeUiState> = _state.asStateFlow()

    init {
        if (canExams) {
            viewModelScope.launch {
                openExams.exams.filterNotNull().collect { list -> _state.update { it.copy(exams = list, examTotal = examTotal() ?: list.size) } }
            }
        }
    }

    /** On start and on return to the front. */
    suspend fun reload() {
        val state = _state.value
        val classes = viewModelScope.async { if (state.canClasses) attempt { loadClasses() } else null }
        val exams = viewModelScope.async { if (state.canExams) attempt { openExams.refresh() } else null }
        val classResult = classes.await()
        val examResult = exams.await()
        _state.update {
            it.copy(
                classes = classResult?.getOrNull()?.items ?: it.classes,
                classTotal = classResult?.getOrNull()?.total ?: it.classTotal,
                classesFailed = classResult?.isFailure == true,
                examsFailed = examResult?.isFailure == true,
                refreshing = false,
            )
        }
    }

    fun refresh() {
        if (_state.value.refreshing) return
        _state.update { it.copy(refreshing = true) }
        viewModelScope.launch { reload() }
    }

    private suspend fun <T> attempt(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
