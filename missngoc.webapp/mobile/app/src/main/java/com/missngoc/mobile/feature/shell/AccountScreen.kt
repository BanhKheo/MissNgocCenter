package com.missngoc.mobile.feature.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.missngoc.mobile.R
import com.missngoc.mobile.core.auth.AccountGroup
import com.missngoc.mobile.core.auth.AccountItem
import com.missngoc.mobile.core.auth.Pms
import com.missngoc.mobile.core.auth.accountGroupsFor
import com.missngoc.mobile.core.designsystem.LocalWindowSizeClass
import com.missngoc.mobile.core.designsystem.components.ConfirmDialog
import com.missngoc.mobile.core.designsystem.components.MissNgocTextButton
import com.missngoc.mobile.core.designsystem.components.MissNgocTopBar
import com.missngoc.mobile.core.designsystem.isCompactWidth
import com.missngoc.mobile.core.designsystem.previewWindow
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme
import com.missngoc.mobile.core.navigation.destination
import com.missngoc.mobile.core.util.initialsOf
import com.missngoc.mobile.data.remote.AuthUser

/** Tài khoản: everything from the web's menu and account menu that has no tab. [onOpen] navigates to a route. */
@Composable
fun AccountScreen(onOpen: (Any) -> Unit, viewModel: AccountViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    AccountContent(
        state = state,
        onItem = { item ->
            when (item) {
                AccountItem.Guide -> viewModel.openGuide()
                AccountItem.Reload -> viewModel.reload()
                AccountItem.Logout -> viewModel.logout()
                else -> item.destination.route?.let(onOpen)
            }
        },
        onCloseGuide = viewModel::closeGuide,
        onConfirmLogout = viewModel::confirmLogout,
        onDismissLogout = viewModel::dismissLogout,
    )
}

@Composable
fun AccountContent(
    state: AccountUiState,
    onItem: (AccountItem) -> Unit,
    onCloseGuide: () -> Unit,
    onConfirmLogout: () -> Unit,
    onDismissLogout: () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        MissNgocTopBar(stringResource(R.string.tab_account))
        Box(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .padding(Dimens.screenPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            val header = @Composable { state.user?.let { ProfileHeader(it) } }
            if (isCompactWidth) {
                Column(Modifier.widthIn(max = Dimens.maxTextWidth), verticalArrangement = Arrangement.spacedBy(Dimens.space20)) {
                    header()
                    state.groups.forEach { (group, items) -> AccountGroupCard(group, items, state.reloading, state.feedbackUnread > 0, onItem) }
                }
            } else {
                // Two columns when wide: profile and the first groups on the left, the rest on the right
                val split = (state.groups.size + 1) / 2
                Row(horizontalArrangement = Arrangement.spacedBy(Dimens.space16)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Dimens.space20)) {
                        header()
                        state.groups.take(split).forEach { (group, items) -> AccountGroupCard(group, items, state.reloading, state.feedbackUnread > 0, onItem) }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Dimens.space20)) {
                        state.groups.drop(split).forEach { (group, items) -> AccountGroupCard(group, items, state.reloading, state.feedbackUnread > 0, onItem) }
                    }
                }
            }
        }
    }

    if (state.showGuide) QuickGuideDialog(onCloseGuide)
    if (state.confirmLogout) {
        ConfirmDialog(
            title = stringResource(R.string.logout_waiting_title),
            text = stringResource(R.string.logout_waiting_text, state.waitingPhotos),
            confirmLabel = stringResource(R.string.logout),
            onConfirm = onConfirmLogout,
            onDismiss = onDismissLogout,
            dismissLabel = stringResource(R.string.stay),
            destructive = true,
        )
    }
}

/** Initials in a `primary` circle, as the web's avatar, then name and role. Read as one item. */
@Composable
private fun ProfileHeader(user: AuthUser) {
    val colors = MissNgocTheme.colors
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) { },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.space12),
    ) {
        Box(
            Modifier.size(Dimens.avatar).clip(CircleShape).background(colors.primary).clearAndSetSemantics { },
            contentAlignment = Alignment.Center,
        ) {
            Text(initialsOf(user.fullName), style = MissNgocTheme.typeExtras.avatar, color = colors.onPrimary)
        }
        Column(Modifier.weight(1f)) {
            Text(user.fullName, style = MaterialTheme.typography.titleSmall, color = colors.heading)
            Text(user.role, style = MaterialTheme.typography.bodySmall, color = colors.muted)
        }
    }
}

@Composable
private fun AccountGroupCard(group: AccountGroup, items: List<AccountItem>, reloading: Boolean, unread: Boolean, onItem: (AccountItem) -> Unit) {
    val colors = MissNgocTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.space8)) {
        Text(
            text = stringResource(group.label),
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = colors.muted,
            modifier = Modifier.padding(horizontal = Dimens.space4).semantics { heading() },
        )
        Column(
            Modifier
                .fillMaxWidth()
                .clip(MissNgocTheme.shapes.panel)
                .background(colors.surface)
                .border(1.dp, colors.divider, MissNgocTheme.shapes.panel),
        ) {
            items.forEachIndexed { index, item ->
                if (index > 0) HorizontalDivider(Modifier.padding(start = Dimens.space16 + Dimens.rowIcon + Dimens.space12), color = colors.divider)
                AccountRow(item, loading = item == AccountItem.Reload && reloading, dot = item == AccountItem.Feedback && unread) { onItem(item) }
            }
        }
    }
}

/** Screens show a chevron; actions (reload, log out) don't. Đăng xuất is in `danger`, as on the web. */
@Composable
private fun AccountRow(item: AccountItem, loading: Boolean, dot: Boolean = false, onClick: () -> Unit) {
    val colors = MissNgocTheme.colors
    val destination = item.destination
    val danger = item == AccountItem.Logout
    val color = if (danger) colors.danger else colors.text
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Dimens.listRowHeight)
            .clickable(enabled = !loading, role = Role.Button, onClick = onClick)
            .padding(horizontal = Dimens.space16, vertical = Dimens.space12),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.space12),
    ) {
        Icon(
            painterResource(destination.icon), contentDescription = null,
            tint = if (danger) colors.danger else colors.iconMuted, modifier = Modifier.size(Dimens.rowIcon),
        )
        val unreadLabel = stringResource(R.string.fb_unread)
        Text(
            text = stringResource(destination.title),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = color,
            modifier = Modifier.weight(1f).semantics { if (dot) stateDescription = unreadLabel },
        )
        // "Góp ý & báo lỗi" with a reply not seen yet
        if (dot) Box(Modifier.size(8.dp).clip(CircleShape).background(colors.badge).clearAndSetSemantics { })
        when {
            loading -> CircularProgressIndicator(Modifier.size(Dimens.buttonSpinner), color = colors.primary, strokeWidth = 2.dp)
            destination.route != null -> Icon(
                painterResource(R.drawable.ic_right), contentDescription = null,
                tint = colors.iconMuted, modifier = Modifier.size(Dimens.fieldIcon),
            )
        }
    }
}

/** The web's "Hướng dẫn nhanh" modal: five steps. */
@Composable
private fun QuickGuideDialog(onClose: () -> Unit) {
    val steps = stringArrayResource(R.array.guide_steps)
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.guide_title), style = MaterialTheme.typography.titleMedium, color = MissNgocTheme.colors.heading) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.space8)) {
                steps.forEachIndexed { index, step ->
                    Text("${index + 1}. $step", style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = { MissNgocTextButton(stringResource(R.string.close), onClose) },
        shape = MissNgocTheme.shapes.panel,
        containerColor = MissNgocTheme.colors.surface,
    )
}

private val AccountGroup.label: Int
    get() = when (this) {
        AccountGroup.Staff -> R.string.group_staff
        AccountGroup.System -> R.string.group_system
        AccountGroup.Support -> R.string.group_support
        AccountGroup.Mine -> R.string.group_mine
    }

private val previewAdmin = AuthUser(
    "u1", "admin", "Nguyễn Thị Lan", "Admin",
    listOf(Pms.SYS_AD, Pms.USER_AD, Pms.CLS_AD, Pms.ATT_USER, Pms.EXAM_AD, Pms.GRD_USER, Pms.RPT_AD, Pms.RPT_USER), false,
)

@Preview(name = "Admin", widthDp = 411, heightDp = 1100)
@Composable
private fun AccountAdminPreview() = MissNgocTheme {
    AccountContent(AccountUiState(previewAdmin, accountGroupsFor(previewAdmin.permissions)), {}, {}, {}, {})
}

@Preview(name = "Teacher", widthDp = 411, heightDp = 700)
@Composable
private fun AccountTeacherPreview() = MissNgocTheme {
    val teacher = previewAdmin.copy(fullName = "Trần Minh", role = "Teacher", permissions = listOf(Pms.ATT_USER, Pms.RPT_USER))
    AccountContent(AccountUiState(teacher, accountGroupsFor(teacher.permissions), reloading = true), {}, {}, {}, {})
}

@Preview(name = "Landscape", widthDp = 800, heightDp = 360)
@Composable
private fun AccountLandscapePreview() = MissNgocTheme {
    CompositionLocalProvider(LocalWindowSizeClass provides previewWindow(800, 360)) {
        AccountContent(AccountUiState(previewAdmin, accountGroupsFor(previewAdmin.permissions)), {}, {}, {}, {})
    }
}

@Preview(name = "Logout with photos", widthDp = 411, heightDp = 700)
@Composable
private fun AccountLogoutPreview() = MissNgocTheme {
    AccountContent(AccountUiState(previewAdmin, accountGroupsFor(previewAdmin.permissions), waitingPhotos = 3, confirmLogout = true), {}, {}, {}, {})
}
