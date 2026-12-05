package com.missngoc.mobile.feature.classes

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.components.AdaptiveList
import com.missngoc.mobile.core.designsystem.components.Banner
import com.missngoc.mobile.core.designsystem.components.BannerTone
import com.missngoc.mobile.core.designsystem.components.Choice
import com.missngoc.mobile.core.designsystem.components.FilterMenu
import com.missngoc.mobile.core.designsystem.components.FilterToggle
import com.missngoc.mobile.core.designsystem.components.ListCard
import com.missngoc.mobile.core.designsystem.components.MissNgocTopBar
import com.missngoc.mobile.core.designsystem.components.RefreshBox
import com.missngoc.mobile.core.designsystem.components.SearchField
import com.missngoc.mobile.core.designsystem.components.StatusTag
import com.missngoc.mobile.core.designsystem.components.TagTone
import com.missngoc.mobile.core.designsystem.isCompactWidth
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.util.formatSchedule
import com.missngoc.mobile.data.remote.ClassDto
import com.missngoc.mobile.feature.common.ListStatus
import com.missngoc.mobile.feature.common.ListTexts

/** Quản lý lớp học (UI-SCREENS.md section 9). Creating and archiving classes stays on the web for now. */
@Composable
fun ClassListScreen(viewModel: ClassListViewModel, onOpen: (String) -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ClassListContent(
        state = state,
        onSearch = viewModel::search,
        onTeacher = viewModel::setTeacher,
        onStatus = viewModel::setStatus,
        onTodayOnly = viewModel::setTodayOnly,
        onClear = viewModel::clearFilters,
        onRefresh = viewModel::refresh,
        onLoadMore = viewModel::loadMore,
        onOpen = onOpen,
    )
}

@Composable
fun ClassListContent(
    state: ClassListUiState,
    onSearch: (String) -> Unit,
    onTeacher: (String?) -> Unit,
    onStatus: (String?) -> Unit,
    onTodayOnly: (Boolean) -> Unit,
    onClear: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onOpen: (String) -> Unit,
) {
    val page = state.page
    Column(Modifier.fillMaxSize()) {
        MissNgocTopBar(stringResource(R.string.title_classes))
        RefreshBox(page.refreshing, onRefresh, Modifier.fillMaxSize()) {
            AdaptiveList(
                items = page.items,
                key = { it.id },
                loadingMore = page.loadingMore,
                onNearEnd = onLoadMore,
                header = {
                    Column(verticalArrangement = Arrangement.spacedBy(Dimens.space8)) {
                        Filters(state, onSearch, onTeacher, onStatus, onTodayOnly)
                        ListStatus(
                            page = page,
                            filtered = state.filtered,
                            texts = ListTexts(
                                loadFailed = R.string.load_failed_classes,
                                refreshFailed = R.string.refresh_failed_classes,
                                loading = R.string.loading_classes,
                                noMatch = R.string.no_matching_classes,
                                empty = R.string.no_classes,
                            ),
                            onRetry = onRefresh,
                            onClear = onClear,
                        )
                    }
                },
                footer = page.moreError?.let { error ->
                    {
                        Banner(stringResource(R.string.load_more_failed, error), BannerTone.Warning, actionLabel = stringResource(R.string.retry), onAction = onLoadMore)
                    }
                },
            ) { item -> ClassCard(item) { onOpen(item.id) } }
        }
    }
}

@Composable
private fun Filters(
    state: ClassListUiState,
    onSearch: (String) -> Unit,
    onTeacher: (String?) -> Unit,
    onStatus: (String?) -> Unit,
    onTodayOnly: (Boolean) -> Unit,
) {
    val search = @Composable { modifier: Modifier -> SearchField(state.text, onSearch, stringResource(R.string.class_search), modifier) }
    val filters = @Composable {
        if (state.canPickTeacher) {
            FilterMenu(
                label = stringResource(R.string.filter_teacher),
                choices = listOf(Choice<String?>(null, stringResource(R.string.all_teachers))) + state.teachers.map { Choice<String?>(it.id, it.label) },
                selected = state.filter.teacherId,
                onSelect = onTeacher,
                isDefault = state.filter.teacherId == null,
                searchable = true,
            )
        }
        FilterMenu(
            label = stringResource(R.string.filter_status),
            choices = listOf(
                Choice<String?>(null, stringResource(R.string.all_statuses)),
                Choice<String?>("ACTIVE", stringResource(R.string.class_active)),
                Choice<String?>("ARCHIVED", stringResource(R.string.class_archived)),
            ),
            selected = state.filter.status,
            onSelect = onStatus,
            isDefault = state.filter.status == null,
        )
        FilterToggle(stringResource(R.string.today_only), state.filter.todayOnly, onTodayOnly, icon = R.drawable.ic_calendar)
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
private fun ClassCard(c: ClassDto, onClick: () -> Unit) {
    val owner = listOfNotNull(c.code, c.teacher?.fullName).joinToString(" · ").ifEmpty { stringResource(R.string.no_teacher) }
    val schedule = formatSchedule(c.scheduleDays, c.scheduleStart, c.scheduleEnd)
    ListCard(
        title = c.name,
        onClick = onClick,
        meta = if (schedule.isEmpty()) owner else "$owner\n$schedule",
        dimmed = c.status != "ACTIVE",
    ) {
        if (c.status == "ACTIVE") StatusTag(stringResource(R.string.class_active), TagTone.Green)
        else StatusTag(stringResource(R.string.class_archived), TagTone.Blue)
        StatusTag(stringResource(R.string.student_count, c.studentCount), TagTone.Neutral)
    }
}

