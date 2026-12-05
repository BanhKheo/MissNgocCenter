package com.missngoc.mobile.feature.classes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.components.AdaptiveList
import com.missngoc.mobile.core.designsystem.components.Banner
import com.missngoc.mobile.core.designsystem.components.BannerTone
import com.missngoc.mobile.core.designsystem.components.EmptyState
import com.missngoc.mobile.core.designsystem.components.ListCard
import com.missngoc.mobile.core.designsystem.components.LoadingCards
import com.missngoc.mobile.core.designsystem.components.MissNgocTabs
import com.missngoc.mobile.core.designsystem.components.MissNgocTopBar
import com.missngoc.mobile.core.designsystem.components.RefreshBox
import com.missngoc.mobile.core.designsystem.components.StatusTag
import com.missngoc.mobile.core.designsystem.components.TagTone
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.util.SubmissionStatus
import com.missngoc.mobile.core.util.formatSchedule
import com.missngoc.mobile.data.remote.ClassDto
import com.missngoc.mobile.data.remote.ExamDto
import com.missngoc.mobile.data.remote.Paged
import com.missngoc.mobile.data.remote.toUserMessage
import com.missngoc.mobile.feature.exams.ExamStatusTag
import com.missngoc.mobile.feature.exams.count
import com.missngoc.mobile.feature.exams.isManual
import com.missngoc.mobile.feature.exams.total
import com.missngoc.mobile.util.formatDate
import com.missngoc.mobile.util.formatScore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ClassUiState(
    val cls: ClassDto? = null,
    val exams: List<ExamDto>? = null,
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val error: String? = null,
)

/** Lớp (web: ClassDetailPage.tsx). Phase 2 has its Kiểm tra tab; the other tabs come later. */
class ClassViewModel(
    private val classId: String,
    private val loadClass: suspend (String) -> ClassDto,
    private val loadExams: suspend (String) -> Paged<ExamDto>,
) : ViewModel() {
    private val _state = MutableStateFlow(ClassUiState())
    val uiState: StateFlow<ClassUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun refresh() {
        if (_state.value.refreshing) return
        _state.update { it.copy(refreshing = true) }
        load()
    }

    private fun load() {
        viewModelScope.launch {
            try {
                val cls = async { loadClass(classId) }
                val exams = async { loadExams(classId) }
                _state.update { it.copy(cls = cls.await(), exams = exams.await().items, error = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = e.toUserMessage()) }
            } finally {
                _state.update { it.copy(loading = false, refreshing = false) }
            }
        }
    }
}

@Composable
fun ClassScreen(viewModel: ClassViewModel, onBack: () -> Unit, onOpenExam: (String) -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ClassContent(state, onBack, viewModel::refresh, onOpenExam)
}

@Composable
fun ClassContent(state: ClassUiState, onBack: () -> Unit, onRefresh: () -> Unit, onOpenExam: (String) -> Unit) {
    val cls = state.cls
    val subtitle = cls?.let {
        val schedule = formatSchedule(it.scheduleDays, it.scheduleStart, it.scheduleEnd)
        listOfNotNull(
            it.teacher?.let { t -> stringResource(R.string.class_subtitle_teacher, t.fullName) },
            schedule.takeIf { s -> s.isNotEmpty() }?.let { s -> stringResource(R.string.class_subtitle_schedule, s) },
            stringResource(if (it.status == "ACTIVE") R.string.class_active else R.string.class_archived),
        ).joinToString(" · ")
    }
    Column(Modifier.fillMaxSize()) {
        MissNgocTopBar(cls?.name ?: stringResource(R.string.title_classes), subtitle = subtitle, onBack = onBack)
        MissNgocTabs(listOf(stringResource(R.string.tab_class_exams)), selected = 0, onSelect = {})
        RefreshBox(state.refreshing, onRefresh, Modifier.fillMaxSize()) {
            val exams = state.exams.orEmpty()
            AdaptiveList(
                items = exams,
                key = { it.id },
                header = {
                    Column(verticalArrangement = Arrangement.spacedBy(Dimens.space8)) {
                        val error = state.error
                        when {
                            error != null && state.exams == null ->
                                Banner(stringResource(R.string.load_failed_class, error), BannerTone.Error, actionLabel = stringResource(R.string.retry), onAction = onRefresh)
                            error != null ->
                                Banner(stringResource(R.string.refresh_failed_class), BannerTone.Warning, actionLabel = stringResource(R.string.retry), onAction = onRefresh)
                            state.loading && state.exams == null -> LoadingCards(stringResource(R.string.loading_exams))
                            state.exams?.isEmpty() == true -> EmptyState(stringResource(R.string.class_no_exams))
                        }
                    }
                },
            ) { exam -> ClassExamCard(exam) { onOpenExam(exam.id) } }
        }
    }
}

@Composable
private fun ClassExamCard(exam: ExamDto, onClick: () -> Unit) {
    val date = listOfNotNull(formatDate(exam.examDate), exam.category?.name).joinToString(" · ")
    ListCard(
        title = exam.title,
        onClick = onClick,
        meta = stringResource(R.string.class_exam_meta, date, formatScore(exam.maxScore)),
        dimmed = exam.status != "OPEN",
    ) {
        StatusTag(stringResource(R.string.graded_of, exam.count(SubmissionStatus.GRADED), exam.total), TagTone.Neutral)
        if (exam.isManual) StatusTag(stringResource(R.string.manual_exam), TagTone.Purple)
        ExamStatusTag(exam)
    }
}
