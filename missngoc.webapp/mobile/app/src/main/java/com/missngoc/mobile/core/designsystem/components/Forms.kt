package com.missngoc.mobile.core.designsystem.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.isCompactWidth
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme
import com.missngoc.mobile.core.util.dateOfUtcMillis
import com.missngoc.mobile.core.util.utcMillisOf
import com.missngoc.mobile.util.formatDate
import java.util.Locale

/**
 * A form screen: full screen with Đóng, title and "Lưu" on a compact window; a dialog of at most 560dp on a wider
 * one, with "Huỷ" and "Lưu" under the fields. The server's refusal shows as [error] at the top; the fields stay.
 */
@Composable
fun FormScaffold(
    title: String,
    onClose: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
    saving: Boolean = false,
    saveEnabled: Boolean = true,
    error: String? = null,
    saveLabel: String = stringResource(R.string.save),
    content: @Composable () -> Unit,
) {
    val colors = MissNgocTheme.colors
    val fields = @Composable { inner: Modifier ->
        Column(
            inner.verticalScroll(rememberScrollState()).padding(Dimens.screenPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.space16),
        ) {
            if (error != null) Banner(error, BannerTone.Error)
            content()
        }
    }
    if (isCompactWidth) {
        Column(modifier.fillMaxSize().background(colors.bg).imePadding()) {
            MissNgocTopBar(
                title = title,
                onBack = onClose,
                backIcon = R.drawable.ic_close,
                backLabel = stringResource(R.string.close),
                actions = {
                    PrimaryButton(saveLabel, onSave, Modifier.padding(end = Dimens.space8), enabled = saveEnabled, loading = saving)
                },
            )
            fields(Modifier.weight(1f).fillMaxWidth().navigationBarsPadding())
        }
    } else {
        Box(
            modifier.fillMaxSize().background(colors.scrim).windowInsetsPadding(WindowInsets.safeDrawing).imePadding(),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                Modifier.padding(Dimens.space16).widthIn(max = 560.dp).fillMaxWidth(),
                shape = MissNgocTheme.shapes.panel,
                color = colors.surface,
            ) {
                Column {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.heading,
                        modifier = Modifier.padding(start = Dimens.space24, end = Dimens.space24, top = Dimens.space20),
                    )
                    fields(Modifier.weight(1f, fill = false).fillMaxWidth().padding(horizontal = Dimens.space8))
                    Row(
                        Modifier.fillMaxWidth().padding(Dimens.space16),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.space8, Alignment.End),
                    ) {
                        SecondaryButton(stringResource(R.string.cancel), onClose)
                        PrimaryButton(saveLabel, onSave, enabled = saveEnabled, loading = saving)
                    }
                }
            }
        }
    }
}

/** A hint under a field, in `muted`: "Không bắt buộc, không trùng với lớp khác". */
@Composable
fun FieldHint(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MissNgocTheme.colors.muted, modifier = modifier)
}

/** A field's label above any control that is not a text field (chips, pickers), as [LabeledField] does. */
@Composable
fun FieldGroup(label: String, modifier: Modifier = Modifier, hint: String? = null, error: String? = null, content: @Composable () -> Unit) {
    val colors = MissNgocTheme.colors
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Dimens.space6)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.text)
        content()
        when {
            error != null -> Text(error, style = MaterialTheme.typography.bodySmall, color = colors.danger)
            hint != null -> FieldHint(hint)
        }
    }
}

/**
 * Leaving with unsaved changes, including the Back gesture: "Còn thay đổi chưa lưu" with "Ở lại" / "Rời trang"
 * (web: useUnsavedGuard). [onLeave] runs when the person leaves anyway.
 */
@Composable
fun UnsavedGuard(dirty: Boolean, asking: Boolean, onAsk: () -> Unit, onStay: () -> Unit, onLeave: () -> Unit) {
    BackHandler(enabled = dirty, onBack = onAsk)
    if (asking) {
        ConfirmDialog(
            title = stringResource(R.string.unsaved_title),
            text = stringResource(R.string.unsaved_text),
            confirmLabel = stringResource(R.string.leave_page),
            dismissLabel = stringResource(R.string.stay),
            onConfirm = onLeave,
            onDismiss = onStay,
            destructive = true,
        )
    }
}

/** On/off row with a checkbox, 48dp: "Còn lại: Có mặt", "Hiển thị học sinh đã nghỉ / đã chuyển lớp". */
@Composable
fun CheckboxRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val colors = MissNgocTheme.colors
    Row(
        modifier
            .heightIn(min = Dimens.minTouch)
            .clip(MissNgocTheme.shapes.small)
            .toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = onChange)
            .padding(end = Dimens.space8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            modifier = Modifier.padding(Dimens.space12),
            colors = CheckboxDefaults.colors(checkedColor = colors.primary, uncheckedColor = colors.iconMuted, checkmarkColor = colors.onPrimary),
        )
        Text(label, style = MaterialTheme.typography.bodyMedium, color = if (enabled) colors.text else colors.muted)
    }
}

/** Several of a few options, as chips that wrap: "Thứ học trong tuần". Selected: `primarySoft` and `primary`. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> MultiChoiceChips(
    choices: List<Choice<T>>,
    selected: Collection<T>,
    onToggle: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(Dimens.space8), verticalArrangement = Arrangement.spacedBy(Dimens.space8)) {
        choices.forEach { choice ->
            val on = choice.value in selected
            ToggleChip(choice.label, on, enabled, role = Role.Checkbox) { onToggle(choice.value) }
        }
    }
}

/** Two or three options of equal weight: "Gần nhất trước" / "Theo số buổi", "A–D" / "A–E". */
@Composable
fun <T> SegmentedChoice(choices: List<Choice<T>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Row(modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(Dimens.space8)) {
        choices.forEach { choice ->
            ToggleChip(choice.label, choice.value == selected, enabled, role = Role.RadioButton) { onSelect(choice.value) }
        }
    }
}

@Composable
private fun ToggleChip(label: String, on: Boolean, enabled: Boolean, role: Role, onClick: () -> Unit) {
    val colors = MissNgocTheme.colors
    val base = Modifier
        .heightIn(min = Dimens.minTouch)
        .clip(MissNgocTheme.shapes.pill)
        .background(if (on) colors.primarySoft else colors.surface)
        .border(1.dp, if (on) colors.primary else colors.border, MissNgocTheme.shapes.pill)
    val clickable = if (role == Role.RadioButton) {
        base.selectable(selected = on, enabled = enabled, role = role, onClick = onClick)
    } else {
        base.toggleable(value = on, enabled = enabled, role = role, onValueChange = { onClick() })
    }
    Box(clickable.padding(horizontal = Dimens.space16), contentAlignment = Alignment.Center) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium),
            color = when {
                !enabled -> colors.muted
                on -> colors.primary
                else -> colors.text
            },
        )
    }
}

/** A read-only field that opens a picker: 48dp, `Field` shape, value or placeholder, an icon on the right. */
@Composable
private fun PickerField(
    label: String,
    value: String?,
    placeholder: String,
    icon: Int,
    enabled: Boolean,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    onClear: (() -> Unit)? = null,
) {
    val colors = MissNgocTheme.colors
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = Dimens.buttonHeight)
            .clip(MissNgocTheme.shapes.field)
            .background(colors.surface)
            .border(1.dp, colors.iconMuted, MissNgocTheme.shapes.field)
            .clickable(enabled = enabled, role = Role.Button, onClick = onOpen)
            .semantics { contentDescription = label; stateDescription = value ?: placeholder }
            .padding(start = Dimens.space16, end = Dimens.space4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            value ?: placeholder,
            style = MaterialTheme.typography.bodyMedium,
            color = if (value != null && enabled) colors.text else colors.muted,
            modifier = Modifier.weight(1f).padding(vertical = Dimens.space12),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (onClear != null && value != null && enabled) {
            IconButton(onClick = onClear) {
                Icon(painterResource(R.drawable.ic_close_circle_filled), stringResource(R.string.clear_value, label), Modifier.size(Dimens.fieldIcon), tint = colors.iconMuted)
            }
        } else {
            Icon(painterResource(icon), null, Modifier.padding(Dimens.space12).size(Dimens.fieldIcon), tint = colors.iconMuted)
        }
    }
}

/** A calendar date ("yyyy-MM-dd"), shown as dd/MM/yyyy, chosen with the Material date picker. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(
    label: String,
    value: String?,
    onChange: (String?) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = label,
    clearable: Boolean = false,
    enabled: Boolean = true,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    PickerField(label, value?.let(::formatDate), placeholder, R.drawable.ic_calendar, enabled, { open = true }, modifier, if (clearable) ({ onChange(null) }) else null)
    if (open) {
        val state = rememberDatePickerState(initialSelectedDateMillis = value?.let(::utcMillisOf))
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                MissNgocTextButton(stringResource(R.string.choose), {
                    state.selectedDateMillis?.let { onChange(dateOfUtcMillis(it)) }
                    open = false
                })
            },
            dismissButton = { MissNgocTextButton(stringResource(R.string.cancel), { open = false }) },
        ) { DatePicker(state) }
    }
}

/**
 * A month ("yyyy-MM"), shown as MM/yyyy (web: `DatePicker picker="month"`). Material has no month picker, so a dialog
 * shows the year with arrows and its twelve months; choosing one closes it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MonthField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    var open by rememberSaveable { mutableStateOf(false) }
    val shown = value.split("-").let { if (it.size == 2) "${it[1]}/${it[0]}" else value }
    PickerField(label, shown, label, R.drawable.ic_calendar, enabled, { open = true }, modifier)
    if (!open) return
    val (year0, month0) = value.split("-").map { it.toInt() }
    var year by rememberSaveable { mutableIntStateOf(year0) }
    val colors = MissNgocTheme.colors
    Dialog(onDismissRequest = { open = false }) {
        Surface(Modifier.widthIn(max = 360.dp), shape = MissNgocTheme.shapes.panel, color = colors.surface) {
            Column(Modifier.padding(Dimens.space16), verticalArrangement = Arrangement.spacedBy(Dimens.space12)) {
                Text(label, style = MaterialTheme.typography.titleMedium, color = colors.heading)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { year-- }) {
                        Icon(painterResource(R.drawable.ic_left), stringResource(R.string.previous_year), Modifier.size(Dimens.fieldIcon), tint = colors.iconMuted)
                    }
                    Text(
                        year.toString(),
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        color = colors.heading,
                        modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                    IconButton(onClick = { year++ }) {
                        Icon(painterResource(R.drawable.ic_right), stringResource(R.string.next_year), Modifier.size(Dimens.fieldIcon), tint = colors.iconMuted)
                    }
                }
                FlowRow(
                    Modifier.fillMaxWidth().selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.space8),
                    verticalArrangement = Arrangement.spacedBy(Dimens.space8),
                    maxItemsInEachRow = 3,
                ) {
                    (1..12).forEach { m ->
                        val on = year == year0 && m == month0
                        Box(
                            Modifier
                                .weight(1f)
                                .heightIn(min = Dimens.minTouch)
                                .clip(MissNgocTheme.shapes.pill)
                                .background(if (on) colors.primary else colors.surface)
                                .border(1.dp, if (on) colors.primary else colors.border, MissNgocTheme.shapes.pill)
                                .selectable(selected = on, role = Role.RadioButton) {
                                    onChange(String.format(Locale.US, "%04d-%02d", year, m))
                                    open = false
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                stringResource(R.string.month_name, m),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (on) colors.onPrimary else colors.text,
                            )
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    MissNgocTextButton(stringResource(R.string.cancel), { open = false })
                }
            }
        }
    }
}

/** Rounds a picked time to 5 minutes, as the web's pickers step (18:07 → 18:05, 18:58 → 18:55). */
fun fiveMinutes(hour: Int, minute: Int): String = String.format(Locale.US, "%02d:%02d", hour, minute / 5 * 5)

/**
 * Start and end time, "HH:mm – HH:mm": the Material time picker for the start, then for the end, so both are set
 * or neither. [onChange] gets nulls when cleared.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeRangeField(
    label: String,
    start: String?,
    end: String?,
    onChange: (String?, String?) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    // 0: closed, 1: picking the start, 2: picking the end
    var step by rememberSaveable { mutableIntStateOf(0) }
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    val value = if (start != null && end != null) "$start – $end" else null
    PickerField(label, value, stringResource(R.string.time_range_placeholder), R.drawable.ic_clock, enabled, { step = 1 }, modifier, { onChange(null, null) })
    if (step != 0) {
        val initial = (if (step == 1) start else end)?.split(":")?.map { it.toInt() }
        val state = rememberTimePickerState(initial?.get(0) ?: 18, initial?.get(1) ?: 0, is24Hour = true)
        val colors = MissNgocTheme.colors
        Dialog(onDismissRequest = { step = 0 }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(Modifier.padding(Dimens.space16).widthIn(max = 400.dp), shape = MissNgocTheme.shapes.panel, color = colors.surface) {
                Column(Modifier.padding(Dimens.space20), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        stringResource(if (step == 1) R.string.time_start else R.string.time_end),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.heading,
                        modifier = Modifier.fillMaxWidth().padding(bottom = Dimens.space16),
                    )
                    TimePicker(state)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        MissNgocTextButton(stringResource(R.string.cancel), { step = 0 })
                        MissNgocTextButton(stringResource(R.string.choose), {
                            val time = fiveMinutes(state.hour, state.minute)
                            if (step == 1) {
                                picked = time
                                step = 2
                            } else {
                                onChange(picked ?: start, time)
                                step = 0
                            }
                        })
                    }
                }
            }
        }
    }
}

/** One attendance or homework code: bold code over label, colors from the server's template. */
data class CodeChip(val code: String, val label: String, val fill: Color? = null, val font: Color? = null)

/**
 * One-tap code buttons (web: `.att-chip`): 48dp targets that wrap. Selected: the code's own colors, or `primary`.
 * Tapping the selected code clears it. A group named [groupLabel] ("Điểm danh {student}") of radio buttons.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CodeChips(groupLabel: String, codes: List<CodeChip>, selected: String?, onTap: (String) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val colors = MissNgocTheme.colors
    val chosen = stringResource(R.string.chosen)
    val notChosen = stringResource(R.string.not_chosen)
    FlowRow(
        modifier.semantics { contentDescription = groupLabel }.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(Dimens.space6),
        verticalArrangement = Arrangement.spacedBy(Dimens.space6),
    ) {
        codes.forEach { c ->
            val on = c.code == selected
            val fill = if (on) c.fill ?: colors.primary else colors.surface
            val text = if (on) c.font ?: (if (c.fill == null) colors.onPrimary else colors.text) else colors.text
            Row(
                Modifier
                    .heightIn(min = Dimens.minTouch)
                    .clip(MissNgocTheme.shapes.field)
                    .background(fill)
                    .border(1.dp, if (on) c.font ?: c.fill ?: colors.primary else colors.border, MissNgocTheme.shapes.field)
                    .selectable(selected = on, enabled = enabled, role = Role.RadioButton) { onTap(c.code) }
                    .clearAndSetSemantics {
                        contentDescription = "${c.code}, ${c.label}"
                        stateDescription = if (on) chosen else notChosen
                    }
                    .padding(horizontal = Dimens.space12),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.space6),
            ) {
                Text(c.code, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = text)
                Text(c.label, style = MaterialTheme.typography.bodySmall, color = text)
            }
        }
    }
}

/**
 * At the bottom, in place of the bottom bar (web: `.save-bar`): "3 học sinh có thay đổi chưa lưu" (a polite live
 * region), "Bỏ thay đổi" while there are changes, "Lưu".
 */
@Composable
fun SaveBar(
    text: String,
    dirty: Boolean,
    onDiscard: (() -> Unit)?,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
    saving: Boolean = false,
    saveLabel: String = stringResource(R.string.save),
    /** Đáp án saves a new version without edits too. */
    saveEnabled: Boolean = dirty,
) {
    val colors = MissNgocTheme.colors
    Surface(modifier.fillMaxWidth(), color = colors.surface) {
        Column(Modifier.navigationBarsPadding().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
            HorizontalDivider(thickness = 1.dp, color = colors.border)
            Row(
                // The Trợ lý AI button sits at the bottom right: the bar leaves room for it when it shows
                Modifier.fillMaxWidth().padding(
                    start = Dimens.space16,
                    end = Dimens.space16 + if (LocalFabSpace.current > 0.dp) SAVE_BAR_FAB_GAP else 0.dp,
                    top = Dimens.space8,
                    bottom = Dimens.space8,
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.space8),
            ) {
                Text(
                    text,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (dirty) FontWeight.SemiBold else FontWeight.Normal),
                    color = if (dirty) colors.heading else colors.muted,
                    modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                )
                if (dirty && onDiscard != null) SecondaryButton(stringResource(R.string.discard_changes), onDiscard, enabled = !saving)
                PrimaryButton(saveLabel, onSave, enabled = saveEnabled, loading = saving, icon = R.drawable.ic_save)
            }
        }
    }
}

/** The 3dp `primary` line on the left of an edited row (web: `.att-row.edited`). */
fun Modifier.editedLine(edited: Boolean, color: Color): Modifier = if (!edited) this else drawBehind {
    drawLine(color, Offset(1.5.dp.toPx(), 0f), Offset(1.5.dp.toPx(), size.height), strokeWidth = 3.dp.toPx())
}

@Preview(widthDp = 360)
@Composable
private fun FormsPreview() = MissNgocTheme {
    Column(Modifier.padding(Dimens.space16), verticalArrangement = Arrangement.spacedBy(Dimens.space12)) {
        MultiChoiceChips(listOf(Choice(1, "T2"), Choice(2, "T3"), Choice(3, "T4")), listOf(2), {})
        SegmentedChoice(listOf(Choice(0, "Gần nhất trước"), Choice(1, "Theo số buổi")), 0, {})
        CodeChips("Điểm danh An", listOf(CodeChip("C", "Có mặt"), CodeChip("V", "Vắng")), "C", {})
        CheckboxRow("Còn lại: Có mặt", true, {})
        DateField("Ngày kiểm tra", "2026-11-24", {})
        TimeRangeField("Giờ học", "18:00", "19:30", { _, _ -> })
        SaveBar("3 học sinh có thay đổi chưa lưu", true, {}, {})
    }
}

/** Room the save bar leaves on its right for the Trợ lý AI button (UI-COMPONENTS.md, SaveBar). */
private val SAVE_BAR_FAB_GAP = 76.dp
