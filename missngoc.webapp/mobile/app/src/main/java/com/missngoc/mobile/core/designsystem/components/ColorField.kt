package com.missngoc.mobile.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme
import com.missngoc.mobile.core.designsystem.theme.serverColor
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The web's ColorSwatch: a swatch and a #RRGGBB field. Tapping the swatch opens a sheet with hue, saturation and
 * brightness sliders; "Xong" applies, closing the sheet keeps the old color. [allowClear] adds "Bỏ màu" (null).
 * The colors are data from the server's templates, not theme tokens.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ColorField(
    label: String,
    value: String?,
    onChange: (String?) -> Unit,
    modifier: Modifier = Modifier,
    allowClear: Boolean = false,
    enabled: Boolean = true,
) {
    val colors = MissNgocTheme.colors
    var open by rememberSaveable { mutableStateOf(false) }
    var typed by rememberSaveable(value) { mutableStateOf(value.orEmpty()) }
    val none = stringResource(R.string.color_none)
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.space8)) {
        Box(
            Modifier
                .size(Dimens.minTouch)
                .clip(MissNgocTheme.shapes.small)
                .clickable(enabled = enabled, role = Role.Button, onClickLabel = stringResource(R.string.color_pick)) { open = true }
                .semantics {
                    contentDescription = label
                    stateDescription = value ?: none
                },
            contentAlignment = Alignment.Center,
        ) {
            Swatch(value, Modifier.size(32.dp))
        }
        OutlinedTextField(
            value = typed,
            onValueChange = { text ->
                val next = text.uppercase(Locale.ROOT).filter { it == '#' || it.isLetterOrDigit() }.take(7)
                typed = next
                normalizeHex(next)?.let(onChange)
                if (next.isEmpty() && allowClear) onChange(null)
            },
            enabled = enabled,
            singleLine = true,
            isError = typed.isNotEmpty() && normalizeHex(typed) == null,
            placeholder = { Text("#RRGGBB", color = colors.muted) },
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false, keyboardType = KeyboardType.Ascii),
            shape = MissNgocTheme.shapes.field,
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedBorderColor = colors.iconMuted,
                focusedBorderColor = colors.primary,
                focusedContainerColor = colors.surface,
                unfocusedContainerColor = colors.surface,
            ),
            modifier = Modifier.width(132.dp).semantics { contentDescription = label },
        )
    }
    if (open) {
        val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { open = false }, sheetState = sheet, containerColor = colors.surface) {
            ColorSheet(label, value, allowClear, onDone = { picked -> open = false; onChange(picked) })
        }
    }
}

@Composable
private fun Swatch(hex: String?, modifier: Modifier) {
    val colors = MissNgocTheme.colors
    val color = serverColor(hex)
    Box(
        modifier
            .clip(MissNgocTheme.shapes.small)
            .background(color ?: colors.surface)
            .border(1.dp, colors.border, MissNgocTheme.shapes.small),
    ) {
        if (color == null) {
            // No color: a diagonal line, as an empty swatch
            Box(Modifier.align(Alignment.Center).width(1.dp).height(40.dp).background(colors.danger))
        }
    }
}

@Composable
private fun ColorSheet(label: String, value: String?, allowClear: Boolean, onDone: (String?) -> Unit) {
    val colors = MissNgocTheme.colors
    val start = remember(value) { hexToHsv(value ?: "#1F44B5") ?: floatArrayOf(225f, 0.83f, 0.71f) }
    var hue by rememberSaveable { mutableFloatStateOf(start[0]) }
    var sat by rememberSaveable { mutableFloatStateOf(start[1]) }
    var bright by rememberSaveable { mutableFloatStateOf(start[2]) }
    val hex = hsvToHex(hue, sat, bright)
    Column(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Dimens.screenPadding, vertical = Dimens.space8),
        verticalArrangement = Arrangement.spacedBy(Dimens.space12),
    ) {
        Text(label, style = MaterialTheme.typography.titleMedium, color = colors.heading)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.space12)) {
            Swatch(hex, Modifier.size(56.dp))
            Text(hex, style = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Monospace), color = colors.text)
        }
        ColorSlider(stringResource(R.string.color_hue), hue, 0f..360f, "${hue.roundToInt()}°") { hue = it }
        ColorSlider(stringResource(R.string.color_saturation), sat, 0f..1f, "${(sat * 100).roundToInt()}%") { sat = it }
        ColorSlider(stringResource(R.string.color_brightness), bright, 0f..1f, "${(bright * 100).roundToInt()}%") { bright = it }
        Row(Modifier.fillMaxWidth().padding(bottom = Dimens.space8), horizontalArrangement = Arrangement.spacedBy(Dimens.space8)) {
            if (allowClear) SecondaryButton(stringResource(R.string.color_clear), { onDone(null) }, Modifier.weight(1f))
            PrimaryButton(stringResource(R.string.color_done), { onDone(hex) }, Modifier.weight(1f))
        }
    }
}

@Composable
private fun ColorSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, shown: String, onChange: (Float) -> Unit) {
    val colors = MissNgocTheme.colors
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.text)
            Text(shown, style = MaterialTheme.typography.bodySmall, color = colors.muted)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = colors.primary, activeTrackColor = colors.primary, inactiveTrackColor = colors.primarySoft),
            modifier = Modifier.semantics { contentDescription = label },
        )
    }
}

/** "#1f44b5", "1F44B5" → "#1F44B5"; null when not six hex digits. */
fun normalizeHex(text: String?): String? {
    val t = text?.trim()?.removePrefix("#") ?: return null
    if (t.length != 6 || !t.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return null
    return "#" + t.uppercase(Locale.ROOT)
}

/** Hue 0–360, saturation and brightness 0–1. */
fun hexToHsv(hex: String): FloatArray? {
    val h = normalizeHex(hex) ?: return null
    val r = h.substring(1, 3).toInt(16) / 255f
    val g = h.substring(3, 5).toInt(16) / 255f
    val b = h.substring(5, 7).toInt(16) / 255f
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val d = max - min
    val hue = when {
        d == 0f -> 0f
        max == r -> 60f * (((g - b) / d) % 6f)
        max == g -> 60f * ((b - r) / d + 2f)
        else -> 60f * ((r - g) / d + 4f)
    }.let { if (it < 0) it + 360f else it }
    return floatArrayOf(hue, if (max == 0f) 0f else d / max, max)
}

fun hsvToHex(hue: Float, saturation: Float, brightness: Float): String {
    val c = brightness * saturation
    val x = c * (1 - abs((hue / 60f) % 2f - 1))
    val m = brightness - c
    val (r, g, b) = when ((hue.coerceIn(0f, 359.999f) / 60f).toInt()) {
        0 -> Triple(c, x, 0f)
        1 -> Triple(x, c, 0f)
        2 -> Triple(0f, c, x)
        3 -> Triple(0f, x, c)
        4 -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    fun part(v: Float) = ((v + m) * 255).roundToInt().coerceIn(0, 255)
    return String.format(Locale.ROOT, "#%02X%02X%02X", part(r), part(g), part(b))
}
