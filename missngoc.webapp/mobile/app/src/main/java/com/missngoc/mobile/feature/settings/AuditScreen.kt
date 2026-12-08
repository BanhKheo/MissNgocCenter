package com.missngoc.mobile.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.components.AdaptiveList
import com.missngoc.mobile.core.designsystem.components.Banner
import com.missngoc.mobile.core.designsystem.components.BannerTone
import com.missngoc.mobile.core.designsystem.components.ListCard
import com.missngoc.mobile.core.designsystem.components.MissNgocTopBar
import com.missngoc.mobile.core.designsystem.components.RefreshBox
import com.missngoc.mobile.core.designsystem.components.SearchField
import com.missngoc.mobile.core.designsystem.components.SecondaryButton
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme
import com.missngoc.mobile.core.util.formatDateTime
import com.missngoc.mobile.data.remote.AuditLogDto
import com.missngoc.mobile.data.remote.auditDetail
import com.missngoc.mobile.feature.common.ListStatus
import com.missngoc.mobile.feature.common.ListTexts

data class AuditActions(
    val keyword: (String) -> Unit = {},
    val search: () -> Unit = {},
    val clear: () -> Unit = {},
    val refresh: () -> Unit = {},
    val loadMore: () -> Unit = {},
    val toggle: (String) -> Unit = {},
)

/**
 * Nhật ký thao tác (UI-SCREENS.md section 22): 50 a page with "Xem thêm", as the web's table; the keyboard's search key
 * filters by thao tác. A card opens to show trước / sau as the web's expanded row.
 */
@Composable
fun AuditContent(state: AuditUiState, actions: AuditActions, onBack: () -> Unit) {
    val page = state.page
    Column(Modifier.fillMaxSize()) {
        MissNgocTopBar(stringResource(R.string.title_audit), onBack = onBack)
        RefreshBox(page.refreshing, actions.refresh, Modifier.fillMaxSize()) {
            AdaptiveList(
                items = page.items,
                key = { it.id },
                loadingMore = page.loadingMore,
                header = {
                    Column(verticalArrangement = Arrangement.spacedBy(Dimens.space8)) {
                        SearchField(
                            state.keyword,
                            { text -> actions.keyword(text); if (text.isEmpty()) actions.clear() },
                            stringResource(R.string.audit_search),
                            onSearch = actions.search,
                        )
                        ListStatus(
                            page = page,
                            filtered = state.keyword.isNotBlank(),
                            texts = ListTexts(
                                loadFailed = R.string.audit_load_failed,
                                refreshFailed = R.string.audit_refresh_failed,
                                loading = R.string.audit_loading,
                                noMatch = R.string.audit_no_match,
                                empty = R.string.audit_empty,
                            ),
                            onRetry = actions.refresh,
                            onClear = actions.clear,
                        )
                    }
                },
                footer = when {
                    page.moreError != null -> {
                        { Banner(stringResource(R.string.load_more_failed, page.moreError), BannerTone.Warning, actionLabel = stringResource(R.string.retry), onAction = actions.loadMore) }
                    }
                    page.hasMore && !page.loadingMore -> {
                        { SecondaryButton(stringResource(R.string.audit_more, page.total - page.items.size), actions.loadMore, Modifier.fillMaxWidth()) }
                    }
                    else -> null
                },
            ) { row -> AuditCard(row, row.id in state.expanded, actions) }
        }
    }
}

/** Thời gian (with seconds), Người làm, Thao tác and Đối tượng; open, the change as JSON. */
@Composable
private fun AuditCard(row: AuditLogDto, open: Boolean, actions: AuditActions) {
    val colors = MissNgocTheme.colors
    Column {
        ListCard(
            title = actionLabel(row.action),
            onClick = { actions.toggle(row.id) },
            meta = listOf(
                formatDateTime(row.at, withSeconds = true),
                actorLabel(row),
                stringResource(R.string.audit_entity, entityLabel(row)),
            ).joinToString("\n"),
        )
        if (open) {
            Text(
                auditDetail(row),
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = colors.text,
                softWrap = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = Dimens.space4)
                    .clip(MissNgocTheme.shapes.card)
                    .background(colors.tableHead)
                    .horizontalScroll(rememberScrollState())
                    .padding(Dimens.space12),
            )
        }
    }
}

@Composable
fun AuditScreen(viewModel: AuditViewModel, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    AuditContent(
        state,
        AuditActions(
            keyword = viewModel::setKeyword,
            search = viewModel::search,
            clear = viewModel::clear,
            refresh = viewModel::refresh,
            loadMore = viewModel::loadMore,
            toggle = viewModel::toggle,
        ),
        onBack = onBack,
    )
}
