package com.missngoc.mobile.core.designsystem.components

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.theme.MissNgocColors
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme
import com.missngoc.mobile.core.designsystem.theme.TonePair
import com.missngoc.mobile.core.util.ScoreTone
import com.missngoc.mobile.core.util.SubmissionStatus
import com.missngoc.mobile.core.util.scoreTone
import com.missngoc.mobile.util.formatScore
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Arrangement
import com.missngoc.mobile.core.designsystem.theme.Dimens

/** The web's antd tag colors (UI-STYLE.md, Status tags). */
enum class TagTone { Neutral, Blue, Cyan, Gold, Green, Red, Orange, Purple }

private fun MissNgocColors.pair(tone: TagTone): TonePair = when (tone) {
    TagTone.Neutral -> tagNeutral
    TagTone.Blue -> tagBlue
    TagTone.Cyan -> tagCyan
    TagTone.Gold -> tagGold
    TagTone.Green -> tagGreen
    TagTone.Red -> tagRed
    TagTone.Orange -> tagOrange
    TagTone.Purple -> tagPurple
}

/** Pill with a label, never clickable. Long labels wrap; the shape then becomes a card. */
@Composable
fun StatusTag(label: String, tone: TagTone, modifier: Modifier = Modifier) {
    val pair = MissNgocTheme.colors.pair(tone)
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = pair.text,
        modifier = modifier
            .clip(MissNgocTheme.shapes.card)
            .background(pair.background)
            .padding(horizontal = 12.dp, vertical = 2.dp),
    )
}

/** Label and tone of a paper status, as the web's StatusTag.tsx. "Chưa rõ" is the app's offline state. */
data class StatusLook(@StringRes val label: Int, val tone: TagTone)

fun statusLook(status: String): StatusLook = when (status) {
    SubmissionStatus.NO_IMAGE -> StatusLook(R.string.status_no_image, TagTone.Neutral)
    SubmissionStatus.UPLOADED -> StatusLook(R.string.status_uploaded, TagTone.Blue)
    SubmissionStatus.QUEUED -> StatusLook(R.string.status_queued, TagTone.Cyan)
    SubmissionStatus.PROCESSING -> StatusLook(R.string.status_processing, TagTone.Blue)
    SubmissionStatus.NEEDS_REVIEW -> StatusLook(R.string.status_needs_review, TagTone.Gold)
    SubmissionStatus.GRADED -> StatusLook(R.string.status_graded, TagTone.Green)
    SubmissionStatus.FAILED -> StatusLook(R.string.status_failed, TagTone.Red)
    SubmissionStatus.ABSENT -> StatusLook(R.string.status_absent, TagTone.Purple)
    else -> StatusLook(R.string.status_unknown, TagTone.Neutral)
}

@Composable
fun SubmissionStatusTag(status: String, modifier: Modifier = Modifier) {
    val look = statusLook(status)
    StatusTag(stringResource(look.label), look.tone, modifier)
}

/** Score on a color by its share of the maximum: from 80 % green, from 50 % yellow, else red. */
@Composable
fun ScoreBadge(score: Double, maxScore: Double, modifier: Modifier = Modifier) {
    val colors = MissNgocTheme.colors
    val (background, text) = when (scoreTone(score, maxScore)) {
        ScoreTone.High -> colors.scoreHighBg to colors.success
        ScoreTone.Mid -> colors.uncertainBg to colors.text
        ScoreTone.Low -> colors.errorRow to colors.danger
    }
    val description = stringResource(R.string.score_description, formatScore(score), formatScore(maxScore))
    Text(
        text = formatScore(score),
        style = MissNgocTheme.typeExtras.score,
        color = text,
        textAlign = TextAlign.Center,
        modifier = modifier
            .widthIn(min = 48.dp)
            .clip(MissNgocTheme.shapes.small)
            .background(background)
            .padding(horizontal = 10.dp, vertical = 2.dp)
            .clearAndSetSemantics { contentDescription = description },
    )
}

@Preview(widthDp = 360)
@Composable
private fun TagsPreview() = MissNgocTheme {
    FlowRow(Modifier.padding(Dimens.space16), horizontalArrangement = Arrangement.spacedBy(Dimens.space6), verticalArrangement = Arrangement.spacedBy(Dimens.space6)) {
        SubmissionStatus.ALL.forEach { SubmissionStatusTag(it) }
        StatusTag("Chờ tải", TagTone.Orange)
        ScoreBadge(8.5, 10.0)
        ScoreBadge(6.0, 10.0)
        ScoreBadge(3.25, 10.0)
    }
}
