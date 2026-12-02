package com.missngoc.mobile.core.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.dp

// The only file with corner radii (UI-STYLE.md section 5).

@Immutable
data class MissNgocShapes(
    /** All buttons, tags, chips. */
    val pill: RoundedCornerShape = RoundedCornerShape(percent = 50),
    /** Score badge, photo thumbnail. */
    val small: RoundedCornerShape = RoundedCornerShape(8.dp),
    /** Text fields, student rows. */
    val field: RoundedCornerShape = RoundedCornerShape(10.dp),
    /** List cards, stat tiles, skeletons. */
    val card: RoundedCornerShape = RoundedCornerShape(12.dp),
    /** Dialogs, large cards, banners. */
    val panel: RoundedCornerShape = RoundedCornerShape(14.dp),
    /** Ink block: one tight corner, bottom-start. */
    val ink: RoundedCornerShape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomEnd = 22.dp, bottomStart = 6.dp),
    /** Ink block that starts at the top edge of the screen (Login header): only the bottom corners show. */
    val inkHeader: RoundedCornerShape = RoundedCornerShape(bottomEnd = 22.dp, bottomStart = 6.dp),
)

/** Bottom bar top corners. */
internal val BottomBarCorner = 22.dp

internal val MissNgocMaterialShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp), // text fields, menus
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(14.dp), // dialogs
)
