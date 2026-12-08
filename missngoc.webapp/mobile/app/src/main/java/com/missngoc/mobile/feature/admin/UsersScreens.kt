package com.missngoc.mobile.feature.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.components.AdaptiveList
import com.missngoc.mobile.core.designsystem.components.Banner
import com.missngoc.mobile.core.designsystem.components.BannerTone
import com.missngoc.mobile.core.designsystem.components.Choice
import com.missngoc.mobile.core.designsystem.components.ConfirmDialog
import com.missngoc.mobile.core.designsystem.components.FieldHint
import com.missngoc.mobile.core.designsystem.components.FormScaffold
import com.missngoc.mobile.core.designsystem.components.LabeledField
import com.missngoc.mobile.core.designsystem.components.ListCard
import com.missngoc.mobile.core.designsystem.components.LocalMessenger
import com.missngoc.mobile.core.designsystem.components.MenuAction
import com.missngoc.mobile.core.designsystem.components.MissNgocTextButton
import com.missngoc.mobile.core.designsystem.components.MissNgocTopBar
import com.missngoc.mobile.core.designsystem.components.OverflowMenu
import com.missngoc.mobile.core.designsystem.components.PrimaryButton
import com.missngoc.mobile.core.designsystem.components.RefreshBox
import com.missngoc.mobile.core.designsystem.components.SearchField
import com.missngoc.mobile.core.designsystem.components.SecondaryButton
import com.missngoc.mobile.core.designsystem.components.SecureDialog
import com.missngoc.mobile.core.designsystem.components.SelectField
import com.missngoc.mobile.core.designsystem.components.StatusTag
import com.missngoc.mobile.core.designsystem.components.TagTone
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme
import com.missngoc.mobile.core.util.formatDateTime
import com.missngoc.mobile.data.remote.UserRowDto
import com.missngoc.mobile.feature.common.ListStatus
import com.missngoc.mobile.feature.common.ListTexts
import com.missngoc.mobile.feature.common.copyText

// ───── Quản lý nhân sự (UI-SCREENS.md section 22) ─────

data class UsersActions(
    val search: (String) -> Unit = {},
    val clear: () -> Unit = {},
    val refresh: () -> Unit = {},
    val loadMore: () -> Unit = {},
    val add: () -> Unit = {},
    val edit: (UserRowDto) -> Unit = {},
    val reset: (UserRowDto) -> Unit = {},
    val lock: (UserRowDto) -> Unit = {},
    val unlock: (UserRowDto) -> Unit = {},
)

@Composable
fun UsersContent(state: UsersUiState, actions: UsersActions, onBack: (() -> Unit)?) {
    val page = state.page
    Column(Modifier.fillMaxSize()) {
        MissNgocTopBar(stringResource(R.string.title_users), onBack = onBack)
        RefreshBox(page.refreshing, actions.refresh, Modifier.fillMaxSize()) {
            AdaptiveList(
                items = page.items,
                key = { it.id },
                loadingMore = page.loadingMore,
                onNearEnd = actions.loadMore,
                header = {
                    Column(verticalArrangement = Arrangement.spacedBy(Dimens.space8)) {
                        PrimaryButton(stringResource(R.string.user_add), actions.add, icon = R.drawable.ic_user_add)
                        SearchField(state.text, actions.search, stringResource(R.string.user_search))
                        ListStatus(
                            page = page,
                            filtered = state.keyword.isNotEmpty(),
                            texts = ListTexts(
                                loadFailed = R.string.user_load_failed,
                                refreshFailed = R.string.user_refresh_failed,
                                loading = R.string.user_loading,
                                noMatch = R.string.user_no_match,
                                empty = R.string.user_empty,
                            ),
                            onRetry = actions.refresh,
                            onClear = actions.clear,
                        )
                    }
                },
                footer = page.moreError?.let { error ->
                    { Banner(stringResource(R.string.load_more_failed, error), BannerTone.Warning, actionLabel = stringResource(R.string.retry), onAction = actions.loadMore) }
                },
            ) { user -> UserCard(user, state.meId, actions) }
        }
    }
}

/** Họ tên ("Bạn"), username and role, status, last login; menu Sửa, Đặt lại mật khẩu, Khoá / Mở khoá. */
@Composable
private fun UserCard(user: UserRowDto, meId: String?, actions: UsersActions) {
    val me = user.id == meId
    val status = userStatus(user)
    val lastLogin = formatDateTime(user.lastLoginAt).ifEmpty { "—" }
    val menuActions = buildList {
        add(MenuAction(stringResource(R.string.edit), R.drawable.ic_edit) { actions.edit(user) })
        add(MenuAction(stringResource(R.string.user_reset), R.drawable.ic_key) { actions.reset(user) })
        if (canLock(meId, user)) add(MenuAction(stringResource(R.string.user_lock), R.drawable.ic_lock, danger = true) { actions.lock(user) })
        if (canUnlock(meId, user)) add(MenuAction(stringResource(R.string.user_unlock), R.drawable.ic_undo) { actions.unlock(user) })
    }
    ListCard(
        title = user.fullName,
        onClick = null,
        meta = "${user.username}\n${stringResource(R.string.user_last_login, lastLogin)}",
        dimmed = status == UserStatus.Banned,
        menu = { OverflowMenu(stringResource(R.string.row_actions, user.username), menuActions) },
    ) {
        if (me) StatusTag(stringResource(R.string.user_you), TagTone.Neutral)
        StatusTag(user.role.name, roleTone(user.role.name))
        StatusTag(stringResource(status.label), status.tone)
    }
}

@Composable
fun UsersScreen(
    viewModel: UsersViewModel,
    onBack: (() -> Unit)?,
    onAdd: () -> Unit,
    onEdit: (UserRowDto) -> Unit,
    onReset: (UserRowDto) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val messenger = LocalMessenger.current
    val context = LocalContext.current
    LaunchedEffect(viewModel) { viewModel.events.collect { messenger?.show(it.resolve(context)) } }
    state.confirmLock?.let { u ->
        ConfirmDialog(
            title = stringResource(R.string.user_lock_title, u.username),
            text = stringResource(R.string.user_lock_text),
            confirmLabel = stringResource(R.string.user_lock),
            onConfirm = viewModel::confirmLock,
            onDismiss = viewModel::dismissLock,
            destructive = true,
        )
    }
    UsersContent(
        state,
        UsersActions(
            search = viewModel::search,
            clear = viewModel::clearSearch,
            refresh = viewModel::refresh,
            loadMore = viewModel::loadMore,
            add = onAdd,
            edit = onEdit,
            reset = onReset,
            lock = viewModel::askLock,
            unlock = viewModel::unlock,
        ),
        onBack,
    )
}

// ───── Cấp tài khoản / Sửa tài khoản / Đặt lại mật khẩu ─────

data class UserFormActions(
    val username: (String) -> Unit = {},
    val fullName: (String) -> Unit = {},
    val role: (String) -> Unit = {},
    val password: (String) -> Unit = {},
    val random: () -> Unit = {},
    val copy: () -> Unit = {},
    val save: () -> Unit = {},
)

@Composable
fun UserFormContent(state: UserFormUiState, actions: UserFormActions, onClose: () -> Unit, onDone: () -> Unit) {
    val title = when (state.mode) {
        UserFormMode.Create -> stringResource(R.string.user_create_title)
        UserFormMode.Edit -> stringResource(R.string.user_edit_title, state.target)
        UserFormMode.Reset -> stringResource(R.string.user_reset_title, state.target)
    }
    val saveLabel = when (state.mode) {
        UserFormMode.Create -> stringResource(R.string.create)
        UserFormMode.Edit -> stringResource(R.string.save)
        UserFormMode.Reset -> stringResource(R.string.user_reset_action)
    }
    FormScaffold(title = title, onClose = onClose, onSave = actions.save, saving = state.saving, error = state.error, saveLabel = saveLabel) {
        if (state.mode == UserFormMode.Create) {
            LabeledField(
                value = state.username,
                onValueChange = actions.username,
                label = stringResource(R.string.user_username),
                error = state.usernameError?.let { stringResource(it) },
                hint = stringResource(R.string.user_username_hint),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
            )
        }
        if (state.mode != UserFormMode.Reset) {
            LabeledField(
                value = state.fullName,
                onValueChange = actions.fullName,
                label = stringResource(R.string.user_full_name),
                error = state.fullNameError?.let { stringResource(it) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
            )
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.space4)) {
                SelectField(
                    label = stringResource(R.string.user_role),
                    choices = state.roles.map { Choice(it.id, it.label) },
                    selected = state.roleId,
                    onSelect = actions.role,
                    placeholder = stringResource(R.string.user_role_placeholder),
                )
                state.roleError?.let { Text(stringResource(it), style = MaterialTheme.typography.bodySmall, color = MissNgocTheme.colors.danger) }
                if (state.mode == UserFormMode.Edit) FieldHint(stringResource(R.string.user_role_hint))
            }
        }
        if (state.mode != UserFormMode.Edit) {
            LabeledField(
                value = state.password,
                onValueChange = actions.password,
                label = stringResource(if (state.mode == UserFormMode.Create) R.string.user_temp_password else R.string.user_new_password),
                error = state.passwordError?.let { stringResource(it) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, keyboardType = KeyboardType.Password),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.space8)) {
                SecondaryButton(stringResource(R.string.user_random), actions.random, Modifier.weight(1f), icon = R.drawable.ic_sync)
                if (state.mode == UserFormMode.Reset) SecondaryButton(stringResource(R.string.copy), actions.copy, Modifier.weight(1f))
            }
            if (state.mode == UserFormMode.Reset) FieldHint(stringResource(R.string.user_reset_note))
        }
    }
    state.done?.let { LoginDetailsDialog(it, onCopy = actions.copy, onClose = onDone) }
}

/** "Gửi thông tin đăng nhập cho người dùng": username, the password to copy; screenshots blocked. */
@Composable
fun LoginDetailsDialog(details: LoginDetails, onCopy: () -> Unit, onClose: () -> Unit) {
    val colors = MissNgocTheme.colors
    SecureDialog(
        title = stringResource(R.string.user_details_title),
        onDismiss = onClose,
        confirmButton = { MissNgocTextButton(stringResource(R.string.close), onClose) },
    ) {
        Text(
            buildAnnotatedString {
                append(stringResource(R.string.user_details_username))
                append(" ")
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(details.username) }
            },
            style = MaterialTheme.typography.bodyMedium,
            color = colors.text,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.space8)) {
            Text(
                buildAnnotatedString {
                    append(stringResource(R.string.user_details_password))
                    append(" ")
                    withStyle(SpanStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)) { append(details.password) }
                },
                style = MaterialTheme.typography.bodyMedium,
                color = colors.text,
                modifier = Modifier.weight(1f),
            )
            MissNgocTextButton(stringResource(R.string.copy), onCopy, icon = R.drawable.ic_file_text)
        }
        Text(stringResource(R.string.user_details_note), style = MaterialTheme.typography.bodySmall, color = colors.muted)
    }
}

@Composable
fun UserFormScreen(viewModel: UserFormViewModel, onClose: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val messenger = LocalMessenger.current
    val context = LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.events.collect {
            messenger?.show(it.message.resolve(context))
            onClose()
        }
    }
    val copy = {
        val password = state.done?.password ?: state.password
        if (copyText(context, context.getString(R.string.user_details_password), password)) messenger?.show(context.getString(R.string.copied))
    }
    UserFormContent(
        state,
        UserFormActions(viewModel::setUsername, viewModel::setFullName, viewModel::setRole, viewModel::setPassword, viewModel::newPassword, copy, viewModel::save),
        onClose = onClose,
        onDone = onClose,
    )
}
