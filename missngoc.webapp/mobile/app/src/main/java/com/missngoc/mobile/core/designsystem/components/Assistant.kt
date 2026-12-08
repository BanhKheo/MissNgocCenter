package com.missngoc.mobile.core.designsystem.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme
import com.missngoc.mobile.core.designsystem.theme.animationsEnabled
import kotlinx.coroutines.delay

/**
 * Extra space at the bottom of scrolling content while the Trợ lý AI button floats over it (84dp), so the button
 * covers nothing. 0 where the button is hidden. Read by [AdaptiveList], [SaveBar] and screens that scroll.
 */
val LocalFabSpace = compositionLocalOf { 0.dp }

/** Space the button takes: 52dp plus 16dp each side. */
val FAB_SPACE: Dp = 84.dp

/** The Trợ lý AI button: 52dp circle in `accent`, spark icon, "Mở Trợ lý AI". */
@Composable
fun AssistantFab(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MissNgocTheme.colors
    FloatingActionButton(
        onClick = onClick,
        modifier = modifier.size(52.dp),
        shape = CircleShape,
        containerColor = colors.accent,
        contentColor = colors.onAccent,
    ) {
        Icon(painterResource(R.drawable.ic_spark), stringResource(R.string.ai_open), Modifier.size(Dimens.barIcon))
    }
}

/** The assistant's colored orb (cyan, blue, pink and light), turning slowly; still when animations are removed. */
@Composable
fun AssistantOrb(modifier: Modifier = Modifier, size: Dp = 112.dp, animate: Boolean = animationsEnabled()) {
    val angle = if (animate) {
        val turn = rememberInfiniteTransition(label = "orb")
        turn.animateFloat(0f, 360f, infiniteRepeatable(tween(12_000, easing = LinearEasing), RepeatMode.Restart), label = "orb-angle").value
    } else 0f
    // Soft, blurred orb (blur needs Android 12+; older phones get the faded colors only)
    Canvas(modifier.size(size).rotate(angle).blur(size * 0.09f, BlurredEdgeTreatment.Unbounded).alpha(0.7f).clearAndSetSemantics { }) {
        val r = this.size.minDimension / 2
        drawCircle(Brush.linearGradient(listOf(OrbBlue, OrbCyan), Offset(0f, 0f), Offset(r * 2, r * 2)), r)
        drawCircle(Brush.radialGradient(listOf(OrbPink, Color.Transparent), Offset(r * 1.5f, r * 1.4f), r * 0.9f), r)
        drawCircle(Brush.radialGradient(listOf(OrbCyan, Color.Transparent), Offset(r * 0.5f, r * 1.5f), r * 0.8f), r)
        drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.85f), Color.Transparent), Offset(r * 0.7f, r * 0.6f), r * 0.55f), r)
    }
}

private val OrbCyan = Color(0xFF36CFC9)
private val OrbBlue = Color(0xFF2F54EB)
private val OrbPink = Color(0xFFF759AB)

/**
 * Text typed one character at a time after [delayMs]; [chars] are user-perceived characters, so a letter with its
 * marks is never split. The untyped rest keeps its place, so the line does not move. TalkBack reads the whole text
 * at once; with animations removed the whole text shows at once.
 */
@Composable
fun TypedText(
    text: String,
    chars: List<String>,
    modifier: Modifier = Modifier,
    delayMs: Long = 0,
    stepMs: Long = 34,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
    color: Color = MissNgocTheme.colors.text,
    animate: Boolean = animationsEnabled(),
    /** Changes to type again from the start. */
    restartKey: Any = Unit,
) {
    var shown by rememberSaveable(text, restartKey) { mutableIntStateOf(if (animate) 0 else chars.size) }
    LaunchedEffect(text, restartKey, animate) {
        if (!animate || shown >= chars.size) {
            shown = chars.size
            return@LaunchedEffect
        }
        if (shown == 0) delay(delayMs)
        while (shown < chars.size) {
            delay(stepMs)
            shown++
        }
    }
    Text(
        typedString(chars, shown),
        modifier.semantics { contentDescription = text },
        style = style,
        color = color,
        textAlign = TextAlign.Center,
    )
}

/** The typed part, then the rest drawn transparent so it keeps its place. */
private fun typedString(chars: List<String>, shown: Int): AnnotatedString = buildAnnotatedString {
    append(chars.take(shown).joinToString(""))
    withStyle(SpanStyle(color = Color.Transparent)) { append(chars.drop(shown).joinToString("")) }
}

/** A suggestion pill around the orb: short label; the full question is what is sent. */
data class WelcomePill(val label: String, val question: String, @DrawableRes val icon: Int)

/**
 * The chat before the first question: orb, four suggestion pills, the greeting typed by time of day, then
 * "Mình giúp gì được cho bạn?". [restartKey] changes on each opening so the greeting types again.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AssistantWelcome(
    greeting: String,
    greetingChars: List<String>,
    question: String,
    questionChars: List<String>,
    greetingDelayMs: Long,
    questionDelayMs: Long,
    pills: List<WelcomePill>,
    disabled: Boolean,
    onAsk: (String) -> Unit,
    modifier: Modifier = Modifier,
    restartKey: Any = Unit,
    animate: Boolean = animationsEnabled(),
) {
    val colors = MissNgocTheme.colors
    Column(
        modifier.fillMaxWidth().padding(Dimens.space16),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Dimens.space16),
    ) {
        AssistantOrb(animate = animate)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Dimens.space8, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(Dimens.space8),
        ) {
            pills.forEach { pill -> SuggestionPill(pill, enabled = !disabled) { onAsk(pill.question) } }
        }
        TypedText(
            greeting, greetingChars, delayMs = greetingDelayMs, style = MaterialTheme.typography.bodyLarge,
            color = colors.muted, animate = animate, restartKey = restartKey,
        )
        TypedText(
            question, questionChars, Modifier.semantics { heading() }, delayMs = questionDelayMs,
            style = MaterialTheme.typography.titleLarge, color = colors.heading, animate = animate, restartKey = restartKey,
        )
    }
}

@Composable
private fun SuggestionPill(pill: WelcomePill, enabled: Boolean, onClick: () -> Unit) {
    val colors = MissNgocTheme.colors
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = colors.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.border),
        modifier = Modifier.heightIn(min = Dimens.minTouch).semantics { contentDescription = pill.question },
    ) {
        androidx.compose.foundation.layout.Row(
            Modifier.padding(horizontal = Dimens.space16, vertical = Dimens.space12),
            horizontalArrangement = Arrangement.spacedBy(Dimens.space8),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(pill.icon), null, Modifier.size(Dimens.fieldIcon), tint = if (enabled) colors.primary else colors.muted)
            Text(pill.label, style = MaterialTheme.typography.bodyMedium, color = if (enabled) colors.text else colors.muted)
        }
    }
}

@Preview(widthDp = 411, heightDp = 600)
@Composable
private fun AssistantWelcomePreview() = MissNgocTheme {
    Box(Modifier.padding(Dimens.space16)) {
        val greeting = "Chào buổi sáng, Lan!"
        val question = "Mình giúp gì được cho bạn?"
        AssistantWelcome(
            greeting, greeting.map { it.toString() }, question, question.map { it.toString() }, 0, 0,
            listOf(WelcomePill("Tạo buổi học", "?", R.drawable.ic_calendar), WelcomePill("Chấm bài", "?", R.drawable.ic_camera)),
            disabled = false, onAsk = {}, animate = false,
        )
    }
}

@Preview
@Composable
private fun AssistantFabPreview() = MissNgocTheme { Box(Modifier.padding(Dimens.space16)) { AssistantFab({}) } }
