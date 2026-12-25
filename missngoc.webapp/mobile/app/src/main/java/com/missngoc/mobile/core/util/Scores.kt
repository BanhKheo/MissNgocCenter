package com.missngoc.mobile.core.util

/** Score badge colors by the share of the maximum (web: SubmissionsTab.tsx `scoreTone`). */
enum class ScoreTone { High, Mid, Low }

/** From 80 % high, from 50 % middle, below that low. A maximum of 0 or less counts as 0 %. */
fun scoreTone(score: Double, maxScore: Double): ScoreTone {
    val ratio = if (maxScore > 0) score / maxScore else 0.0
    return when {
        ratio >= 0.8 -> ScoreTone.High
        ratio >= 0.5 -> ScoreTone.Mid
        else -> ScoreTone.Low
    }
}

/** Rating on a 10-point scale (web: SubmissionsTab.tsx `rating`). */
enum class Rating { Gioi, Kha, TrungBinh, Yeu }

/** Giỏi from 8, Khá from 6.5, Trung bình from 5, otherwise Yếu, after scaling the score to 10. */
fun rating(score: Double, maxScore: Double): Rating {
    val s = if (maxScore > 0) score / maxScore * 10 else 0.0
    return when {
        s >= 8 -> Rating.Gioi
        s >= 6.5 -> Rating.Kha
        s >= 5 -> Rating.TrungBinh
        else -> Rating.Yeu
    }
}
