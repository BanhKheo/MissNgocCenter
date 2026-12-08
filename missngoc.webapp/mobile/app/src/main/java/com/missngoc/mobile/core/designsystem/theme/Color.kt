package com.missngoc.mobile.core.designsystem.theme

import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// The only file with hex colors (UI-STYLE.md section 3). Values copied from apps/web/src/theme.ts and styles.css.

// Brand and ink
internal val Primary = Color(0xFF1F44B5)
internal val OnPrimary = Color(0xFFFFFFFF)
internal val PrimarySoft = Color(0xFFE3EAFB)
internal val Accent = Color(0xFFFFC83D)
internal val OnAccent = Color(0xFF14205A)
internal val Ink = Color(0xFF17307F)
internal val InkText = Color(0xFFF4F7FF)
internal val InkMuted = Color(0xFFB9C7F0)
internal val InkLine = Color(0x29FFFFFF)

// Neutrals
internal val Bg = Color(0xFFEFF3FB)
internal val Grid = Color(0x121F44B5)
internal val Surface = Color(0xFFFFFFFF)
internal val TableHead = Color(0xFFF3F6FD)
internal val Pressed = Color(0xFFE6ECF9)
internal val ImageBg = Color(0xFFF7F9FE)
internal val Heading = Color(0xFF14205A)
internal val Text = Color(0xFF1D2747)
internal val Muted = Color(0xFF5A6688)
internal val IconMuted = Color(0xFF7C87A9)
internal val Border = Color(0xFFCBD5EA)
internal val Divider = Color(0xFFE2E8F5)

// Meaning
internal val Success = Color(0xFF137536)
internal val SuccessBright = Color(0xFF52C41A)
internal val Warning = Color(0xFFB45309)
internal val Danger = Color(0xFFC62828)
internal val ScoreHighBg = Color(0xFFDCFCE7)
internal val UncertainBg = Color(0xFFFFF2CC)
internal val ErrorRow = Color(0xFFFFF1F0)

// Feature colors used in phase 1
internal val Badge = Color(0xFFC62828)
internal val UncertainBorder = Color(0xFFF0B400)

/** A tag tone: text on its pale background (antd preset colors, all 5:1 or more). */
@Immutable
data class TonePair(val text: Color, val background: Color)

/** Tokens without a Material slot. Read as `MissNgocTheme.colors.muted`. */
@Immutable
data class MissNgocColors(
    val primary: Color = Primary,
    val onPrimary: Color = OnPrimary,
    val primarySoft: Color = PrimarySoft,
    val accent: Color = Accent,
    val onAccent: Color = OnAccent,
    val ink: Color = Ink,
    val inkText: Color = InkText,
    val inkMuted: Color = InkMuted,
    val inkLine: Color = InkLine,
    val bg: Color = Bg,
    val grid: Color = Grid,
    val surface: Color = Surface,
    val tableHead: Color = TableHead,
    val pressed: Color = Pressed,
    val imageBg: Color = ImageBg,
    val heading: Color = Heading,
    val text: Color = Text,
    val muted: Color = Muted,
    val iconMuted: Color = IconMuted,
    val border: Color = Border,
    val divider: Color = Divider,
    val success: Color = Success,
    val successBright: Color = SuccessBright,
    val warning: Color = Warning,
    val danger: Color = Danger,
    val scoreHighBg: Color = ScoreHighBg,
    val uncertainBg: Color = UncertainBg,
    val errorRow: Color = ErrorRow,
    val uncertainBorder: Color = UncertainBorder,
    val badge: Color = Badge,
    val onBadge: Color = OnPrimary,
    /** Shadows of floating parts: `ink` at 18 %. */
    val shadow: Color = Ink.copy(alpha = 0.18f),
    /** Behind dialogs and sheets. */
    val scrim: Color = Color.Black.copy(alpha = 0.45f),
    /** ExamDSL source colors (web theme.ts code*). */
    val codeKeyword: Color = Color(0xFF0F766E),
    val codeString: Color = Color(0xFF9A3412),
    val codeNumber: Color = Color(0xFF1F44B5),
    val codeLetter: Color = Color(0xFF7C3AED),
    val codeColor: Color = Color(0xFFBE185D),
    val codeComment: Color = Color(0xFF6B7280),
    val tagNeutral: TonePair = TonePair(Text, Color(0xFFF5F5F5)),
    val tagBlue: TonePair = TonePair(Color(0xFF0B5BD3), Color(0xFFE6F4FF)),
    val tagCyan: TonePair = TonePair(Color(0xFF006D75), Color(0xFFE6FFFB)),
    val tagGold: TonePair = TonePair(Color(0xFF8C5A00), Color(0xFFFFFBE6)),
    val tagGreen: TonePair = TonePair(Color(0xFF237804), Color(0xFFF6FFED)),
    val tagRed: TonePair = TonePair(Color(0xFFA8071A), Color(0xFFFFF1F0)),
    val tagOrange: TonePair = TonePair(Color(0xFFAD4E00), Color(0xFFFFF7E6)),
    val tagPurple: TonePair = TonePair(Color(0xFF531DAB), Color(0xFFF9F0FF)),
)

/** Every slot is set, so Material's default lavender never shows in dialogs, chips or menus. Light only (D1). */
internal val MissNgocColorScheme = lightColorScheme(
    primary = Primary, onPrimary = OnPrimary,
    primaryContainer = PrimarySoft, onPrimaryContainer = Primary,
    secondary = Primary, onSecondary = OnPrimary,
    secondaryContainer = PrimarySoft, onSecondaryContainer = Primary, // selected FilterChip
    tertiary = Accent, onTertiary = OnAccent,
    tertiaryContainer = Accent, onTertiaryContainer = OnAccent,
    background = Bg, onBackground = Text,
    surface = Surface, onSurface = Text,
    surfaceVariant = TableHead, onSurfaceVariant = Muted,
    surfaceDim = Bg, surfaceBright = Surface, surfaceTint = Surface,
    surfaceContainerLowest = Surface, surfaceContainerLow = Surface,
    surfaceContainer = Surface, surfaceContainerHigh = Surface, surfaceContainerHighest = Surface,
    outline = IconMuted, // text-field border, 3:1
    outlineVariant = Divider,
    error = Danger, onError = OnPrimary, errorContainer = ErrorRow, onErrorContainer = Danger,
    inverseSurface = Ink, inverseOnSurface = InkText, inversePrimary = Accent, // Snackbar
    scrim = Color.Black,
)

/** A color from the server's gradebook template ("#C6EFCE"); null when missing or not #RRGGBB. Data, not a token. */
fun serverColor(hex: String?): Color? {
    if (hex == null || !SERVER_COLOR.matches(hex)) return null
    return Color(0xFF000000 or hex.substring(1).toLong(16))
}

private val SERVER_COLOR = Regex("^#[0-9A-Fa-f]{6}$")
