package com.missngoc.mobile.core.designsystem.components

import android.text.InputType
import android.view.inputmethod.EditorInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.PlatformTextInputMethodRequest
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A wavy underline on one line: columns [from, to), zero-based; red for an error, gold for a warning. */
data class CodeMark(val from: Int, val to: Int, val error: Boolean)

/** Asks the editor to put the cursor on a problem and scroll to it ([CodeEditorController.reveal]). */
@Stable
class CodeEditorController {
    internal var request by mutableIntStateOf(0)
        private set
    internal var line by mutableIntStateOf(1)
        private set

    /** Focus the editor and scroll to 1-based [line]; the caller has already set the selection. */
    fun reveal(line: Int) {
        this.line = line
        request++
    }
}

/** Sources longer than this are colored on a background thread (UI-COMPONENTS.md `CodeEditor`). */
private const val SYNC_LIMIT = 3_000

/**
 * The web's DslEditor: monospace source with line numbers, syntax colors from [highlight], wavy underlines for
 * [marks] (keyed by 1-based line) and a colored line number on lines with problems. Scrolls both ways; lines never
 * wrap. The keyboard gets no autocorrect and no suggestions.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun CodeEditor(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    highlight: (String) -> List<AnnotatedString.Range<SpanStyle>>,
    marks: Map<Int, List<CodeMark>>,
    label: String,
    modifier: Modifier = Modifier,
    controller: CodeEditorController = remember { CodeEditorController() },
    readOnly: Boolean = false,
) {
    val colors = MissNgocTheme.colors
    val style = remember(colors) {
        TextStyle(
            fontFamily = FontFamily.Monospace,
            fontSize = 14.sp,
            lineHeight = 22.sp,
            color = colors.text,
            lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
        )
    }
    val text = value.text
    val spans = rememberHighlight(text, highlight)
    val lineCount = remember(text) { text.count { it == '\n' } + 1 }
    val vScroll = rememberScrollState()
    val hScroll = rememberScrollState()
    val focus = remember { FocusRequester() }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val density = LocalDensity.current

    LaunchedEffect(controller.request) {
        if (controller.request == 0) return@LaunchedEffect
        runCatching { focus.requestFocus() }
        val l = layout ?: return@LaunchedEffect
        val index = (controller.line - 1).coerceIn(0, l.lineCount - 1)
        val lineHeight = with(density) { 22.sp.toPx() }
        vScroll.animateScrollTo((l.getLineTop(index) - 4 * lineHeight).toInt().coerceAtLeast(0))
        val x = l.getHorizontalPosition(value.selection.start.coerceIn(0, text.length), true)
        hScroll.animateScrollTo((x - with(density) { 48.dp.toPx() }).toInt().coerceAtLeast(0))
    }

    val gutter = remember(lineCount, marks, colors) {
        buildAnnotatedString {
            for (i in 1..lineCount) {
                val m = marks[i]
                val color = when {
                    m == null -> colors.iconMuted
                    m.any { it.error } -> colors.danger
                    else -> colors.warning
                }
                withStyle(SpanStyle(color = color)) { append(i.toString()) }
                if (i < lineCount) append('\n')
            }
        }
    }
    val transformation = remember(spans) {
        VisualTransformation { t -> TransformedText(AnnotatedString(t.text, spans.filter { it.end <= t.length }), OffsetMapping.Identity) }
    }

    BoxWithConstraints(
        modifier
            .clip(MissNgocTheme.shapes.field)
            .background(colors.surface)
            .border(1.dp, colors.border, MissNgocTheme.shapes.field),
    ) {
        val viewport = maxHeight
        val width = maxWidth
        Row(Modifier.fillMaxSize().verticalScroll(vScroll)) {
            Text(
                gutter,
                style = style.copy(textAlign = TextAlign.End),
                modifier = Modifier
                    .background(colors.tableHead)
                    .padding(horizontal = Dimens.space8, vertical = Dimens.space8)
                    .clearAndSetSemantics {}, // line numbers are not read aloud
            )
            Box(Modifier.horizontalScroll(hScroll)) {
                InterceptPlatformTextInput(
                    interceptor = { request, next ->
                        next.startInputMethod(
                            object : PlatformTextInputMethodRequest {
                                override fun createInputConnection(outAttributes: EditorInfo) =
                                    request.createInputConnection(outAttributes).also {
                                        outAttributes.inputType = outAttributes.inputType or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                                    }
                            },
                        )
                    },
                ) {
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        readOnly = readOnly,
                        textStyle = style,
                        cursorBrush = SolidColor(colors.primary),
                        visualTransformation = transformation,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.None,
                            autoCorrectEnabled = false,
                            keyboardType = KeyboardType.Text,
                        ),
                        onTextLayout = { layout = it },
                        modifier = Modifier
                            .widthIn(min = width - 48.dp)
                            .heightIn(min = viewport)
                            .focusRequester(focus)
                            .semantics { contentDescription = label }
                            .padding(horizontal = Dimens.space8, vertical = Dimens.space8)
                            .drawWithContent {
                                drawContent()
                                val l = layout ?: return@drawWithContent
                                drawMarks(l, text, marks, colors.danger, colors.warning)
                            },
                    )
                }
            }
        }
    }
}

/** Colors for [text]: at once for short sources, on a background thread for long ones (keeping the unchanged start). */
@Composable
private fun rememberHighlight(text: String, highlight: (String) -> List<AnnotatedString.Range<SpanStyle>>): List<AnnotatedString.Range<SpanStyle>> {
    if (text.length <= SYNC_LIMIT) return remember(text, highlight) { highlight(text) }
    var done by remember { mutableStateOf<Pair<String, List<AnnotatedString.Range<SpanStyle>>>?>(null) }
    LaunchedEffect(text, highlight) {
        done = text to withContext(Dispatchers.Default) { highlight(text) }
    }
    val last = done ?: return emptyList()
    if (last.first == text) return last.second
    // Until the new colors are ready, keep those of the part before the first change
    val same = last.first.commonPrefixWith(text).length
    return last.second.filter { it.end <= same }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawMarks(
    layout: TextLayoutResult,
    text: String,
    marks: Map<Int, List<CodeMark>>,
    error: Color,
    warning: Color,
) {
    if (marks.isEmpty()) return
    val starts = IntArray(layout.lineCount)
    var line = 0
    starts[0] = 0
    for (i in text.indices) if (text[i] == '\n' && line + 1 < starts.size) starts[++line] = i + 1
    val amplitude = 1.5.dp.toPx()
    val wave = 4.dp.toPx()
    val stroke = Stroke(width = 1.2.dp.toPx())
    for ((lineNo, list) in marks) {
        val index = lineNo - 1
        if (index !in 0 until layout.lineCount) continue
        val lineStart = starts[index]
        val lineEnd = layout.getLineEnd(index, visibleEnd = true)
        val length = lineEnd - lineStart
        val y = layout.getLineBottom(index) - amplitude * 1.5f
        // Errors on top of warnings, as the web's classes
        for (m in list.sortedBy { it.error }) {
            val from = m.from.coerceIn(0, length)
            val to = m.to.coerceIn(from, length)
            val x0 = layout.getHorizontalPosition(lineStart + from, true)
            // Nothing under the mark (a missing "}" at the end of a line): one character's width after it
            val x1 = if (to > from) layout.getHorizontalPosition(lineStart + to, true) else x0 + 8.dp.toPx()
            val path = Path().apply {
                moveTo(x0, y)
                var x = x0
                var up = true
                while (x < x1) {
                    val next = minOf(x + wave / 2, x1)
                    quadraticTo((x + next) / 2, if (up) y - amplitude * 2 else y + amplitude * 2, next, y)
                    x = next
                    up = !up
                }
            }
            drawPath(path, if (m.error) error else warning, style = stroke)
        }
    }
}
