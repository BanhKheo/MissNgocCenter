package com.missngoc.mobile.feature.feedback

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.components.AdaptiveList
import com.missngoc.mobile.core.designsystem.components.Banner
import com.missngoc.mobile.core.designsystem.components.BannerTone
import com.missngoc.mobile.core.designsystem.components.Choice
import com.missngoc.mobile.core.designsystem.components.EmptyState
import com.missngoc.mobile.core.designsystem.components.FieldGroup
import com.missngoc.mobile.core.designsystem.components.FieldHint
import com.missngoc.mobile.core.designsystem.components.FilterMenu
import com.missngoc.mobile.core.designsystem.components.FormScaffold
import com.missngoc.mobile.core.designsystem.components.LabeledField
import com.missngoc.mobile.core.designsystem.components.ListCard
import com.missngoc.mobile.core.designsystem.components.LoadingCards
import com.missngoc.mobile.core.designsystem.components.LocalFabSpace
import com.missngoc.mobile.core.designsystem.components.LocalMessenger
import com.missngoc.mobile.core.designsystem.components.MissNgocTabs
import com.missngoc.mobile.core.designsystem.components.MissNgocTopBar
import com.missngoc.mobile.core.designsystem.components.PhotoThumb
import com.missngoc.mobile.core.designsystem.components.PhotoViewer
import com.missngoc.mobile.core.designsystem.components.PrimaryButton
import com.missngoc.mobile.core.designsystem.components.RefreshBox
import com.missngoc.mobile.core.designsystem.components.SearchField
import com.missngoc.mobile.core.designsystem.components.SecondaryButton
import com.missngoc.mobile.core.designsystem.components.SegmentedChoice
import com.missngoc.mobile.core.designsystem.components.SelectField
import com.missngoc.mobile.core.designsystem.components.StatusTag
import com.missngoc.mobile.core.designsystem.components.TagTone
import com.missngoc.mobile.core.designsystem.isCompactWidth
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme
import com.missngoc.mobile.core.util.formatDateTime
import com.missngoc.mobile.data.remote.FeedbackDetailDto
import com.missngoc.mobile.data.remote.FeedbackReplyDto
import com.missngoc.mobile.data.remote.FeedbackRowDto
import com.missngoc.mobile.data.remote.PickedFile
import com.missngoc.mobile.feature.common.ListStatus
import com.missngoc.mobile.feature.common.ListTexts
import com.missngoc.mobile.feature.common.rememberPhotoPicker

/** Góp ý & báo lỗi (UI-SCREENS.md section 20). */
data class FeedbackListActions(
    val scope: (FeedbackScope) -> Unit = {},
    val text: (String) -> Unit = {},
    val search: () -> Unit = {},
    val status: (String?) -> Unit = {},
    val type: (String?) -> Unit = {},
    val clear: () -> Unit = {},
    val refresh: () -> Unit = {},
    val loadMore: () -> Unit = {},
    val open: (String) -> Unit = {},
    val create: () -> Unit = {},
)

/**
 * The list; on a wide window the open feedback shows beside it in [detail] (null on a phone, where a tap opens
 * its own screen).
 */
@Composable
fun FeedbackListContent(
    state: FeedbackListUiState,
    actions: FeedbackListActions,
    onBack: (() -> Unit)?,
    detail: (@Composable (String) -> Unit)? = null,
) {
    Column(Modifier.fillMaxSize()) {
        MissNgocTopBar(stringResource(R.string.title_feedback), onBack = onBack)
        val list = @Composable { modifier: Modifier -> FeedbackList(state, actions, modifier) }
        if (detail == null) {
            list(Modifier.fillMaxSize())
        } else {
            Row(Modifier.fillMaxSize()) {
                list(Modifier.widthIn(max = 420.dp).weight(1f).fillMaxHeight())
                VerticalDivider(color = MissNgocTheme.colors.divider)
                Box(Modifier.weight(1.2f).fillMaxHeight()) {
                    val id = state.selectedId
                    if (id != null) detail(id) else EmptyState(stringResource(R.string.fb_pick_one))
                }
            }
        }
    }
}

@Composable
private fun FeedbackList(state: FeedbackListUiState, actions: FeedbackListActions, modifier: Modifier) {
    val page = state.page
    RefreshBox(page.refreshing, actions.refresh, modifier) {
        AdaptiveList(
            items = page.items,
            key = { it.id },
            loadingMore = page.loadingMore,
            onNearEnd = actions.loadMore,
            header = {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.space8)) {
                    PrimaryButton(stringResource(R.string.fb_add), actions.create, icon = R.drawable.ic_plus)
                    MissNgocTabs(
                        titles = listOf(
                            if (state.unread > 0) stringResource(R.string.fb_tab_mine_unread) else stringResource(R.string.fb_tab_mine),
                            stringResource(R.string.fb_tab_all),
                        ),
                        selected = state.scope.ordinal,
                        onSelect = { actions.scope(FeedbackScope.entries[it]) },
                    )
                    SearchField(state.text, actions.text, stringResource(R.string.fb_search), onSearch = actions.search)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Dimens.space8)) {
                        FilterMenu(
                            label = stringResource(R.string.filter_status),
                            choices = listOf(Choice<String?>(null, stringResource(R.string.fb_all_statuses))) +
                                FEEDBACK_STATUS_LABEL.map { (k, v) -> Choice<String?>(k, v) },
                            selected = state.filter.status,
                            onSelect = actions.status,
                            isDefault = state.filter.status == null,
                        )
                        FilterMenu(
                            label = stringResource(R.string.fb_filter_type),
                            choices = listOf(Choice<String?>(null, stringResource(R.string.fb_all_types))) +
                                FEEDBACK_TYPE_LABEL.map { (k, v) -> Choice<String?>(k, v) },
                            selected = state.filter.type,
                            onSelect = actions.type,
                            isDefault = state.filter.type == null,
                        )
                    }
                    ListStatus(
                        page = page,
                        filtered = state.filtered,
                        texts = ListTexts(
                            loadFailed = R.string.fb_load_failed,
                            refreshFailed = R.string.fb_refresh_failed,
                            loading = R.string.fb_loading,
                            noMatch = R.string.fb_no_match,
                            empty = feedbackEmptyText(state.scope),
                        ),
                        onRetry = actions.refresh,
                        onClear = actions.clear,
                    )
                }
            },
            footer = page.moreError?.let { error ->
                { Banner(stringResource(R.string.load_more_failed, error), BannerTone.Warning, actionLabel = stringResource(R.string.retry), onAction = actions.loadMore) }
            },
        ) { row ->
            FeedbackCard(row, showAuthor = state.scope == FeedbackScope.All, selected = row.id == state.selectedId) { actions.open(row.id) }
        }
    }
}

/** Unread dot ("Có phản hồi mới") and title; author on Cả trung tâm, time; type and status, photo icon. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FeedbackCard(row: FeedbackRowDto, showAuthor: Boolean, selected: Boolean, onClick: () -> Unit) {
    val colors = MissNgocTheme.colors
    val time = formatDateTime(row.createdAt)
    val unreadLabel = stringResource(R.string.fb_unread)
    ListCard(
        title = if (row.unread) "● ${row.title}" else row.title,
        onClick = onClick,
        meta = if (showAuthor) "${row.author.fullName} · $time" else time,
        modifier = Modifier
            .then(if (selected) Modifier.border(2.dp, colors.primary, MissNgocTheme.shapes.panel) else Modifier)
            .semantics(mergeDescendants = false) { if (row.unread) contentDescription = "$unreadLabel, ${row.title}" },
    ) {
        StatusTag(feedbackTypeLabel(row.type), TagTone.Neutral)
        StatusTag(feedbackStatusLabel(row.status), feedbackStatusTone(row.status))
        if (row.imageCount > 0) {
            Icon(
                painterResource(R.drawable.ic_picture), stringResource(R.string.fb_has_photos),
                Modifier.size(Dimens.fieldIcon).align(Alignment.CenterVertically), tint = colors.muted,
            )
        }
    }
}

// ───── Chi tiết ─────

data class FeedbackDetailActions(
    val retry: () -> Unit = {},
    val reply: (String) -> Unit = {},
    val send: () -> Unit = {},
    val status: (String) -> Unit = {},
)

/** [onBack] null inside the wide list's pane, where the title is the feedback's. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FeedbackDetailContent(state: FeedbackDetailUiState, actions: FeedbackDetailActions, onBack: (() -> Unit)?) {
    val colors = MissNgocTheme.colors
    val f = state.detail
    var viewing by rememberSaveable { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().imePadding()) {
        MissNgocTopBar(f?.title ?: stringResource(R.string.fb_item), onBack = onBack)
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .padding(Dimens.screenPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.space12),
        ) {
            when {
                f == null && state.error != null ->
                    Banner(stringResource(R.string.fb_item_load_failed, state.error), BannerTone.Error, actionLabel = stringResource(R.string.retry), onAction = actions.retry)
                f == null -> LoadingCards(stringResource(R.string.fb_item_loading), count = 2)
                else -> DetailBody(f, state, actions) { viewing = it }
            }
        }
        if (f != null && f.canReply) ReplyBox(state, actions)
    }
    viewing?.let { id -> PhotoViewer(feedbackImageUrl(id)) { viewing = null } }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailBody(f: FeedbackDetailDto, state: FeedbackDetailUiState, actions: FeedbackDetailActions, onView: (String) -> Unit) {
    val colors = MissNgocTheme.colors
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.space8), verticalArrangement = Arrangement.spacedBy(Dimens.space4)) {
        StatusTag(feedbackTypeLabel(f.type), TagTone.Neutral)
        StatusTag(feedbackStatusLabel(f.status), feedbackStatusTone(f.status))
        Text("${f.author.fullName} · ${formatDateTime(f.createdAt)}", style = MaterialTheme.typography.bodySmall, color = colors.muted, modifier = Modifier.align(Alignment.CenterVertically))
    }
    if (state.canAdmin) {
        SelectField(
            label = stringResource(R.string.fb_status_label),
            choices = FEEDBACK_STATUS_LABEL.map { (k, v) -> Choice(k, v) },
            selected = f.status,
            onSelect = actions.status,
            enabled = !state.statusSaving,
        )
    }
    Text(f.content, style = MaterialTheme.typography.bodyMedium, color = colors.text)
    if (f.images.isNotEmpty()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.space8), verticalArrangement = Arrangement.spacedBy(Dimens.space8)) {
            f.images.forEach { img -> PhotoThumb(feedbackImageUrl(img.id), Modifier.size(width = 96.dp, height = 110.dp)) { onView(img.id) } }
        }
    }
    Text(
        stringResource(R.string.fb_replies, f.replies.size),
        style = MaterialTheme.typography.titleSmall,
        color = colors.heading,
        modifier = Modifier.padding(top = Dimens.space8).semantics { heading() },
    )
    if (f.replies.isEmpty()) Text(stringResource(R.string.fb_no_replies), style = MaterialTheme.typography.bodyMedium, color = colors.muted)
    f.replies.forEach { r -> ReplyBubble(r, mine = r.author.id == state.meId) }
}

/** My own replies on the right; "Quản trị" on replies not from the feedback's author. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReplyBubble(r: FeedbackReplyDto, mine: Boolean) {
    val colors = MissNgocTheme.colors
    Box(Modifier.fillMaxWidth(), contentAlignment = if (mine) Alignment.CenterEnd else Alignment.CenterStart) {
        Column(
            Modifier
                .fillMaxWidth(0.88f)
                .clip(MissNgocTheme.shapes.panel)
                .background(if (mine) colors.primarySoft else colors.surface)
                .border(1.dp, colors.divider, MissNgocTheme.shapes.panel)
                .padding(Dimens.space12)
                .semantics(mergeDescendants = true) { },
            verticalArrangement = Arrangement.spacedBy(Dimens.space4),
        ) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.space8), verticalArrangement = Arrangement.spacedBy(Dimens.space4)) {
                Text(r.author.fullName, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.heading)
                if (isAdminReply(r)) StatusTag(stringResource(R.string.fb_admin), TagTone.Blue)
                Text(formatDateTime(r.createdAt), style = MaterialTheme.typography.bodySmall, color = colors.muted, modifier = Modifier.align(Alignment.CenterVertically))
            }
            Text(r.content, style = MaterialTheme.typography.bodyMedium, color = colors.text)
        }
    }
}

@Composable
private fun ReplyBox(state: FeedbackDetailUiState, actions: FeedbackDetailActions) {
    val colors = MissNgocTheme.colors
    Column(Modifier.fillMaxWidth().background(colors.surface)) {
        HorizontalDivider(color = colors.border)
        Row(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                .padding(horizontal = Dimens.space16, vertical = Dimens.space8),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(Dimens.space8),
        ) {
            LabeledField(
                value = state.reply,
                onValueChange = actions.reply,
                label = stringResource(R.string.fb_reply_label),
                modifier = Modifier.weight(1f),
                hint = if (state.canAdmin) stringResource(R.string.fb_reply_admin) else stringResource(R.string.fb_reply_more),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
            PrimaryButton(
                stringResource(R.string.send), actions.send, enabled = state.reply.isNotBlank(), loading = state.sending,
                icon = R.drawable.ic_right,
            )
        }
    }
}

/** A feedback photo; it needs the token, which the shell's photo loader adds. */
fun feedbackImageUrl(imageId: String): String = "${com.missngoc.mobile.BuildConfig.API_BASE_URL}feedback-images/$imageId/file"

// ───── Gửi góp ý / báo lỗi ─────

data class FeedbackFormActions(
    val type: (String) -> Unit = {},
    val title: (String) -> Unit = {},
    val content: (String) -> Unit = {},
    val addPhotos: (List<PickedFile>) -> Unit = {},
    val removePhoto: (PickedFile) -> Unit = {},
    val send: () -> Unit = {},
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FeedbackFormContent(state: FeedbackFormUiState, actions: FeedbackFormActions, onClose: () -> Unit, onPickPhotos: () -> Unit) {
    val colors = MissNgocTheme.colors
    FormScaffold(
        title = stringResource(R.string.fb_form_title),
        onClose = onClose,
        onSave = actions.send,
        saving = state.saving,
        error = state.error,
        saveLabel = stringResource(R.string.send),
    ) {
        FieldGroup(stringResource(R.string.fb_type)) {
            SegmentedChoice(FEEDBACK_TYPE_LABEL.map { (k, v) -> Choice(k, v) }, state.type, actions.type, enabled = !state.saving)
        }
        LabeledField(
            value = state.title,
            onValueChange = actions.title,
            label = stringResource(R.string.fb_title),
            error = state.titleError?.let { stringResource(it) },
            hint = stringResource(R.string.fb_title_placeholder),
            enabled = !state.saving,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
        )
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.space4)) {
            LabeledField(
                value = state.content,
                onValueChange = actions.content,
                label = stringResource(R.string.fb_content),
                error = state.contentError?.let { stringResource(it) },
                hint = stringResource(R.string.fb_content_placeholder),
                enabled = !state.saving,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
            FieldHint(stringResource(R.string.fb_count, state.content.length, FeedbackLimits.CONTENT_MAX))
        }
        FieldGroup(stringResource(R.string.fb_photos, FeedbackLimits.MAX_IMAGES)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.space8), verticalArrangement = Arrangement.spacedBy(Dimens.space8)) {
                state.photos.forEach { photo ->
                    Box {
                        PhotoThumb(photo.uri, Modifier.size(88.dp))
                        IconButton(
                            onClick = { actions.removePhoto(photo) },
                            enabled = !state.saving,
                            modifier = Modifier.align(Alignment.TopEnd).size(Dimens.minTouch),
                        ) {
                            Box(Modifier.size(24.dp).clip(CircleShape).background(colors.surface), contentAlignment = Alignment.Center) {
                                Icon(painterResource(R.drawable.ic_close), stringResource(R.string.fb_remove_photo, photo.name), Modifier.size(Dimens.fieldIcon), tint = colors.text)
                            }
                        }
                    }
                }
            }
            if (state.canAddPhoto) {
                Spacer(Modifier.size(Dimens.space8))
                SecondaryButton(stringResource(R.string.fb_add_photo), onPickPhotos, enabled = !state.saving, icon = R.drawable.ic_picture)
            }
        }
    }
}

@Composable
fun FeedbackFormScreen(viewModel: FeedbackFormViewModel, onClose: () -> Unit, onSent: (String) -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val messenger = LocalMessenger.current
    val context = LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.events.collect {
            messenger?.show(it.message.resolve(context), long = true)
            onSent(it.id)
        }
    }
    val pick = rememberPhotoPicker(FeedbackLimits.MAX_IMAGES - state.photos.size, viewModel::addPhotos)
    FeedbackFormContent(
        state,
        FeedbackFormActions(viewModel::setType, viewModel::setTitle, viewModel::setContent, viewModel::addPhotos, viewModel::removePhoto, viewModel::send),
        onClose,
        onPickPhotos = pick,
    )
}

@Composable
fun FeedbackDetailScreen(viewModel: FeedbackDetailViewModel, onBack: (() -> Unit)?) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val messenger = LocalMessenger.current
    val context = LocalContext.current
    LaunchedEffect(viewModel) { viewModel.events.collect { messenger?.show(it.resolve(context)) } }
    FeedbackDetailContent(state, FeedbackDetailActions(viewModel::load, viewModel::setReply, viewModel::send, viewModel::setStatus), onBack)
}

@Composable
fun FeedbackListScreen(
    viewModel: FeedbackListViewModel,
    onBack: (() -> Unit)?,
    onOpen: (String) -> Unit,
    onCreate: () -> Unit,
    detail: @Composable (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val wide = !isCompactWidth
    FeedbackListContent(
        state,
        FeedbackListActions(
            scope = viewModel::setScope,
            text = viewModel::setText,
            search = viewModel::search,
            status = viewModel::setStatus,
            type = viewModel::setType,
            clear = viewModel::clearFilters,
            refresh = viewModel::refresh,
            loadMore = viewModel::loadMore,
            open = { id -> viewModel.select(id); if (!wide) onOpen(id) },
            create = onCreate,
        ),
        onBack = onBack,
        detail = if (wide) detail else null,
    )
}
