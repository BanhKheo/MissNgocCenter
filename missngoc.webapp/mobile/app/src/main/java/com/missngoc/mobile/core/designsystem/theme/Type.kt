package com.missngoc.mobile.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.missngoc.mobile.R

// The only file with font sizes (UI-STYLE.md section 4). Static TTF files in res/font, SIL OFL (assets/licenses).

/** Baloo 2, the rounded letters of the logo: titles and big numbers. */
val FontDisplay = FontFamily(
    Font(R.font.baloo2_bold, FontWeight.Bold),
    Font(R.font.baloo2_extrabold, FontWeight.ExtraBold),
)

/** Be Vietnam Pro: everything else. */
val FontBody = FontFamily(
    Font(R.font.bevietnampro_regular, FontWeight.Normal),
    Font(R.font.bevietnampro_medium, FontWeight.Medium),
    Font(R.font.bevietnampro_semibold, FontWeight.SemiBold),
    Font(R.font.bevietnampro_bold, FontWeight.Bold),
)

/** Vietnamese stacked marks (Ễ, Ộ) need the full line: never trim it. */
private val Lines = LineHeightStyle(alignment = LineHeightStyle.Alignment.Center, trim = LineHeightStyle.Trim.None)

/** Numbers that change or align in columns. */
internal const val TABULAR = "tnum"

private fun display(size: Int, weight: FontWeight, lineHeight: Double, tracking: Double = 0.0) = TextStyle(
    fontFamily = FontDisplay, fontWeight = weight, fontSize = size.sp,
    lineHeight = lineHeight.em, letterSpacing = tracking.em, lineHeightStyle = Lines,
)

private fun body(size: Int, weight: FontWeight, lineHeight: Double) = TextStyle(
    fontFamily = FontBody, fontWeight = weight, fontSize = size.sp,
    lineHeight = lineHeight.em, lineHeightStyle = Lines,
)

private val BodyMedium = TextStyle(
    fontFamily = FontBody, fontWeight = FontWeight.Normal, fontSize = 15.sp,
    lineHeight = 23.sp, lineHeightStyle = Lines,
)

internal val MissNgocTypography = Typography(
    displayLarge = display(52, FontWeight.ExtraBold, 1.1, -0.02),
    displayMedium = display(44, FontWeight.ExtraBold, 1.1, -0.02), // "Ms Ngoc" on Login
    displaySmall = display(32, FontWeight.Bold, 1.15, -0.015), // lead number on an ink block
    headlineLarge = body(30, FontWeight.Bold, 1.2), // student name on Capture
    headlineMedium = display(30, FontWeight.Bold, 1.2).copy(fontFeatureSettings = TABULAR), // stat tile value
    headlineSmall = display(24, FontWeight.Bold, 1.25),
    titleLarge = display(26, FontWeight.Bold, 1.25, -0.01), // screen title
    titleMedium = display(19, FontWeight.Bold, 1.3), // panel and dialog title
    titleSmall = body(17, FontWeight.SemiBold, 1.35), // student name in a row; Login tagline (400)
    bodyLarge = body(16, FontWeight.Bold, 1.4), // list-card title
    bodyMedium = BodyMedium, // body, field text
    bodySmall = body(13, FontWeight.Normal, 1.5), // meta line, hint, tile label
    labelLarge = body(15, FontWeight.SemiBold, 1.4), // buttons
    labelMedium = BodyMedium.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, lineHeight = 20.sp), // tags
    labelSmall = body(11, FontWeight.Bold, 1.3), // badge count
)

/** Text styles without a Material slot. Read as `MissNgocTheme.typeExtras.navLabel`. */
@Immutable
data class MissNgocTypeExtras(
    /** "Take photo" button on Capture. */
    val shootButton: TextStyle = body(20, FontWeight.SemiBold, 1.3),
    /** Bottom bar labels; selected ones use [FontWeight.Bold]. */
    val navLabel: TextStyle = body(12, FontWeight.Medium, 1.3),
    /** Score badge: 15sp bold, tabular. */
    val score: TextStyle = body(15, FontWeight.Bold, 1.4).copy(fontFeatureSettings = TABULAR),
    /** The letters A–D on the Login answer sheet, before scaling to the drawing (9 units, 600). */
    val sheetLetter: TextStyle = TextStyle(fontFamily = FontBody, fontWeight = FontWeight.SemiBold),
    /** Initials in the account avatar. */
    val avatar: TextStyle = display(20, FontWeight.Bold, 1.0),
)
