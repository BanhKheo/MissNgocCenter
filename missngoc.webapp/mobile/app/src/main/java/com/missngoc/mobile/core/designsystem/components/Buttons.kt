package com.missngoc.mobile.core.designsystem.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme

enum class ButtonSize { Regular, Shoot }

/** The screen's one main action: pill, `primary`, 48dp. [ButtonSize.Shoot] is the 64dp capture button. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    @DrawableRes icon: Int? = null,
    size: ButtonSize = ButtonSize.Regular,
) {
    val colors = MissNgocTheme.colors
    val shoot = size == ButtonSize.Shoot
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = if (shoot) Dimens.shootButtonHeight else Dimens.buttonHeight),
        enabled = enabled && !loading,
        shape = MissNgocTheme.shapes.pill,
        colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary),
    ) {
        ButtonContent(
            text = text, loading = loading, icon = icon,
            iconSize = if (shoot) Dimens.barIcon else Dimens.buttonIcon,
            style = if (shoot) MissNgocTheme.typeExtras.shootButton else MaterialTheme.typography.labelLarge,
        )
    }
}

/** Other actions: pill, `surface`, 1dp `border`, `text`. */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    @DrawableRes icon: Int? = null,
) {
    val colors = MissNgocTheme.colors
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = Dimens.buttonHeight),
        enabled = enabled && !loading,
        shape = MissNgocTheme.shapes.pill,
        border = BorderStroke(1.dp, colors.border),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = colors.surface, contentColor = colors.text),
    ) {
        ButtonContent(text, loading, icon, Dimens.buttonIcon, MaterialTheme.typography.labelLarge)
    }
}

/** Main action inside an [InkBlock]: pill, `accent`, `onAccent`. */
@Composable
fun AccentButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    @DrawableRes icon: Int? = null,
) {
    val colors = MissNgocTheme.colors
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = Dimens.buttonHeight),
        enabled = enabled && !loading,
        shape = MissNgocTheme.shapes.pill,
        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
    ) {
        ButtonContent(text, loading, icon, Dimens.buttonIcon, MaterialTheme.typography.labelLarge)
    }
}

/** `primary` text: "Xoá bộ lọc", "Thử lại" in a banner, "Quay lại". */
@Composable
fun MissNgocTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    @DrawableRes icon: Int? = null,
) = PlainTextButton(text, onClick, modifier, enabled, icon, MissNgocTheme.colors.primary)

/** `danger` text: confirm in destructive dialogs, Đăng xuất. */
@Composable
fun DangerTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    @DrawableRes icon: Int? = null,
) = PlainTextButton(text, onClick, modifier, enabled, icon, MissNgocTheme.colors.danger)

@Composable
private fun PlainTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    @DrawableRes icon: Int?,
    color: Color,
) {
    TextButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = Dimens.minTouch),
        enabled = enabled,
        shape = MissNgocTheme.shapes.pill,
        colors = ButtonDefaults.textButtonColors(contentColor = color),
    ) {
        ButtonContent(text, loading = false, icon, Dimens.buttonIcon, MaterialTheme.typography.labelLarge)
    }
}

/** Label never changes while loading: an 18dp spinner takes the icon's place before it. */
@Composable
private fun ButtonContent(text: String, loading: Boolean, @DrawableRes icon: Int?, iconSize: Dp, style: TextStyle) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(Dimens.buttonSpinner),
                color = LocalContentColor.current,
                strokeWidth = 2.dp,
            )
            Spacer(Modifier.width(Dimens.space8))
        } else if (icon != null) {
            Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(iconSize))
            Spacer(Modifier.width(Dimens.space8))
        }
        Text(text, style = style, textAlign = TextAlign.Center)
    }
}

@Preview(widthDp = 360)
@Composable
private fun ButtonsPreview() = MissNgocTheme {
    Column(Modifier.padding(Dimens.space16), verticalArrangement = Arrangement.spacedBy(Dimens.space8)) {
        PrimaryButton("Đăng nhập", {}, Modifier.fillMaxWidth())
        PrimaryButton("Đăng nhập", {}, Modifier.fillMaxWidth(), loading = true)
        PrimaryButton("Chụp bài", {}, Modifier.fillMaxWidth(), icon = R.drawable.ic_camera, size = ButtonSize.Shoot)
        SecondaryButton("Thử lại", {}, icon = R.drawable.ic_reload)
        MissNgocTextButton("Quay lại", {})
        DangerTextButton("Đăng xuất", {}, icon = R.drawable.ic_logout)
    }
}
