package com.missngoc.mobile.feature.login

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.LocalWindowSizeClass
import com.missngoc.mobile.core.designsystem.components.Banner
import com.missngoc.mobile.core.designsystem.components.BannerTone
import com.missngoc.mobile.core.designsystem.components.DangerTextButton
import com.missngoc.mobile.core.designsystem.components.GridPaper
import com.missngoc.mobile.core.designsystem.components.MissNgocTextButton
import com.missngoc.mobile.core.designsystem.components.PasswordField
import com.missngoc.mobile.core.designsystem.components.PrimaryButton
import com.missngoc.mobile.core.designsystem.previewWindow
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme

/**
 * Web: apps/web/src/views/auth/ChangePasswordPage.tsx. [forced]: temporary password, no "Quay lại", and system Back
 * leaves the app. Otherwise opened from Tài khoản, and [onDone] closes it after success.
 */
@Composable
fun ChangePasswordScreen(
    forced: Boolean,
    onBack: () -> Unit,
    onDone: () -> Unit,
    viewModel: ChangePasswordViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.done) { if (state.done) onDone() }
    ChangePasswordContent(
        state = state,
        forced = forced,
        onCurrentChange = viewModel::onCurrentChange,
        onNewChange = viewModel::onNewChange,
        onConfirmChange = viewModel::onConfirmChange,
        onSubmit = viewModel::submit,
        onFocusHandled = viewModel::focusHandled,
        onBack = onBack,
        onLogout = viewModel::logout,
    )
}

@Composable
fun ChangePasswordContent(
    state: ChangePasswordUiState,
    forced: Boolean,
    onCurrentChange: (String) -> Unit,
    onNewChange: (String) -> Unit,
    onConfirmChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onFocusHandled: () -> Unit,
    onBack: () -> Unit,
    onLogout: () -> Unit,
) {
    val colors = MissNgocTheme.colors
    val currentFocus = remember { FocusRequester() }
    val newFocus = remember { FocusRequester() }
    val confirmFocus = remember { FocusRequester() }
    LaunchedEffect(state.focus) {
        when (state.focus) {
            PasswordField.Current -> currentFocus.requestFocus()
            PasswordField.New -> newFocus.requestFocus()
            PasswordField.Confirm -> confirmFocus.requestFocus()
            null -> return@LaunchedEffect
        }
        onFocusHandled()
    }

    GridPaper(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding()) {
            // fillMaxSize before the scroll: the content is at least as tall as the screen, so the card is centered
            // while it fits and scrolls when it doesn't
            Box(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(Dimens.screenPadding),
                contentAlignment = Alignment.Center,
            ) {
            // A card on grid paper, at most 420dp, like the web's centered Card
            Column(
                modifier = Modifier
                    .widthIn(max = Dimens.maxPasswordCard)
                    .fillMaxWidth()
                    .clip(MissNgocTheme.shapes.panel)
                    .background(colors.surface)
                    .border(1.dp, colors.border, MissNgocTheme.shapes.panel)
                    .padding(Dimens.space24),
                verticalArrangement = Arrangement.spacedBy(Dimens.space16),
            ) {
                Text(
                    text = stringResource(R.string.change_password_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.heading,
                    modifier = Modifier.semantics { heading() },
                )
                if (forced) Banner(stringResource(R.string.change_password_hint), BannerTone.Info)
                state.serverError?.let { Banner(it, BannerTone.Error) }
                PasswordField(
                    value = state.current,
                    onValueChange = onCurrentChange,
                    label = stringResource(R.string.current_password),
                    error = state.errors.current?.let { stringResource(it) },
                    enabled = !state.loading,
                    imeAction = ImeAction.Next,
                    onImeAction = { newFocus.requestFocus() },
                    focusRequester = currentFocus,
                )
                PasswordField(
                    value = state.new,
                    onValueChange = onNewChange,
                    label = stringResource(R.string.new_password),
                    error = state.errors.new?.let { stringResource(it) },
                    enabled = !state.loading,
                    imeAction = ImeAction.Next,
                    onImeAction = { confirmFocus.requestFocus() },
                    contentType = ContentType.NewPassword,
                    focusRequester = newFocus,
                )
                PasswordField(
                    value = state.confirm,
                    onValueChange = onConfirmChange,
                    label = stringResource(R.string.confirm_password),
                    error = state.errors.confirm?.let { stringResource(it) },
                    enabled = !state.loading,
                    imeAction = ImeAction.Done,
                    onImeAction = onSubmit,
                    contentType = ContentType.NewPassword,
                    focusRequester = confirmFocus,
                )
                PrimaryButton(
                    text = stringResource(R.string.change_password_save),
                    onClick = onSubmit,
                    loading = state.loading,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (!forced) MissNgocTextButton(stringResource(R.string.back), onBack)
                    Spacer(Modifier.weight(1f))
                    DangerTextButton(stringResource(R.string.logout), onLogout, icon = R.drawable.ic_logout)
                }
            }
            }
        }
    }
}

@Preview(name = "Forced", widthDp = 411, heightDp = 891)
@Composable
private fun ChangePasswordForcedPreview() = MissNgocTheme {
    ChangePasswordContent(ChangePasswordUiState(), true, {}, {}, {}, {}, {}, {}, {})
}

@Preview(name = "Errors", widthDp = 411, heightDp = 891)
@Composable
private fun ChangePasswordErrorsPreview() = MissNgocTheme {
    ChangePasswordContent(
        ChangePasswordUiState(
            new = "abc", confirm = "abd",
            errors = ChangePasswordErrors(R.string.current_password_required, R.string.password_too_short, R.string.password_mismatch),
            serverError = "Mật khẩu hiện tại không đúng",
        ),
        false, {}, {}, {}, {}, {}, {}, {},
    )
}

@Preview(name = "Landscape", widthDp = 800, heightDp = 360)
@Composable
private fun ChangePasswordLandscapePreview() = MissNgocTheme {
    CompositionLocalProvider(LocalWindowSizeClass provides previewWindow(800, 360)) {
        ChangePasswordContent(ChangePasswordUiState(), false, {}, {}, {}, {}, {}, {}, {})
    }
}

@Preview(name = "Font scale 2", widthDp = 411, heightDp = 891, fontScale = 2f)
@Composable
private fun ChangePasswordLargeFontPreview() = MissNgocTheme {
    ChangePasswordContent(ChangePasswordUiState(loading = true), true, {}, {}, {}, {}, {}, {}, {})
}
