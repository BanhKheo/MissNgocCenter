package com.missngoc.mobile.feature.shell

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.components.EmptyState
import com.missngoc.mobile.core.designsystem.components.MissNgocTopBar
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme

/** A screen of a later phase: its title, and a line saying the function is on the web for now. */
@Composable
fun PlaceholderScreen(@StringRes title: Int, onBack: (() -> Unit)?) {
    Column(Modifier.fillMaxSize()) {
        MissNgocTopBar(stringResource(title), onBack = onBack)
        EmptyState(stringResource(R.string.placeholder_text))
    }
}

/** Opened without the permission it needs, like the web's 403 page. */
@Composable
fun NoPermissionScreen(onBack: (() -> Unit)?) {
    Column(Modifier.fillMaxSize()) {
        MissNgocTopBar(stringResource(R.string.no_permission_title), onBack = onBack)
        EmptyState(stringResource(R.string.no_permission_text))
    }
}

@Preview(widthDp = 411, heightDp = 400)
@Composable
private fun PlaceholderPreview() = MissNgocTheme { PlaceholderScreen(R.string.title_classes, onBack = null) }

@Preview(widthDp = 411, heightDp = 400)
@Composable
private fun NoPermissionPreview() = MissNgocTheme { NoPermissionScreen(onBack = {}) }
