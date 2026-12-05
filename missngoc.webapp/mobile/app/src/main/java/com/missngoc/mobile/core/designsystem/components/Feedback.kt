package com.missngoc.mobile.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme
import com.missngoc.mobile.core.designsystem.theme.TonePair

enum class BannerTone { Info, Success, Warning, Error }

/**
 * Inline message at the top of content, for a condition that lasts. Error is an assertive live region, the others
 * polite.
 */
@Composable
fun Banner(
    text: String,
    tone: BannerTone,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val colors = MissNgocTheme.colors
    val (pair: TonePair, icon) = when (tone) {
        BannerTone.Info -> colors.tagBlue to R.drawable.ic_info_circle_filled
        BannerTone.Success -> colors.tagGreen to R.drawable.ic_check_circle_filled
        BannerTone.Warning -> colors.tagGold to R.drawable.ic_exclamation_circle_filled
        BannerTone.Error -> colors.tagRed to R.drawable.ic_close_circle_filled
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(MissNgocTheme.shapes.panel)
            .background(pair.background)
            .padding(horizontal = Dimens.space16, vertical = Dimens.space12)
            .semantics {
                liveRegion = if (tone == BannerTone.Error) LiveRegionMode.Assertive else LiveRegionMode.Polite
            },
        horizontalArrangement = Arrangement.spacedBy(Dimens.space12),
    ) {
        Icon(
            painterResource(icon), contentDescription = null, tint = pair.text,
            modifier = Modifier.padding(top = 3.dp).size(Dimens.bannerIcon),
        )
        Column(Modifier.weight(1f)) {
            Text(text, style = MaterialTheme.typography.bodyMedium, color = colors.text)
            if (actionLabel != null && onAction != null) {
                MissNgocTextButton(actionLabel, onAction, Modifier.align(Alignment.End))
            }
        }
    }
}

/** Results of actions ("Đã đổi mật khẩu"), on `ink`, action in `accent`. One per Scaffold. Never a Toast. */
@Composable
fun MissNgocSnackbarHost(hostState: SnackbarHostState, modifier: Modifier = Modifier) {
    val colors = MissNgocTheme.colors
    SnackbarHost(hostState, modifier) { data ->
        Snackbar(
            snackbarData = data,
            shape = MissNgocTheme.shapes.panel,
            containerColor = colors.ink,
            contentColor = colors.inkText,
            actionColor = colors.accent,
            dismissActionContentColor = colors.inkText,
        )
    }
}

/**
 * A choice that cannot be undone. "Huỷ" on the left, a verb on the right, never "OK". The open state lives in the
 * ViewModel.
 */
@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismissLabel: String = stringResource(R.string.cancel),
    destructive: Boolean = false,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleMedium, color = MissNgocTheme.colors.heading) },
        text = if (text.isNotEmpty()) {
            { Text(text, style = MaterialTheme.typography.bodyMedium) }
        } else null,
        confirmButton = {
            if (destructive) DangerTextButton(confirmLabel, onConfirm) else MissNgocTextButton(confirmLabel, onConfirm)
        },
        dismissButton = { MissNgocTextButton(dismissLabel, onDismiss) },
        shape = MissNgocTheme.shapes.panel,
        containerColor = MissNgocTheme.colors.surface,
    )
}

/** Centered, 32dp from the top, one muted line and an optional text button. No illustration. */
@Composable
fun EmptyState(
    text: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = Dimens.space28 + Dimens.space4, start = Dimens.space16, end = Dimens.space16),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Dimens.space8),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MissNgocTheme.colors.muted,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = Dimens.maxTextWidth),
        )
        if (actionLabel != null && onAction != null) MissNgocTextButton(actionLabel, onAction)
    }
}

@Preview(widthDp = 360)
@Composable
private fun BannersPreview() = MissNgocTheme {
    Column(Modifier.padding(Dimens.space16), verticalArrangement = Arrangement.spacedBy(Dimens.space8)) {
        Banner("Bạn đang dùng mật khẩu tạm do Admin cấp. Hãy đặt mật khẩu mới trước khi bắt đầu.", BannerTone.Info)
        Banner("Chưa cập nhật được danh sách lớp, đang hiện dữ liệu cũ", BannerTone.Warning, actionLabel = "Thử lại", onAction = {})
        Banner("Sai tên đăng nhập hoặc mật khẩu", BannerTone.Error)
        Banner("Vừa lưu ảnh cho Nguyễn An", BannerTone.Success)
        EmptyState("Lớp chưa có học sinh")
    }
}
