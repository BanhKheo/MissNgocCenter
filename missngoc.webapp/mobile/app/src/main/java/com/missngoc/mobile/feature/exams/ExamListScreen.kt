package com.missngoc.mobile.feature.exams

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.components.PrimaryButton
import com.missngoc.mobile.core.designsystem.components.AdaptiveList
import com.missngoc.mobile.core.designsystem.components.Banner
import com.missngoc.mobile.core.designsystem.components.BannerTone
import com.missngoc.mobile.core.designsystem.components.Choice
import com.missngoc.mobile.core.designsystem.components.FilterMenu
import com.missngoc.mobile.core.designsystem.components.ListCard
import com.missngoc.mobile.core.designsystem.components.MissNgocTopBar
import com.missngoc.mobile.core.designsystem.components.RefreshBox
import com.missngoc.mobile.core.designsystem.components.SearchField
import com.missngoc.mobile.core.designsystem.components.StatusTag
import com.missngoc.mobile.core.designsystem.components.TagTone
import com.missngoc.mobile.core.designsystem.isCompactWidth
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.util.SubmissionStatus
import com.missngoc.mobile.data.remote.ExamDto
import com.missngoc.mobile.data.remote.OptionDto
import com.missngoc.mobile.data.repository.ExamFilter
import com.missngoc.mobile.data.repository.ExamListSource
import com.missngoc.mobile.feature.classes.ClassListViewModel
import com.missngoc.mobile.feature.common.ListStatus
import com.missngoc.mobile.feature.common.ListTexts
import com.missngoc.mobile.feature.common.PageState
import com.missngoc.mobile.feature.common.Pager
import com.missngoc.mobile.util.formatDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ExamListUiState(
    val text: String = "",
    val filter: ExamFilter = ExamFilter(),
    val classes: List<OptionDto> = emptyList(),
    val page: PageState<ExamDto> = PageState(),
) {
    val filtered: Boolean get() = filter != ExamFilter()
}

/** Danh sách bài kiểm tra (web: ExamListPage.tsx): search, class, status; 20 a page. */
class ExamListViewModel(private val source: ExamListSource) : ViewModel() {
    private val form = MutableStateFlow(ExamListUiState())
    private val pager = Pager<ExamFilter, ExamDto>(viewModelScope) { filter, page -> source.listExams(filter, page) }

    val uiState: StateFlow<ExamListUiState> = combine(form, pager.state) { form, page -> form.copy(page = page) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), form.value)

    init {
        pager.reload(form.value.filter)
        viewModelScope.launch {
            runCatching { source.classOptions() }.onSuccess { list -> form.update { it.copy(classes = list) } }
        }
    }

    fun search(text: String) {
        form.update { it.copy(text = text, filter = it.filter.copy(keyword = text)) }
        pager.reload(form.value.filter, debounceMs = ClassListViewModel.SEARCH_DELAY_MS)
    }

    fun setClass(id: String?) = setFilter { it.copy(classId = id) }

    fun setStatus(status: String) = setFilter { it.copy(status = status) }

    fun clearFilters() {
        form.update { it.copy(text = "", filter = ExamFilter()) }
        pager.reload(form.value.filter)
    }

    private fun setFilter(change: (ExamFilter) -> ExamFilter) {
        form.update { it.copy(filter = change(it.filter)) }
        pager.reload(form.value.filter)
    }

    fun loadMore() = pager.loadMore()

    fun refresh() = pager.refresh()
}

@Composable
fun ExamListScreen(
    viewModel: ExamListViewModel,
    onOpen: (String) -> Unit,
    onBack: (() -> Unit)? = null,
    /** "Tạo bài kiểm tra" (EXAM.AD), with the class filter as the known class. */
    onCreate: ((classId: String?) -> Unit)? = null,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ExamListContent(
        state, viewModel::search, viewModel::setClass, viewModel::setStatus, viewModel::clearFilters, viewModel::refresh, viewModel::loadMore, onOpen, onBack,
        onCreate = onCreate?.let { create -> { create(state.filter.classId) } },
    )
}

@Composable
fun ExamListContent(
    state: ExamListUiState,
    onSearch: (String) -> Unit,
    onClass: (String?) -> Unit,
    onStatus: (String) -> Unit,
    onClear: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onOpen: (String) -> Unit,
    /** Opened from Tổng quan: a Back arrow; as a tab: none. */
    onBack: (() -> Unit)? = null,
    onCreate: (() -> Unit)? = null,
) {
    val page = state.page
    Column(Modifier.fillMaxSize()) {
        MissNgocTopBar(stringResource(R.string.title_exams), onBack = onBack)
        RefreshBox(page.refreshing, onRefresh, Modifier.fillMaxSize()) {
            AdaptiveList(
                items = page.items,
                key = { it.id },
                loadingMore = page.loadingMore,
                onNearEnd = onLoadMore,
                header = {
                    Column(verticalArrangement = Arrangement.spacedBy(Dimens.space8)) {
                        if (onCreate != null) PrimaryButton(stringResource(R.string.create_exam), onCreate, icon = R.drawable.ic_plus)
                        Filters(state, onSearch, onClass, onStatus)
                        ListStatus(
                            page = page,
                            filtered = state.filtered,
                            texts = ListTexts(
                                loadFailed = R.string.load_failed_exams,
                                refreshFailed = R.string.refresh_failed_exams,
                                loading = R.string.loading_exams,
                                noMatch = R.string.no_matching_exams,
                                empty = R.string.no_matching_exams,
                            ),
                            onRetry = onRefresh,
                            onClear = onClear,
                        )
                    }
                },
                footer = page.moreError?.let { error ->
                    { Banner(stringResource(R.string.load_more_failed, error), BannerTone.Warning, actionLabel = stringResource(R.string.retry), onAction = onLoadMore) }
                },
            ) { exam -> ExamCard(exam) { onOpen(exam.id) } }
        }
    }
}

@Composable
private fun Filters(state: ExamListUiState, onSearch: (String) -> Unit, onClass: (String?) -> Unit, onStatus: (String) -> Unit) {
    val search = @Composable { modifier: Modifier -> SearchField(state.text, onSearch, stringResource(R.string.exam_search), modifier) }
    val filters = @Composable {
        FilterMenu(
            label = stringResource(R.string.filter_class),
            choices = listOf(Choice<String?>(null, stringResource(R.string.all_classes))) + state.classes.map { Choice<String?>(it.id, it.label) },
            selected = state.filter.classId,
            onSelect = onClass,
            isDefault = state.filter.classId == null,
            searchable = true,
        )
        FilterMenu(
            label = stringResource(R.string.filter_status),
            choices = listOf(Choice("OPEN", stringResource(R.string.exam_open)), Choice("ARCHIVED", stringResource(R.string.exam_archived))),
            selected = state.filter.status,
            onSelect = onStatus,
            isDefault = state.filter.status == "OPEN",
        )
    }
    if (isCompactWidth) {
        search(Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Dimens.space8)) { filters() }
    } else {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimens.space8), verticalAlignment = Alignment.CenterVertically) {
            search(Modifier.weight(1f))
            filters()
        }
    }
}

@Composable
private fun ExamCard(exam: ExamDto, onClick: () -> Unit) {
    val (graded, present) = listGraded(exam)
    val review = exam.count(SubmissionStatus.NEEDS_REVIEW)
    ListCard(
        title = exam.title,
        onClick = onClick,
        meta = stringResource(R.string.exam_list_meta, exam.classRef?.name.orEmpty(), formatDate(exam.examDate), exam.questionCount),
        dimmed = !exam.isOpen,
    ) {
        StatusTag(stringResource(R.string.graded_of, graded, present), TagTone.Neutral)
        if (review > 0) StatusTag(stringResource(R.string.needs_review_count, review), TagTone.Gold)
        KeyStatusTag(exam)
    }
}
