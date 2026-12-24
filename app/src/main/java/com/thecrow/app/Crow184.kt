package com.thecrow.app

/**
 * 1.84 (آرام's screenshot of the status bubble «ينفّذ»):
 * «يجب أن يكون لها تأثير بصري مثل التأثير السابق» — the
 * status bubble gets its previous visual effect back: the
 * travelling crimson shimmer through the status word's
 * letters, its blood glow and gentle breathing scale, and
 * the falling blood drops beside it, exactly as before the
 * 1.79 freeze — for every state (يفكّر، ينفّذ، يفحص …),
 * in the bubble and the header word alike. Everything else
 * stays static as آرام asked in 1.79; only the composer
 * line (1.82), the taskbar line and its dots (1.83) and
 * now the status bubble move, each at his word.
 */

/** The status bubble's previous visual effect is back. */
const val CROW184_STATUS_BUBBLE_MOTION = true

/** Shimmer travel across the status word, as before. */
const val CROW184_SHIMMER_MS = 1600

/** Gentle breathing scale of the status word, as before. */
const val CROW184_BREATHE_MS = 1100
const val CROW184_BREATHE_MIN = 1f
const val CROW184_BREATHE_MAX = 1.06f

/** Falling blood drops beside the word, as before. */
const val CROW184_DROP_MS = 900
const val CROW184_DROP_COUNT = 3

/** Breathing scale for a phase 0..1 (pure, testable). */
fun crow184BreatheScale(phase: Float): Float {
    val p = phase.coerceIn(0f, 1f)
    val tri = if (p < 0.5f) p * 2f else (1f - p) * 2f
    return CROW184_BREATHE_MIN +
        (CROW184_BREATHE_MAX - CROW184_BREATHE_MIN) * tri
}

/** One drop's fall progress from the shared phase. */
fun crow184DropProgress(phase: Float, index: Int): Float {
    val p = (phase + index * (1f / CROW184_DROP_COUNT)) % 1f
    return if (p < 0f) p + 1f else p
}

/** Drop stretch (dp) grows as it falls, as before. */
fun crow184DropStretchDp(progress: Float): Float =
    2f + progress.coerceIn(0f, 1f) * 8f

/** Drop alpha: bright at birth, fading as it falls. */
fun crow184DropAlpha(progress: Float): Float =
    0.95f - progress.coerceIn(0f, 1f) * 0.55f
