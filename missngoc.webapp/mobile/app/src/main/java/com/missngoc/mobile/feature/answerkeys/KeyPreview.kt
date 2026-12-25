package com.missngoc.mobile.feature.answerkeys

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.components.TitledPanel
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme
import com.missngoc.mobile.data.remote.AnswerKeyGridDto

/** "Mã đề X" or "Mã đề chung". */
@Composable
fun versionLabel(code: String): String =
    if (code.isEmpty()) stringResource(R.string.key_version_common) else stringResource(R.string.key_version_code, code)

/** The answers read from an import, to check against the paper key (web: KeyPreview.tsx). */
@Composable
fun KeyPreview(keys: List<AnswerKeyGridDto>, modifier: Modifier = Modifier) {
    TitledPanel(stringResource(R.string.key_preview_title), modifier) {
        keys.forEach { k ->
            Text(versionLabel(k.versionCode), style = MaterialTheme.typography.titleSmall, color = MissNgocTheme.colors.text)
            KeyItems(k, bracketText = false)
        }
    }
}

/** "7-A 8-B …" in a wrapping row, monospace like the web's `.key-preview`. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KeyItems(key: AnswerKeyGridDto, bracketText: Boolean) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.space12), verticalArrangement = Arrangement.spacedBy(Dimens.space4)) {
        key.items.forEach { item ->
            Text(
                keyPreviewText(item, bracketText),
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = MissNgocTheme.colors.text,
            )
        }
    }
}

/**
 * The AI's keys, one expandable row per version: "Đáp án mã đề 101 (40 câu) — dò lại với đáp án giấy"
 * (AiAnswerModal.tsx's Collapse).
 */
@Composable
fun ExpandableKeys(keys: List<AnswerKeyGridDto>, modifier: Modifier = Modifier) {
    val colors = MissNgocTheme.colors
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Dimens.space8)) {
        keys.forEach { k ->
            var open by rememberSaveable(k.versionCode) { mutableStateOf(false) }
            val which = if (k.versionCode.isEmpty()) stringResource(R.string.ai_key_common) else stringResource(R.string.ai_key_version, k.versionCode)
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = Dimens.minTouch)
                    .clickable(role = Role.Button, onClickLabel = null) { open = !open },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.space8),
            ) {
                Icon(
                    painterResource(R.drawable.ic_right),
                    null,
                    Modifier.size(Dimens.buttonIcon).rotate(if (open) 90f else 0f),
                    tint = colors.iconMuted,
                )
                Text(stringResource(R.string.ai_key_label, which, k.items.size), style = MaterialTheme.typography.bodyMedium, color = colors.text)
            }
            AnimatedVisibility(open) { KeyItems(k, bracketText = true) }
        }
    }
}
