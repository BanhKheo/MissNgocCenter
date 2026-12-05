package com.missngoc.mobile.core.util

import kotlin.math.floor

/**
 * Bubbles to fill for [value] of [total] (web: bubbles.ts): none before the first paper, at least one once any is
 * done, and never all until everything is done.
 */
fun filledBubbles(value: Int, total: Int, count: Int): Int {
    if (total <= 0 || value <= 0) return 0
    if (value >= total) return count
    // JavaScript's Math.round: halves round up
    val rounded = floor(value.toDouble() / total * count + 0.5).toInt()
    return rounded.coerceIn(1, count - 1)
}
