package com.missngoc.mobile.feature.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.components.AdaptiveList
import com.missngoc.mobile.core.designsystem.components.Banner
import com.missngoc.mobile.core.designsystem.components.BannerTone
import com.missngoc.mobile.core.designsystem.components.CheckboxRow
import com.missngoc.mobile.core.designsystem.components.ConfirmDialog
import com.missngoc.mobile.core.designsystem.components.FieldHint
import com.missngoc.mobile.core.designsystem.components.FormScaffold
import com.missngoc.mobile.core.designsystem.components.LabeledField
import com.missngoc.mobile.core.designsystem.components.ListCard
import com.missngoc.mobile.core.designsystem.components.LoadingCards
import com.missngoc.mobile.core.designsystem.components.LocalMessenger
import com.missngoc.mobile.core.designsystem.components.MissNgocTopBar
import com.missngoc.mobile.core.designsystem.components.PrimaryButton
import com.missngoc.mobile.core.designsystem.components.RefreshBox
import com.missngoc.mobile.core.designsystem.components.SecondaryButton
import com.missngoc.mobile.core.designsystem.components.StatusTag
import com.missngoc.mobile.core.designsystem.components.TagTone
import com.missngoc.mobile.core.designsystem.components.DangerTextButton
import com.missngoc.mobile.core.designsystem.components.UnsavedGuard
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme
import com.missngoc.mobile.data.remote.PermissionGroupDto
import com.missngoc.mobile.data.remote.RoleRowDto

// ───── Vai trò và quyền (UI-SCREENS.md section 22) ─────

data class RolesActions(
    val refresh: () -> Unit = {},
    val create: () -> Unit = {},
    val open: (RoleRowDto) -> Unit = {},
    val delete: (RoleRowDto) -> Unit = {},
)

@Composable
fun RolesContent(state: RolesUiState, actions: RolesActions, onBack: (() -> Unit)?) {
    Column(Modifier.fillMaxSize()) {
        MissNgocTopBar(stringResource(R.string.title_roles), onBack = onBack)
        RefreshBox(state.refreshing, actions.refresh, Modifier.fillMaxSize()) {
            AdaptiveList(
                items = state.roles,
                key = { it.id },
                header = {
                    Column(verticalArrangement = Arrangement.spacedBy(Dimens.space8)) {
                        PrimaryButton(stringResource(R.string.role_create), actions.create, icon = R.drawable.ic_plus)
                        val error = state.error
                        when {
                            error != null && state.roles.isEmpty() ->
                                Banner(stringResource(R.string.role_load_failed, error), BannerTone.Error, actionLabel = stringResource(R.string.retry), onAction = actions.refresh)
                            error != null ->
                                Banner(stringResource(R.string.role_refresh_failed), BannerTone.Warning, actionLabel = stringResource(R.string.retry), onAction = actions.refresh)
                            state.loading && state.roles.isEmpty() -> LoadingCards(stringResource(R.string.role_loading))
                        }
                    }
                },
            ) { role -> RoleCard(role, actions) }
        }
    }
}

/** Name ("Mặc định"), description, permission chips (long press: what each allows), "N tài khoản". */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoleCard(role: RoleRowDto, actions: RolesActions) {
    val admin = role.name == ADMIN_ROLE
    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        ListCard(
            title = role.name,
            onClick = { actions.open(role) },
            meta = listOfNotNull(role.description?.takeIf { it.isNotBlank() }, stringResource(R.string.role_accounts, role.userCount)).joinToString("\n"),
        ) {
            if (role.isSystem) StatusTag(stringResource(R.string.role_default), TagTone.Neutral)
            role.permissions.forEach { PermissionChip(it) }
        }
        Row(Modifier.fillMaxWidth().padding(top = Dimens.space4), horizontalArrangement = Arrangement.spacedBy(Dimens.space8)) {
            SecondaryButton(
                stringResource(if (admin) R.string.role_view else R.string.role_edit),
                { actions.open(role) },
                Modifier.weight(1f),
                icon = if (admin) R.drawable.ic_eye else R.drawable.ic_edit,
            )
            if (!role.isSystem) {
                DangerTextButton(stringResource(R.string.role_delete), { actions.delete(role) }, icon = R.drawable.ic_delete)
            }
        }
    }
}

/** The code, as on the web; a long press (or TalkBack) gives what it allows. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PermissionChip(code: String) {
    val name = PERMISSION_NAMES[code]
    if (name == null) {
        StatusTag(code, TagTone.Cyan)
        return
    }
    TooltipBox(
        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
        tooltip = { PlainTooltip { Text(name) } },
        state = rememberTooltipState(),
    ) {
        StatusTag(code, TagTone.Cyan, Modifier.semantics { contentDescription = "$code, $name" })
    }
}

@Composable
fun RolesScreen(viewModel: RolesViewModel, onBack: (() -> Unit)?, onCreate: () -> Unit, onOpen: (RoleRowDto) -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val messenger = LocalMessenger.current
    val context = LocalContext.current
    LaunchedEffect(viewModel) { viewModel.events.collect { messenger?.show(it.resolve(context)) } }
    state.confirmDelete?.let { role ->
        ConfirmDialog(
            title = stringResource(R.string.role_delete_title, role.name),
            text = "",
            confirmLabel = stringResource(R.string.delete),
            onConfirm = viewModel::confirmDelete,
            onDismiss = viewModel::dismissDelete,
            destructive = true,
        )
    }
    RolesContent(state, RolesActions(viewModel::refresh, onCreate, onOpen, viewModel::askDelete), onBack)
}

// ───── Quyền của vai trò / Tạo vai trò ─────

data class RoleMatrixActions(
    val name: (String) -> Unit = {},
    val description: (String) -> Unit = {},
    val toggle: (String) -> Unit = {},
    val save: () -> Unit = {},
    val retry: () -> Unit = {},
)

@Composable
fun RoleMatrixContent(state: RoleMatrixUiState, actions: RoleMatrixActions, onClose: () -> Unit) {
    val title = if (state.creating) stringResource(R.string.role_create) else stringResource(R.string.role_matrix_title, state.name)
    FormScaffold(
        title = title,
        onClose = onClose,
        onSave = actions.save,
        saving = state.saving,
        saveEnabled = state.editable && !state.loading,
        error = state.error,
        saveLabel = stringResource(if (state.creating) R.string.create else R.string.save),
    ) {
        val loadError = state.loadError
        when {
            loadError != null -> Banner(stringResource(R.string.role_matrix_load_failed, loadError), BannerTone.Error, actionLabel = stringResource(R.string.retry), onAction = actions.retry)
            state.loading -> LoadingCards(stringResource(R.string.role_matrix_loading), count = 3)
            else -> {
                if (state.creating) {
                    LabeledField(
                        value = state.name,
                        onValueChange = actions.name,
                        label = stringResource(R.string.role_name),
                        error = state.nameError?.let { stringResource(it) },
                        hint = stringResource(R.string.role_name_hint),
                    )
                }
                LabeledField(
                    value = state.description,
                    onValueChange = actions.description,
                    label = stringResource(R.string.role_description),
                    hint = if (state.creating) stringResource(R.string.role_description_placeholder) else null,
                    enabled = state.editable,
                )
                if (!state.editable) FieldHint(stringResource(R.string.role_admin_note))
                state.groups.forEach { group -> PermissionGroupCard(group, state.selected, state.editable, actions.toggle) }
            }
        }
    }
}

/** One card per group, a checkbox per permission: "SYS.AD — Mẫu bảng điểm…". */
@Composable
private fun PermissionGroupCard(group: PermissionGroupDto, selected: List<String>, editable: Boolean, onToggle: (String) -> Unit) {
    val colors = MissNgocTheme.colors
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MissNgocTheme.shapes.panel)
            .background(colors.surface)
            .border(1.dp, colors.divider, MissNgocTheme.shapes.panel)
            .padding(vertical = Dimens.space8),
    ) {
        Text(
            group.name,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = colors.heading,
            modifier = Modifier.padding(horizontal = Dimens.space16, vertical = Dimens.space4).semantics { heading() },
        )
        group.permissions.forEach { p ->
            CheckboxRow(
                label = "${p.name} — ${p.displayName}",
                checked = p.name in selected,
                onChange = { onToggle(p.name) },
                modifier = Modifier.fillMaxWidth(),
                enabled = editable,
            )
        }
    }
}

@Composable
fun RoleMatrixScreen(viewModel: RoleMatrixViewModel, onClose: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val messenger = LocalMessenger.current
    val context = LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.events.collect {
            messenger?.show(it.message.resolve(context))
            onClose()
        }
    }
    UnsavedGuard(dirty = state.dirty, asking = state.askingLeave, onAsk = viewModel::askLeave, onStay = viewModel::stay, onLeave = { viewModel.stay(); onClose() })
    RoleMatrixContent(
        state,
        RoleMatrixActions(viewModel::setName, viewModel::setDescription, viewModel::toggle, viewModel::save, viewModel::load),
        // The close button asks too, as Back does
        onClose = { if (state.dirty) viewModel.askLeave() else onClose() },
    )
}
