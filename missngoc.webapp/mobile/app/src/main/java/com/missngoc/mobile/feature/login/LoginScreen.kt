package com.missngoc.mobile.feature.login

import android.app.Activity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.missngoc.mobile.BuildConfig
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.LocalWindowSizeClass
import com.missngoc.mobile.core.designsystem.components.Banner
import com.missngoc.mobile.core.designsystem.components.BannerTone
import com.missngoc.mobile.core.designsystem.components.GridPaper
import com.missngoc.mobile.core.designsystem.components.LabeledField
import com.missngoc.mobile.core.designsystem.components.LoginArt
import com.missngoc.mobile.core.designsystem.components.PasswordField
import com.missngoc.mobile.core.designsystem.components.PrimaryButton
import com.missngoc.mobile.core.designsystem.components.UsernameKeyboard
import com.missngoc.mobile.core.designsystem.isCompactWidth
import com.missngoc.mobile.core.designsystem.previewWindow
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme

/** Web: apps/web/src/views/auth/LoginPage.tsx. [expired]: the server ended the last session. */
@Composable
fun LoginScreen(expired: Boolean, viewModel: LoginViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LoginContent(
        state = state,
        expired = expired,
        serverUrl = BuildConfig.API_BASE_URL,
        onUsernameChange = viewModel::onUsernameChange,
        onPasswordChange = viewModel::onPasswordChange,
        onSubmit = viewModel::submit,
        onFocusHandled = viewModel::focusHandled,
    )
}

@Composable
fun LoginContent(
    state: LoginUiState,
    expired: Boolean,
    serverUrl: String,
    onUsernameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onFocusHandled: () -> Unit,
) {
    GridPaper(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize()) {
            // The web splits at 860 px; the app at 600dp (not a compact width) so a phone in landscape gets two panes
            val twoPanes = !isCompactWidth
            // Both layouts put ink under the status bar, so its icons are light
            LightStatusBarIcons(onInk = true)
            val form = @Composable { modifier: Modifier ->
                LoginForm(state, expired, serverUrl, overlapLogo = !twoPanes, onUsernameChange, onPasswordChange, onSubmit, onFocusHandled, modifier)
            }
            if (twoPanes) {
                Row(Modifier.fillMaxSize()) {
                    // The art fills behind the status bar; its drawing keeps clear of it through contentPadding
                    LoginArt(
                        Modifier
                            .weight(1.2f)
                            .fillMaxHeight(),
                        contentPadding = WindowInsets.safeDrawing
                            .only(WindowInsetsSides.Start + WindowInsetsSides.Vertical)
                            .asPaddingValues(),
                    )
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        // An ink strip under the status bar, so the whole bar is ink and its light icons read
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .windowInsetsTopHeight(WindowInsets.statusBars)
                                .background(MissNgocTheme.colors.ink)
                        )
                        // fillMaxSize before the scroll: the content is at least as tall as the pane, so it is
                        // centered while it fits and scrolls when it doesn't
                        Box(
                            Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.End + WindowInsetsSides.Bottom))
                                .imePadding()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = Dimens.space28, vertical = Dimens.space24),
                            contentAlignment = Alignment.Center,
                        ) {
                            form(Modifier.widthIn(max = Dimens.maxLoginForm))
                        }
                    }
                }
            } else {
                // With the keyboard open the page scrolls, and the art scrolls away
                Column(
                    Modifier
                        .fillMaxSize()
                        .imePadding() // before the scroll: the viewport shrinks, so the focused field scrolls into view
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // The web's 220 dp, below the status bar. The bulb fits above the half of the logo that overlaps
                    // the edge; the sheet's own margin (1.5 cells) keeps it clear of the status bar and the logo.
                    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                    LoginArt(
                        Modifier.fillMaxWidth().height(Dimens.loginArtHeight + statusBar),
                        shape = MissNgocTheme.shapes.inkHeader,
                        contentPadding = PaddingValues(top = statusBar, bottom = Dimens.logo / 2),
                    )
                    form(
                        Modifier
                            .widthIn(max = Dimens.maxLoginForm)
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                            .padding(start = Dimens.loginPadding, end = Dimens.loginPadding, bottom = Dimens.space28 + Dimens.space4),
                    )
                }
            }
        }
    }
}

@Composable
private fun LoginForm(
    state: LoginUiState,
    expired: Boolean,
    serverUrl: String,
    overlapLogo: Boolean,
    onUsernameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onFocusHandled: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MissNgocTheme.colors
    val usernameFocus = remember { FocusRequester() }
    val passwordFocus = remember { FocusRequester() }
    LaunchedEffect(state.focus) {
        when (state.focus) {
            LoginField.Username -> usernameFocus.requestFocus()
            LoginField.Password -> passwordFocus.requestFocus()
            null -> return@LaunchedEffect
        }
        onFocusHandled()
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = if (overlapLogo) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        val logo = Modifier
            .size(Dimens.logo)
            .clip(CircleShape)
        Image(
            painter = painterResource(R.drawable.logo),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            // Overlaps the ink edge by half, with a ring of paper color, as on the web's phone layout
            modifier = if (overlapLogo) {
                Modifier
                    .pullUp(Dimens.logo / 2) // the web: margin-top -36px
                    .border(Dimens.logoRing, colors.bg, CircleShape)
                    .background(colors.bg, CircleShape)
                    .padding(Dimens.logoRing)
                    .then(logo)
            } else {
                logo
            },
        )
        Spacer(Modifier.height(if (overlapLogo) Dimens.space8 else Dimens.space16))
        Column(
            horizontalAlignment = if (overlapLogo) Alignment.CenterHorizontally else Alignment.Start,
        ) {
            Text(
                text = stringResource(R.string.login_title),
                style = MaterialTheme.typography.displayMedium,
                color = colors.heading,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = stringResource(R.string.login_subtitle),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Normal),
                color = colors.muted,
            )
            Spacer(Modifier.height(Dimens.space20))
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Dimens.space16)) {
                if (expired && state.serverError == null) {
                    Banner(stringResource(R.string.session_expired), BannerTone.Warning)
                }
                state.serverError?.let { Banner(it, BannerTone.Error) }
                LabeledField(
                    value = state.username,
                    onValueChange = onUsernameChange,
                    label = stringResource(R.string.username),
                    leadingIcon = R.drawable.ic_user,
                    error = state.errors.username?.let { stringResource(it) },
                    enabled = !state.loading,
                    keyboardOptions = UsernameKeyboard,
                    keyboardActions = KeyboardActions(onNext = { passwordFocus.requestFocus() }),
                    contentType = ContentType.Username,
                    focusRequester = usernameFocus,
                )
                PasswordField(
                    value = state.password,
                    onValueChange = onPasswordChange,
                    label = stringResource(R.string.password),
                    leadingIcon = R.drawable.ic_lock,
                    error = state.errors.password?.let { stringResource(it) },
                    enabled = !state.loading,
                    imeAction = ImeAction.Done,
                    onImeAction = onSubmit,
                    focusRequester = passwordFocus,
                )
                PrimaryButton(
                    text = stringResource(R.string.login),
                    onClick = onSubmit,
                    loading = state.loading,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(Dimens.space16))
            Text(
                text = stringResource(R.string.login_forgot),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.muted,
                textAlign = if (overlapLogo) TextAlign.Center else TextAlign.Start,
            )
            Text(
                text = stringResource(R.string.server_address, serverUrl),
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted,
                modifier = Modifier.padding(top = Dimens.space4),
            )
        }
    }
}

/** Moves the content up by [amount] and takes that much less space: the logo overlapping the ink edge. */
private fun Modifier.pullUp(amount: Dp) = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val shift = amount.roundToPx()
    layout(placeable.width, (placeable.height - shift).coerceAtLeast(0)) { placeable.place(0, -shift) }
}

/** On the ink header the status bar icons must be light; elsewhere dark on the paper. */
@Composable
private fun LightStatusBarIcons(onInk: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return
    DisposableEffect(onInk) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.isAppearanceLightStatusBars = !onInk
        onDispose { controller?.isAppearanceLightStatusBars = true }
    }
}

@Preview(name = "Portrait", widthDp = 411, heightDp = 891)
@Composable
private fun LoginPortraitPreview() = MissNgocTheme {
    LoginContent(LoginUiState(username = "lan.nguyen"), false, "http://10.0.2.2:3000/api/v1/", {}, {}, {}, {})
}

@Preview(name = "Errors", widthDp = 411, heightDp = 891)
@Composable
private fun LoginErrorsPreview() = MissNgocTheme {
    LoginContent(
        LoginUiState(errors = LoginErrors(R.string.username_required, R.string.password_required), serverError = "Sai tên đăng nhập hoặc mật khẩu"),
        false, "http://10.0.2.2:3000/api/v1/", {}, {}, {}, {},
    )
}

@Preview(name = "Landscape", widthDp = 800, heightDp = 360)
@Composable
private fun LoginLandscapePreview() = MissNgocTheme {
    CompositionLocalProvider(LocalWindowSizeClass provides previewWindow(800, 360)) {
        LoginContent(LoginUiState(), true, "http://10.0.2.2:3000/api/v1/", {}, {}, {}, {})
    }
}

@Preview(name = "Font scale 2", widthDp = 411, heightDp = 891, fontScale = 2f)
@Composable
private fun LoginLargeFontPreview() = MissNgocTheme {
    LoginContent(LoginUiState(loading = true), false, "http://10.0.2.2:3000/api/v1/", {}, {}, {}, {})
}

