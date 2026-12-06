package com.missngoc.mobile.core.designsystem.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme

/** One item of an [OverflowMenu]. */
data class MenuAction(
    val label: String,
    @DrawableRes val icon: Int,
    val danger: Boolean = false,
    val enabled: Boolean = true,
    val onClick: () -> Unit,
)

/**
 * A 48dp "more" button that opens a menu: card menus, row menus and the top bar's overflow. [description] names it
 * for TalkBack ("Thao tác với Nguyễn Văn An"). Nothing shows when [actions] is empty.
 */
@Composable
fun OverflowMenu(description: String, actions: List<MenuAction>, modifier: Modifier = Modifier, enabled: Boolean = true) {
    if (actions.isEmpty()) return
    var open by remember { mutableStateOf(false) }
    val colors = MissNgocTheme.colors
    Box(modifier) {
        IconButton(onClick = { open = true }, enabled = enabled) {
            Icon(painterResource(R.drawable.ic_more), description, Modifier.size(Dimens.barIcon), tint = colors.iconMuted)
        }
        DropdownMenu(open, { open = false }, containerColor = colors.surface, shape = MissNgocTheme.shapes.panel) {
            actions.forEach { action ->
                val tint = when {
                    !action.enabled -> colors.iconMuted
                    action.danger -> colors.danger
                    else -> colors.text
                }
                DropdownMenuItem(
                    text = { Text(action.label, style = MaterialTheme.typography.bodyMedium, color = tint) },
                    onClick = {
                        open = false
                        action.onClick()
                    },
                    enabled = action.enabled,
                    leadingIcon = { Icon(painterResource(action.icon), null, Modifier.size(Dimens.buttonIcon), tint = tint) },
                    modifier = Modifier.padding(end = Dimens.space8),
                )
            }
        }
    }
}
