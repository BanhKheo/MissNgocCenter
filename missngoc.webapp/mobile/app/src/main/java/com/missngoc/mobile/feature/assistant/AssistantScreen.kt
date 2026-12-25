package com.missngoc.mobile.feature.assistant

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.components.AssistantOrb
import com.missngoc.mobile.core.designsystem.components.AssistantWelcome
import com.missngoc.mobile.core.designsystem.components.Banner
import com.missngoc.mobile.core.designsystem.components.BannerTone
import com.missngoc.mobile.core.designsystem.components.MissNgocTextButton
import com.missngoc.mobile.core.designsystem.components.MissNgocTopBar
import com.missngoc.mobile.core.designsystem.components.WelcomePill
import com.missngoc.mobile.core.designsystem.isCompactWidth
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme
import java.util.Calendar

data class AssistantActions(
    val text: (String) -> Unit = {},
    val send: (String?) -> Unit = {},
    val reset: () -> Unit = {},
)

/**
 * Trợ lý AI (UI-SCREENS.md section 21): full screen on a phone, a 440dp sheet on the right of a wide window over a
 * scrim that closes it. Back closes it; the chat stays for the next opening.
 */
@Composable
fun AssistantSheet(state: AssistantUiState, actions: AssistantActions, userName: String?, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    if (isCompactWidth) {
        AssistantChat(state, actions, userName, onClose, Modifier.fillMaxSize().background(MissNgocTheme.colors.bg))
    } else {
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MissNgocTheme.colors.scrim)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose),
            )
            AssistantChat(
                state, actions, userName, onClose,
                Modifier.align(Alignment.CenterEnd).width(440.dp).fillMaxHeight().background(MissNgocTheme.colors.bg),
            )
        }
    }
}

@Composable
fun AssistantChat(state: AssistantUiState, actions: AssistantActions, userName: String?, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MissNgocTheme.colors
    val list = rememberLazyListState()
    val count = state.messages.size + (if (state.busy) 1 else 0) + (if (state.error != null) 1 else 0)
    LaunchedEffect(count) { if (state.messages.isNotEmpty() && count > 0) list.animateScrollToItem(count - 1) }
    Column(modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)).imePadding()) {
        MissNgocTopBar(
            title = stringResource(R.string.ai_title),
            onBack = onClose,
            backIcon = R.drawable.ic_close,
            backLabel = stringResource(R.string.close),
            actions = {
                if (state.messages.isNotEmpty()) {
                    MissNgocTextButton(stringResource(R.string.ai_new_chat), actions.reset, enabled = !state.busy, icon = R.drawable.ic_plus)
                }
            },
        )
        val log = stringResource(R.string.ai_log)
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth().semantics { contentDescription = log },
            state = list,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(Dimens.screenPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.space8),
        ) {
            if (state.messages.isEmpty()) {
                item(key = "welcome") { Welcome(state, userName) { actions.send(it) } }
            }
            itemsIndexed(state.messages, key = { i, _ -> "m:$i" }) { _, m -> Bubble(m.content, mine = m.role == "user") }
            if (state.busy) {
                item(key = "waiting") {
                    Row(
                        Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.space8),
                    ) {
                        AssistantOrb(size = 20.dp)
                        Text(stringResource(R.string.ai_waiting), style = MaterialTheme.typography.bodyMedium, color = colors.muted)
                    }
                }
            }
            state.error?.let { error -> item(key = "error") { Banner(error, BannerTone.Error) } }
        }
        Input(state, actions)
    }
}

@Composable
private fun Welcome(state: AssistantUiState, userName: String?, onAsk: (String) -> Unit) {
    // The greeting is decided once per opening, as the web's useState(() => greetingOf(...))
    val greeting = remember(state.openings, userName) { greetingOf(Calendar.getInstance().get(Calendar.HOUR_OF_DAY), userName) }
    val question = stringResource(R.string.ai_how_help)
    AssistantWelcome(
        greeting = greeting,
        greetingChars = remember(greeting) { typedChars(greeting) },
        question = question,
        questionChars = remember(question) { typedChars(question) },
        greetingDelayMs = TYPE_AT_MS,
        questionDelayMs = questionDelayMs(greeting),
        pills = SUGGESTIONS.map { WelcomePill(it.label, it.question, it.icon) },
        disabled = state.paused,
        onAsk = onAsk,
        restartKey = state.openings,
    )
}

/** The user's messages on the right in `primary`; the assistant's on the left on `surface`. */
@Composable
private fun Bubble(text: String, mine: Boolean) {
    val colors = MissNgocTheme.colors
    Box(Modifier.fillMaxWidth(), contentAlignment = if (mine) Alignment.CenterEnd else Alignment.CenterStart) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = if (mine) colors.onPrimary else colors.text,
            modifier = Modifier
                .widthIn(max = 340.dp)
                .clip(MissNgocTheme.shapes.panel)
                .background(if (mine) colors.primary else colors.surface)
                .padding(horizontal = Dimens.space12, vertical = Dimens.space8),
        )
    }
}

@Composable
private fun Input(state: AssistantUiState, actions: AssistantActions) {
    val colors = MissNgocTheme.colors
    Column(Modifier.fillMaxWidth().background(colors.surface).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))) {
        HorizontalDivider(color = colors.border)
        Column(Modifier.padding(Dimens.space12), verticalArrangement = Arrangement.spacedBy(Dimens.space8)) {
            if (state.paused) Banner(stringResource(R.string.ai_paused), BannerTone.Warning)
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(Dimens.space8)) {
                val label = stringResource(R.string.ai_question_label)
                OutlinedTextField(
                    value = state.text,
                    onValueChange = actions.text,
                    modifier = Modifier.weight(1f).heightIn(min = Dimens.minTouch).semantics { contentDescription = label },
                    enabled = !state.paused,
                    placeholder = { Text(stringResource(R.string.ai_question), style = MaterialTheme.typography.bodyMedium) },
                    textStyle = MaterialTheme.typography.bodyMedium,
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    shape = MissNgocTheme.shapes.field,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.primary,
                        unfocusedBorderColor = colors.border,
                        focusedContainerColor = colors.surface,
                        unfocusedContainerColor = colors.surface,
                    ),
                )
                FilledIconButton(
                    onClick = { actions.send(null) },
                    enabled = state.canSend,
                    shape = CircleShape,
                    modifier = Modifier.size(Dimens.minTouch),
                    // Soft circle: pale primary with a primary arrow, not a solid bold fill
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = colors.primarySoft,
                        contentColor = colors.primary,
                        disabledContainerColor = colors.primarySoft.copy(alpha = 0.5f),
                        disabledContentColor = colors.iconMuted,
                    ),
                ) {
                    Icon(painterResource(R.drawable.ic_arrow_left), stringResource(R.string.send), Modifier.size(Dimens.fieldIcon).rotate(90f))
                }
            }
        }
    }
}
