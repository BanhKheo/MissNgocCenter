package com.missngoc.mobile.core.designsystem.components

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.isShortHeight
import com.missngoc.mobile.core.designsystem.theme.BottomBarCorner
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme
import com.missngoc.mobile.core.designsystem.theme.Motion
import com.missngoc.mobile.core.designsystem.theme.animationsEnabled
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** A count (Cần duyệt) or a dot (Tài khoản: a feedback reply is unread). */
sealed interface TabBadge {
    data object None : TabBadge
    data object Dot : TabBadge
    data class Count(val count: Int) : TabBadge
}

@Immutable
data class BottomTab(
    val route: Any,
    @StringRes val label: Int,
    @DrawableRes val icon: Int,
    val badge: TabBadge = TabBadge.None,
)

/**
 * Bottom bar after style 06 "Center FAB": a notch and a raised center button (Chụp bài), in Ms Ngoc colors. The
 * soft pill behind the selected icon follows Material 3. [center] = null gives a flat bar without a notch.
 * Permissions are decided outside: this only draws the tabs it gets.
 */
@Composable
fun MissNgocBottomBar(
    tabs: List<BottomTab>,
    center: BottomTab?,
    selected: Any?,
    onSelect: (BottomTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MissNgocTheme.colors
    val short = isShortHeight
    val barHeight = if (short) Dimens.bottomBarHeightShort else Dimens.bottomBarHeight
    val buttonSize = if (short) Dimens.centerButtonShort else Dimens.centerButton
    val raise = when {
        center == null -> 0.dp
        short -> Dimens.centerRaiseShort
        else -> buttonSize / 2
    }
    val density = LocalDensity.current
    val shape = remember(center != null, buttonSize, raise, density) {
        with(density) {
            BottomBarShape(
                corner = BottomBarCorner.toPx(),
                notch = if (center == null) null else BottomBarShape.Notch(
                    radius = (buttonSize / 2 + Dimens.notchGap).toPx(),
                    centerY = (buttonSize / 2 - raise).toPx(),
                    shoulder = Dimens.notchShoulder.toPx(),
                ),
            )
        }
    }
    val centerIndex = tabs.size / 2

    Box(modifier.fillMaxWidth()) {
        Box(
            Modifier
                .padding(top = raise)
                .fillMaxWidth()
                .shadow(Dimens.bottomBarElevation, shape, clip = false, ambientColor = colors.shadow, spotColor = colors.shadow)
                .background(colors.surface, shape)
                .border(1.dp, colors.divider, shape)
                .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
        ) {
            val group = stringResource(R.string.nav_main)
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .widthIn(max = Dimens.maxBottomBarItems)
                    .fillMaxWidth()
                    .heightIn(min = barHeight)
                    .selectableGroup()
                    .semantics {
                        contentDescription = group
                        isTraversalGroup = true
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEachIndexed { index, tab ->
                    if (center != null && index == centerIndex) {
                        CenterSlot(center, selected == center.route, short, buttonSize - raise) { onSelect(center) }
                    }
                    BarItem(tab, selected == tab.route, short) { onSelect(tab) }
                }
                if (center != null && centerIndex == tabs.size) {
                    CenterSlot(center, selected == center.route, short, buttonSize - raise) { onSelect(center) }
                }
            }
        }
        if (center != null) {
            CenterButton(
                tab = center,
                size = buttonSize,
                selected = selected == center.route,
                onClick = { onSelect(center) },
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }
    }
}

@Composable
private fun RowScope.BarItem(tab: BottomTab, selected: Boolean, short: Boolean, onClick: () -> Unit) {
    val colors = MissNgocTheme.colors
    val label = stringResource(tab.label)
    val color = if (selected) colors.primary else colors.muted
    val interaction = remember { MutableInteractionSource() }
    val description = badgeDescription(label, tab.badge)
    val itemModifier = Modifier
        .weight(1f)
        .heightIn(min = Dimens.minTouch)
        .selectable(selected = selected, onClick = onClick, role = Role.Tab, interactionSource = interaction, indication = null)
        .semantics(mergeDescendants = true) { if (description != null) contentDescription = description }
        .padding(vertical = Dimens.space6)
    val icon = @Composable { TabIcon(tab, selected, color, interaction) }
    val text = @Composable {
        Text(
            text = label,
            style = MissNgocTheme.typeExtras.navLabel.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
            color = color,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
    if (short) {
        Row(itemModifier, horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            icon()
            Spacer(Modifier.width(Dimens.space4))
            text()
        }
    } else {
        Column(itemModifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            icon()
            Spacer(Modifier.height(Dimens.space4))
            text()
        }
    }
}

/** Icon in the soft pill, which grows in when the tab is selected. Pressing ripples inside the pill. */
@Composable
private fun TabIcon(tab: BottomTab, selected: Boolean, color: Color, interaction: MutableInteractionSource) {
    val colors = MissNgocTheme.colors
    val width by animateDpAsState(
        targetValue = if (selected) Dimens.selectedPillWidth else Dimens.selectedPillHeight,
        animationSpec = if (animationsEnabled()) tween(Motion.PILL_MS, easing = Motion.easing) else snap(),
        label = "pill",
    )
    Box(
        modifier = Modifier
            .size(width = width, height = Dimens.selectedPillHeight)
            .clip(MissNgocTheme.shapes.pill)
            .background(if (selected) colors.primarySoft else Color.Transparent)
            .indication(interaction, ripple(color = colors.primary)),
        contentAlignment = Alignment.Center,
    ) {
        BadgedBox(
            badge = {
                when (val badge = tab.badge) {
                    TabBadge.None -> Unit
                    TabBadge.Dot -> Badge(containerColor = colors.badge)
                    is TabBadge.Count -> Badge(containerColor = colors.badge, contentColor = colors.onBadge) {
                        Text(badgeText(badge.count))
                    }
                }
            },
        ) {
            Icon(painterResource(tab.icon), contentDescription = null, tint = color, modifier = Modifier.size(Dimens.barIcon))
        }
    }
}

/** The center tab's place in the row: its label, level with the others. The button itself floats above. */
@Composable
private fun RowScope.CenterSlot(tab: BottomTab, selected: Boolean, short: Boolean, buttonBelowTop: Dp, onClick: () -> Unit) {
    val colors = MissNgocTheme.colors
    Column(
        modifier = Modifier
            .weight(1f)
            .heightIn(min = Dimens.minTouch)
            .selectable(selected = selected, onClick = onClick, role = Role.Tab, indication = null, interactionSource = null)
            .semantics(mergeDescendants = true) { }
            .padding(vertical = Dimens.space6),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        // Same structure as BarItem, with an empty icon area under the raised button, so the labels line up
        Spacer(Modifier.height(if (short) buttonBelowTop - Dimens.space6 else Dimens.selectedPillHeight))
        if (!short) Spacer(Modifier.height(Dimens.space4))
        Text(
            text = stringResource(tab.label),
            style = MissNgocTheme.typeExtras.navLabel.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
            color = if (selected) colors.primary else colors.muted,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}

/** 56dp `primary` circle, centered on the bar's top edge. TalkBack uses the slot below instead. */
@Composable
private fun CenterButton(tab: BottomTab, size: Dp, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MissNgocTheme.colors
    val ring = Dimens.centerRing
    Box(
        modifier = modifier
            .drawBehind { if (selected) drawCircle(colors.primarySoft, radius = this.size.minDimension / 2 + ring.toPx()) }
            .size(size)
            .shadow(Dimens.centerButtonElevation, CircleShape, ambientColor = colors.shadow, spotColor = colors.shadow)
            .clip(CircleShape)
            .background(colors.primary)
            .clickable(interactionSource = null, indication = ripple(color = Color.Black), onClick = onClick)
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(tab.icon), contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(Dimens.centerIcon))
    }
}

/** Badge count as the web's `overflowCount={9}`: "9+" above 9. */
fun badgeText(count: Int): String = if (count > 9) "9+" else count.toString()

@Composable
private fun badgeDescription(label: String, badge: TabBadge): String? = when (badge) {
    TabBadge.None -> null
    TabBadge.Dot -> stringResource(R.string.badge_dot, label)
    is TabBadge.Count -> stringResource(R.string.badge_count, label, badge.count)
}

/**
 * Bar outline: 22dp top corners and, when there is a center button, a smooth notch around it. The notch is a circle
 * of [Notch.radius] whose center is [Notch.centerY] below the top edge (0 when half the button sticks out), entered
 * and left through rounded shoulders.
 */
internal class BottomBarShape(private val corner: Float, private val notch: Notch?) : Shape {
    data class Notch(val radius: Float, val centerY: Float, val shoulder: Float)

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val w = size.width
        val h = size.height
        val c = corner.coerceAtMost(h / 2)
        val path = Path().apply {
            moveTo(0f, h)
            lineTo(0f, c)
            arcTo(Rect(0f, 0f, 2 * c, 2 * c), 180f, 90f, false)
            if (notch != null && notch.centerY < notch.radius) addNotch(w / 2, notch)
            lineTo(w - c, 0f)
            arcTo(Rect(w - 2 * c, 0f, w, 2 * c), 270f, 90f, false)
            lineTo(w, h)
            close()
        }
        return Outline.Generic(path)
    }

    private fun Path.addNotch(cx: Float, notch: Notch) {
        val r = notch.radius
        val cy = notch.centerY
        val dx = sqrt(r * r - cy * cy) // where the circle crosses the top edge
        val s = notch.shoulder
        val delta = Math.toDegrees((s / r).toDouble()).toFloat()
        // Angles in degrees, y pointing down: left crossing in (90, 270), right crossing in (-90, 90)
        var left = Math.toDegrees(atan2(-cy.toDouble(), -dx.toDouble())).toFloat()
        if (left < 90f) left += 360f
        val right = Math.toDegrees(atan2(-cy.toDouble(), dx.toDouble())).toFloat().let { if (it > 180f) it - 360f else it }
        val start = left - delta
        val end = right + delta
        lineTo(cx - dx - s, 0f)
        quadraticTo(cx - dx, 0f, cx + r * cosDeg(start), cy + r * sinDeg(start))
        arcTo(Rect(cx - r, cy - r, cx + r, cy + r), start, end - start, false)
        quadraticTo(cx + dx, 0f, cx + dx + s, 0f)
    }

    private fun cosDeg(degrees: Float) = cos(Math.toRadians(degrees.toDouble())).toFloat()
    private fun sinDeg(degrees: Float) = sin(Math.toRadians(degrees.toDouble())).toFloat()
}

private object PreviewTab {
    val home = BottomTab("home", R.string.tab_home, R.drawable.ic_appstore)
    val classes = BottomTab("classes", R.string.tab_classes, R.drawable.ic_team)
    val capture = BottomTab("capture", R.string.tab_capture, R.drawable.ic_camera)
    val review = BottomTab("review", R.string.tab_review, R.drawable.ic_bell, TabBadge.Count(12))
    val exams = BottomTab("exams", R.string.tab_exams, R.drawable.ic_file_text)
    val account = BottomTab("account", R.string.tab_account, R.drawable.ic_user, TabBadge.Dot)
}

@Preview(name = "Staff", widthDp = 360, heightDp = 140)
@Composable
private fun BottomBarStaffPreview() = MissNgocTheme {
    GridPaperBottom {
        MissNgocBottomBar(listOf(PreviewTab.home, PreviewTab.classes, PreviewTab.review, PreviewTab.account), PreviewTab.capture, "home", {})
    }
}

@Preview(name = "Center selected", widthDp = 360, heightDp = 140)
@Composable
private fun BottomBarCenterPreview() = MissNgocTheme {
    GridPaperBottom {
        MissNgocBottomBar(listOf(PreviewTab.home, PreviewTab.classes, PreviewTab.review, PreviewTab.account), PreviewTab.capture, "capture", {})
    }
}

@Preview(name = "Teacher", widthDp = 360, heightDp = 120)
@Composable
private fun BottomBarTeacherPreview() = MissNgocTheme {
    GridPaperBottom {
        MissNgocBottomBar(listOf(PreviewTab.home, PreviewTab.classes, PreviewTab.exams, PreviewTab.account), null, "exams", {})
    }
}

@Preview(name = "Font scale 2", widthDp = 360, heightDp = 200, fontScale = 2f)
@Composable
private fun BottomBarLargeFontPreview() = MissNgocTheme {
    GridPaperBottom {
        MissNgocBottomBar(listOf(PreviewTab.home, PreviewTab.classes, PreviewTab.review, PreviewTab.account), PreviewTab.capture, "home", {})
    }
}

@Composable
private fun GridPaperBottom(content: @Composable () -> Unit) {
    GridPaper(Modifier.fillMaxWidth().height(200.dp)) {
        Box(Modifier.align(Alignment.BottomCenter)) { content() }
    }
}
