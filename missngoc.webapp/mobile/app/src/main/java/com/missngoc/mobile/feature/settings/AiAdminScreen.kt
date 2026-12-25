package com.missngoc.mobile.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.components.Banner
import com.missngoc.mobile.core.designsystem.components.BannerTone
import com.missngoc.mobile.core.designsystem.components.Choice
import com.missngoc.mobile.core.designsystem.components.LabeledField
import com.missngoc.mobile.core.designsystem.components.ListCard
import com.missngoc.mobile.core.designsystem.components.LoadingCards
import com.missngoc.mobile.core.designsystem.components.LocalMessenger
import com.missngoc.mobile.core.designsystem.components.MissNgocTabs
import com.missngoc.mobile.core.designsystem.components.MissNgocTopBar
import com.missngoc.mobile.core.designsystem.components.PrimaryButton
import com.missngoc.mobile.core.designsystem.components.SecondaryButton
import com.missngoc.mobile.core.designsystem.components.SegmentedChoice
import com.missngoc.mobile.core.designsystem.components.StatTile
import com.missngoc.mobile.core.designsystem.components.StatTileRow
import com.missngoc.mobile.core.designsystem.components.StatTone
import com.missngoc.mobile.core.designsystem.components.StatusTag
import com.missngoc.mobile.core.designsystem.components.TagTone
import com.missngoc.mobile.core.designsystem.components.TitledPanel
import com.missngoc.mobile.core.designsystem.isCompactWidth
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme
import com.missngoc.mobile.data.remote.AiUsageDto

data class AiAdminActions(
    val previousMonth: (Boolean) -> Unit = {},
    val retryUsage: () -> Unit = {},
    val retrySettings: () -> Unit = {},
    val enabled: (Boolean) -> Unit = {},
    val budget: (String) -> Unit = {},
    val save: () -> Unit = {},
    val test: () -> Unit = {},
)

/** Trợ lý AI (quản trị) (UI-SCREENS.md section 22): tabs Sử dụng & chi phí and Cài đặt. */
@Composable
fun AiAdminContent(state: AiAdminUiState, actions: AiAdminActions, onBack: (() -> Unit)?) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        MissNgocTopBar(stringResource(R.string.title_ai_admin), subtitle = stringResource(R.string.ai_admin_subtitle), onBack = onBack)
        MissNgocTabs(listOf(stringResource(R.string.ai_tab_usage), stringResource(R.string.ai_tab_settings)), tab, { tab = it })
        SettingsColumn {
            if (tab == 0) UsageTab(state, actions) else SettingsTab(state, actions)
        }
    }
}

/** A scrolling column of at most 720dp, centered on a wide window. */
@Composable
internal fun SettingsColumn(content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .widthIn(max = 960.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                .padding(Dimens.screenPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.space12),
            content = content,
        )
    }
}

/** A row with a label and a switch; the whole row toggles it. */
@Composable
internal fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier, hint: String? = null) {
    val colors = MissNgocTheme.colors
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = Dimens.minTouch)
            .toggleable(checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.space12),
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.text)
            if (hint != null) Text(hint, style = MaterialTheme.typography.bodySmall, color = colors.muted)
        }
        Switch(checked = checked, onCheckedChange = null, colors = SwitchDefaults.colors(checkedTrackColor = colors.primary))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColumnScope.UsageTab(state: AiAdminUiState, actions: AiAdminActions) {
    val u = state.usage
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(Dimens.space8),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        SegmentedChoice(
            listOf(Choice(false, stringResource(R.string.ai_this_month)), Choice(true, stringResource(R.string.ai_previous_month))),
            state.previousMonth,
            actions.previousMonth,
        )
        if (u != null) {
            when {
                !u.enabled -> StatusTag(stringResource(R.string.ai_state_off), TagTone.Neutral)
                u.paused -> StatusTag(stringResource(R.string.ai_state_paused), TagTone.Red)
                else -> StatusTag(stringResource(R.string.ai_state_on), TagTone.Green)
            }
        }
    }
    val error = state.usageError
    if (error != null) {
        Banner(stringResource(R.string.ai_usage_failed, error), BannerTone.Error, actionLabel = stringResource(R.string.retry), onAction = actions.retryUsage)
    }
    if (u == null) {
        if (error == null) LoadingCards(stringResource(R.string.ai_usage_loading), count = 2)
        return
    }
    BudgetCard(u, state.previousMonth)
    StatTileRow(scroll = true) {
        StatTile(stringResource(R.string.ai_tile_questions), u.chatQuestions.toString())
        StatTile(stringResource(R.string.ai_tile_users), u.activeUsers.toString())
        StatTile(stringResource(R.string.ai_tile_errors), u.errors.toString(), tone = if (u.errors > 0) StatTone.Warn else StatTone.Plain)
    }
    if (isCompactWidth) {
        ByUser(u)
        ByFeature(u)
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.space12)) {
            Column(Modifier.weight(1f)) { ByUser(u) }
            Column(Modifier.weight(1f)) { ByFeature(u) }
        }
    }
}

/** "Đã dùng tháng này": spent / budget, the percentage and the bar. */
@Composable
private fun BudgetCard(u: AiUsageDto, previous: Boolean) {
    val colors = MissNgocTheme.colors
    TitledPanel(if (previous) stringResource(R.string.ai_spent_month, u.month) else stringResource(R.string.ai_spent_this_month)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Text(
                formatUsd(u.spentUsd),
                style = MaterialTheme.typography.headlineSmall,
                color = colors.heading,
            )
            Text(
                " / " + if (u.budgetUsd > 0) formatUsd(u.budgetUsd) else stringResource(R.string.ai_no_limit),
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = colors.muted,
                modifier = Modifier.weight(1f).padding(bottom = 2.dp),
            )
            u.percent?.let { p ->
                Text("$p%", style = MaterialTheme.typography.headlineSmall, color = if (overBudget(p)) colors.danger else colors.success)
            }
        }
        u.percent?.let { p ->
            val label = stringResource(R.string.ai_budget_bar)
            Box(
                Modifier
                    .padding(vertical = Dimens.space4)
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(MissNgocTheme.shapes.small)
                    .background(colors.tableHead)
                    .semantics {
                        contentDescription = label
                        progressBarRangeInfo = ProgressBarRangeInfo(p.toFloat(), 0f..100f)
                    },
            ) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(budgetFill(p)).clip(MissNgocTheme.shapes.small).background(colors.primary))
            }
        }
        Text(
            stringResource(R.string.ai_budget_note),
            style = MaterialTheme.typography.bodySmall,
            color = colors.muted,
        )
    }
}

/** Theo nhân sự: cards on a phone, a table when wide. */
@Composable
private fun ByUser(u: AiUsageDto) {
    TitledPanel(stringResource(R.string.ai_by_user)) {
        if (u.byUser.isEmpty()) return@TitledPanel Empty()
        if (isCompactWidth) {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.space6)) {
                u.byUser.forEach { r ->
                    ListCard(title = r.fullName, onClick = null, meta = stringResource(R.string.ai_user_meta, r.questions, formatUsd(r.costUsd)))
                }
            }
        } else {
            TableRow(listOf(stringResource(R.string.ai_col_user), stringResource(R.string.ai_col_questions), stringResource(R.string.ai_col_cost)), head = true)
            u.byUser.forEach { r -> TableRow(listOf(r.fullName, r.questions.toString(), formatUsd(r.costUsd))) }
        }
    }
}

/** Theo tính năng, then Theo ngày with a bar per day. */
@Composable
private fun ByFeature(u: AiUsageDto) {
    val colors = MissNgocTheme.colors
    TitledPanel(stringResource(R.string.ai_by_feature)) {
        if (u.byFeature.isEmpty()) {
            Empty()
        } else if (isCompactWidth) {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.space6)) {
                u.byFeature.forEach { f ->
                    ListCard(
                        title = f.label,
                        onClick = null,
                        meta = stringResource(R.string.ai_feature_meta, f.calls, if (f.errors > 0) f.errors.toString() else "—", formatUsd(f.costUsd)),
                    )
                }
            }
        } else {
            TableRow(
                listOf(stringResource(R.string.ai_col_feature), stringResource(R.string.ai_col_calls), stringResource(R.string.ai_col_errors), stringResource(R.string.ai_col_cost)),
                head = true,
            )
            u.byFeature.forEach { f -> TableRow(listOf(f.label, f.calls.toString(), if (f.errors > 0) f.errors.toString() else "—", formatUsd(f.costUsd)), dangerColumn = if (f.errors > 0) 2 else null) }
        }
        Text(
            stringResource(R.string.ai_by_day),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
            color = colors.text,
            modifier = Modifier.padding(top = Dimens.space8),
        )
        if (u.byDay.isEmpty()) return@TitledPanel Empty()
        val maxDay = maxDayCost(u.byDay.map { it.costUsd })
        u.byDay.forEach { d ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = Dimens.space4),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.space8),
            ) {
                Text(dmShort(d.date), style = MaterialTheme.typography.bodySmall, color = colors.muted, modifier = Modifier.width(44.dp))
                Box(Modifier.weight(1f).height(8.dp).clip(MissNgocTheme.shapes.small).background(colors.tableHead)) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(dayFill(d.costUsd, maxDay)).clip(MissNgocTheme.shapes.small).background(colors.primary))
                }
                Text(stringResource(R.string.ai_day_value, d.calls, formatUsd(d.costUsd)), style = MaterialTheme.typography.bodySmall, color = colors.muted)
            }
        }
    }
}

@Composable
private fun Empty() = Text(
    stringResource(R.string.ai_no_usage),
    style = MaterialTheme.typography.bodySmall,
    color = MissNgocTheme.colors.muted,
    modifier = Modifier.padding(vertical = Dimens.space4),
)

@Composable
internal fun TableRow(cells: List<String>, head: Boolean = false, dangerColumn: Int? = null) {
    val colors = MissNgocTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (head) colors.tableHead else colors.surface)
            .padding(horizontal = Dimens.space8, vertical = Dimens.space8),
    ) {
        cells.forEachIndexed { i, c ->
            Text(
                c,
                style = if (head || i == 0) MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold) else MaterialTheme.typography.bodySmall,
                color = if (i == dangerColumn) colors.danger else colors.text,
                textAlign = if (i == 0) androidx.compose.ui.text.style.TextAlign.Start else androidx.compose.ui.text.style.TextAlign.End,
                modifier = Modifier.weight(if (i == 0) 2f else 1f),
            )
        }
    }
}

@Composable
private fun ColumnScope.SettingsTab(state: AiAdminUiState, actions: AiAdminActions) {
    val colors = MissNgocTheme.colors
    val error = state.settingsError
    if (error != null) {
        Banner(stringResource(R.string.ai_settings_failed, error), BannerTone.Error, actionLabel = stringResource(R.string.retry), onAction = actions.retrySettings)
        return
    }
    val s = state.settings
    if (s == null) {
        LoadingCards(stringResource(R.string.ai_settings_loading), count = 2)
        return
    }
    TitledPanel(stringResource(R.string.ai_settings_title)) {
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.space12)) {
            SwitchRow(stringResource(R.string.ai_enable), state.enabled, actions.enabled, hint = stringResource(R.string.ai_enable_hint))
            LabeledField(
                value = state.budget,
                onValueChange = actions.budget,
                label = stringResource(R.string.ai_budget_label),
                hint = stringResource(R.string.ai_budget_hint),
                error = if (state.budgetError) stringResource(R.string.ai_budget_error) else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                trailingIcon = { Text("$", color = colors.muted) },
            )
            PrimaryButton(stringResource(R.string.ai_save_settings), actions.save, enabled = state.dirty && !state.budgetError, loading = state.saving)
        }
    }
    TitledPanel(stringResource(R.string.ai_connection_title)) {
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.space8)) {
            Text(stringResource(R.string.ai_grading_engine, engineLabel(s.gradingEngine)), style = MaterialTheme.typography.bodyMedium, color = colors.text)
            Text(stringResource(R.string.ai_assistant_engine, engineLabel(s.assistantEngine)), style = MaterialTheme.typography.bodyMedium, color = colors.text)
            Text(stringResource(R.string.ai_keys_note), style = MaterialTheme.typography.bodySmall, color = colors.muted)
            SecondaryButton(stringResource(R.string.ai_test), actions.test, loading = state.testing)
            state.testResult?.let { r ->
                val (tone, text) = testMessage(r)
                Banner(text, when (tone) { TestTone.Success -> BannerTone.Success; TestTone.Warning -> BannerTone.Warning; TestTone.Error -> BannerTone.Error })
            }
        }
    }
}

@Composable
fun AiAdminScreen(viewModel: AiAdminViewModel, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val messenger = LocalMessenger.current
    val context = LocalContext.current
    LaunchedEffect(viewModel) { viewModel.events.collect { messenger?.show(it.resolve(context)) } }
    AiAdminContent(
        state,
        AiAdminActions(
            previousMonth = viewModel::setPreviousMonth,
            retryUsage = viewModel::loadUsage,
            retrySettings = viewModel::loadSettings,
            enabled = viewModel::setEnabled,
            budget = viewModel::setBudget,
            save = viewModel::save,
            test = viewModel::test,
        ),
        onBack,
    )
}
