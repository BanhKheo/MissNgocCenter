package com.missngoc.mobile.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.annotation.DrawableRes
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme
import com.missngoc.mobile.core.util.matches

/** One line with a search icon and a clear button; the keyboard's search key hides the keyboard. */
@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    /** The keyboard's search key, for lists that search on it (Góp ý) instead of while typing. */
    onSearch: (() -> Unit)? = null,
) {
    val colors = MissNgocTheme.colors
    val focus = LocalFocusManager.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = Dimens.buttonHeight)
            .semantics { contentDescription = placeholder },
        textStyle = MaterialTheme.typography.bodyMedium,
        placeholder = { Text(placeholder, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(painterResource(R.drawable.ic_search), null, Modifier.size(Dimens.fieldIcon)) },
        trailingIcon = if (value.isNotEmpty()) {
            {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(painterResource(R.drawable.ic_close_circle_filled), stringResource(R.string.clear_search), Modifier.size(Dimens.fieldIcon))
                }
            }
        } else null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus(); onSearch?.invoke() }),
        shape = MissNgocTheme.shapes.field,
        colors = fieldColors(),
    )
}

@Composable
private fun fieldColors() = MissNgocTheme.colors.let { colors ->
    OutlinedTextFieldDefaults.colors(
        focusedTextColor = colors.text,
        unfocusedTextColor = colors.text,
        focusedContainerColor = colors.surface,
        unfocusedContainerColor = colors.surface,
        cursorColor = colors.primary,
        focusedBorderColor = colors.primary,
        unfocusedBorderColor = colors.iconMuted,
        focusedLeadingIconColor = colors.iconMuted,
        unfocusedLeadingIconColor = colors.iconMuted,
        focusedTrailingIconColor = colors.iconMuted,
        unfocusedTrailingIconColor = colors.iconMuted,
        focusedPlaceholderColor = colors.muted,
        unfocusedPlaceholderColor = colors.muted,
    )
}

/** An option of a select or filter. */
data class Choice<T>(val value: T, val label: String)

/**
 * Compact pill for filter rows: `surface` with a border when on its default, `primarySoft` and `primary` when set.
 * Opens a menu of up to about 8 options, or a searchable sheet when [searchable].
 */
@Composable
fun <T> FilterMenu(
    label: String,
    choices: List<Choice<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    isDefault: Boolean = false,
    searchable: Boolean = false,
    sheetTitle: String = label,
) {
    val colors = MissNgocTheme.colors
    var open by rememberSaveable { mutableStateOf(false) }
    val current = choices.firstOrNull { it.value == selected }?.label ?: label
    Box(modifier) {
        Row(
            Modifier
                .heightIn(min = Dimens.minTouch)
                .clip(MissNgocTheme.shapes.pill)
                .background(if (isDefault) colors.surface else colors.primarySoft)
                .border(1.dp, if (isDefault) colors.border else colors.primary, MissNgocTheme.shapes.pill)
                .clickable(role = Role.DropdownList) { open = true }
                .semantics { contentDescription = label; stateDescription = current }
                .padding(horizontal = Dimens.space16),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.space6),
        ) {
            Text(
                current,
                style = MaterialTheme.typography.labelLarge,
                color = if (isDefault) colors.text else colors.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(painterResource(R.drawable.ic_down), null, Modifier.size(12.dp), tint = if (isDefault) colors.iconMuted else colors.primary)
        }
        if (searchable) {
            if (open) OptionSheet(sheetTitle, choices, selected, onSelect = { onSelect(it); open = false }, onDismiss = { open = false })
        } else {
            ChoiceMenu(open, choices, selected, onSelect = { onSelect(it); open = false }, onDismiss = { open = false })
        }
    }
}

/** An on/off pill in a filter row ("Có lịch học hôm nay"): looks like [FilterMenu], `primary` when on. */
@Composable
fun FilterToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier, @DrawableRes icon: Int? = null) {
    val colors = MissNgocTheme.colors
    Row(
        modifier
            .heightIn(min = Dimens.minTouch)
            .clip(MissNgocTheme.shapes.pill)
            .background(if (checked) colors.primary else colors.surface)
            .border(1.dp, colors.primary, MissNgocTheme.shapes.pill)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = Dimens.space16),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.space6),
    ) {
        val tint = if (checked) colors.onPrimary else colors.primary
        if (icon != null) Icon(painterResource(icon), null, Modifier.size(Dimens.fieldIcon), tint = tint)
        Text(label, style = MaterialTheme.typography.labelLarge, color = tint, maxLines = 1)
    }
}

/**
 * A field (48dp, `Field` shape) showing the chosen value. Short lists open a menu; long ones ([searchable]) a sheet
 * with search, as UI-COMPONENTS.md says.
 */
@Composable
fun <T> SelectField(
    label: String,
    choices: List<Choice<T>>,
    selected: T?,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = label,
    searchable: Boolean = choices.size > 8,
    enabled: Boolean = true,
) {
    val colors = MissNgocTheme.colors
    var open by rememberSaveable { mutableStateOf(false) }
    val current = choices.firstOrNull { it.value == selected }?.label
    Box(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = Dimens.buttonHeight)
                .clip(MissNgocTheme.shapes.field)
                .background(colors.surface)
                .border(1.dp, colors.iconMuted, MissNgocTheme.shapes.field)
                .clickable(enabled = enabled, role = Role.DropdownList) { open = true }
                .semantics { contentDescription = label; stateDescription = current ?: placeholder }
                .padding(horizontal = Dimens.space16, vertical = Dimens.space12),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                current ?: placeholder,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (current != null) FontWeight.Medium else FontWeight.Normal),
                color = if (current != null) colors.text else colors.muted,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(painterResource(R.drawable.ic_down), null, Modifier.size(Dimens.fieldIcon), tint = colors.iconMuted)
        }
        if (searchable) {
            if (open) OptionSheet(label, choices, selected, onSelect = { onSelect(it); open = false }, onDismiss = { open = false })
        } else {
            ChoiceMenu(open, choices, selected, onSelect = { onSelect(it); open = false }, onDismiss = { open = false })
        }
    }
}

@Composable
private fun <T> ChoiceMenu(open: Boolean, choices: List<Choice<T>>, selected: T?, onSelect: (T) -> Unit, onDismiss: () -> Unit) {
    val colors = MissNgocTheme.colors
    DropdownMenu(expanded = open, onDismissRequest = onDismiss, containerColor = colors.surface, shape = MissNgocTheme.shapes.panel) {
        choices.forEach { choice ->
            val chosen = choice.value == selected
            DropdownMenuItem(
                text = {
                    Text(
                        choice.label,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Normal),
                        color = if (chosen) colors.primary else colors.text,
                    )
                },
                onClick = { onSelect(choice.value) },
                modifier = Modifier.heightIn(min = Dimens.minTouch),
            )
        }
    }
}

/** Bottom sheet with a search field over the options: class, teacher, student pickers. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> OptionSheet(
    title: String,
    choices: List<Choice<T>>,
    selected: T?,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
    /** A button under the list, for sheets that pick first and act after ("Chuyển"). */
    footer: (@Composable () -> Unit)? = null,
) {
    val colors = MissNgocTheme.colors
    var query by rememberSaveable { mutableStateOf("") }
    val shown = remember(choices, query) { choices.filter { matches(query, it.label) } }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
        scrimColor = colors.scrim,
    ) {
        Column(Modifier.navigationBarsPadding().padding(horizontal = Dimens.space16)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = colors.heading)
            SearchField(query, { query = it }, stringResource(R.string.search_placeholder), Modifier.padding(vertical = Dimens.space12))
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
                items(shown, key = { it.value.toString() + it.label }) { choice ->
                    val chosen = choice.value == selected
                    Text(
                        choice.label,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Normal),
                        color = if (chosen) colors.primary else colors.text,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = Dimens.minTouch)
                            .clickable(role = Role.Button) { onSelect(choice.value) }
                            .padding(vertical = Dimens.space12),
                    )
                }
            }
            if (footer != null) Box(Modifier.fillMaxWidth().padding(vertical = Dimens.space12)) { footer() }
        }
    }
}

@Preview(widthDp = 360)
@Composable
private fun InputsPreview() = MissNgocTheme {
    Column(Modifier.padding(Dimens.space16), verticalArrangement = Arrangement.spacedBy(Dimens.space12)) {
        SearchField("nguyen", {}, "Tìm theo tên")
        SelectField("Chọn lớp", listOf(Choice("a", "Lớp 6A"), Choice("b", "Lớp 7B")), "a", {})
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.space8)) {
            FilterMenu("Trạng thái", listOf(Choice("ALL", "Tất cả (28)")), "ALL", {}, isDefault = true)
            FilterMenu("Sắp xếp", listOf(Choice(1, "Điểm cao → thấp")), 1, {})
        }
    }
}
