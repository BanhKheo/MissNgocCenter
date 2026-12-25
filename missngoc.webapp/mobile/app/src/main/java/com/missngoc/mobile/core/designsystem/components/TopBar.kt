package com.missngoc.mobile.core.designsystem.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.isShortHeight
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme

/**
 * `surface`, 1dp `divider` below, no elevation. Back ("Quay lại") on deeper screens, nothing on tabs. 72dp, or 56dp
 * with a smaller title and no subtitle on a short screen. At most one icon action plus an overflow menu.
 */
@Composable
fun MissNgocTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    /** Forms close with an X ("Đóng") instead of the back arrow. */
    @DrawableRes backIcon: Int = R.drawable.ic_arrow_left,
    backLabel: String = stringResource(R.string.back),
    actions: @Composable RowScope.() -> Unit = {},
) {
    val colors = MissNgocTheme.colors
    val short = isShortHeight
    Surface(modifier.fillMaxWidth(), color = colors.surface) {
        Column(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = if (short) Dimens.topBarHeightShort else Dimens.topBarHeight)
                    .padding(start = if (onBack != null) Dimens.space4 else Dimens.screenPadding, end = Dimens.space4),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(
                            painterResource(backIcon),
                            contentDescription = backLabel,
                            tint = colors.heading,
                            modifier = Modifier.size(Dimens.barIcon),
                        )
                    }
                    Spacer(Modifier.width(Dimens.space4))
                }
                Column(Modifier.weight(1f).padding(vertical = Dimens.space8)) {
                    Text(
                        text = title,
                        style = if (short) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                        color = colors.heading,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { heading() },
                    )
                    if (subtitle != null && !short) {
                        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                actions()
            }
            HorizontalDivider(thickness = 1.dp, color = colors.divider)
        }
    }
}

@Preview(widthDp = 360)
@Composable
private fun TopBarPreview() = MissNgocTheme {
    Column {
        MissNgocTopBar("Tài khoản")
        MissNgocTopBar("Đổi mật khẩu", subtitle = "Nguyễn Thị Lan", onBack = {})
    }
}
