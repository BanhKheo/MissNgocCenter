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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import com.missngoc.mobile.core.designsystem.components.ConfirmDialog
import com.missngoc.mobile.core.designsystem.components.LocalMessenger
import com.missngoc.mobile.core.designsystem.components.MenuAction
import com.missngoc.mobile.core.designsystem.components.OverflowMenu
import com.missngoc.mobile.core.designsystem.components.PrimaryButton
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

/** Quản lý lớp học (UI-SCREENS.md section 9). */
@Composable
fun ClassListScreen(viewModel: ClassListViewModel, onOpen: (String) -> Unit, onAdd: () -> Unit = {}) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val messenger = LocalMessenger.current
    val context = LocalContext.current
    LaunchedEffect(viewModel) { viewModel.events.collect { messenger?.show(it.resolve(context)) } }
    state.confirmArchive?.let { c ->
        ConfirmDialog(
            title = stringResource(R.string.class_archive_title, c.name),
            text = stringResource(R.string.class_archive_text),
            confirmLabel = stringResource(R.string.archive),
            onConfirm = viewModel::confirmArchive,
            onDismiss = viewModel::dismissArchive,
            destructive = true,
        )
    }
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
        onAdd = onAdd,
        onArchive = viewModel::askArchive,
        onReopen = viewModel::reopen,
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
    onAdd: () -> Unit = {},
    onArchive: (ClassDto) -> Unit = {},
    onReopen: (ClassDto) -> Unit = {},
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
                        if (state.canEdit) PrimaryButton(stringResource(R.string.add_class), onAdd, icon = R.drawable.ic_plus)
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
            ) { item ->
                val menu: (@Composable () -> Unit)? = if (state.canEdit) {
                    {
                        val active = item.status == "ACTIVE"
                        OverflowMenu(
                            stringResource(R.string.row_actions, item.name),
                            listOf(
                                if (active) MenuAction(stringResource(R.string.archive_class), R.drawable.ic_delete, danger = true) { onArchive(item) }
                                else MenuAction(stringResource(R.string.reopen_class), R.drawable.ic_undo) { onReopen(item) },
                            ),
                        )
                    }
                } else null
                ClassCard(item, menu) { onOpen(item.id) }
            }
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
private fun ClassCard(c: ClassDto, menu: (@Composable () -> Unit)?, onClick: () -> Unit) {
    val owner = listOfNotNull(c.code, c.teacher?.fullName).joinToString(" · ").ifEmpty { stringResource(R.string.no_teacher) }
    val schedule = formatSchedule(c.scheduleDays, c.scheduleStart, c.scheduleEnd)
    ListCard(
        title = c.name,
        onClick = onClick,
        meta = if (schedule.isEmpty()) owner else "$owner\n$schedule",
        dimmed = c.status != "ACTIVE",
        menu = menu,
    ) {
        if (c.status == "ACTIVE") StatusTag(stringResource(R.string.class_active), TagTone.Green)
        else StatusTag(stringResource(R.string.class_archived), TagTone.Blue)
        StatusTag(stringResource(R.string.student_count, c.studentCount), TagTone.Neutral)
    }
}

