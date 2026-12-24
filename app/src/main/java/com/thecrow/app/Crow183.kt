package com.thecrow.app

import kotlin.math.pow

/**
 * 1.83 (آرام's screenshot of the desktop): «اجعل هذا الخط
 * يتحرك بنفس تأثير شريط المحادثة الخاص بالكتابة. اجعل
 * النقاط الحمراء تخرج بتأثير التلاشي من نفس الخط المؤشر
 * وتتلاشى في الأعلى لكن اجعل تلاشيها يتدرج من البداية
 * للنهاية بشفافية» — the desktop taskbar's line moves with
 * the exact same effect as the chat composer bar (the red
 * line travelling around its frame, same transparency and
 * contrast, same travel time), and the red dots emerge with
 * a fading effect from that same pointed line, rise, and
 * fade away at the top, their transparency graded smoothly
 * from the start of the journey to its end.
 *
 * Appearance only: every window, app, clock, control, datum
 * and key stays exactly as it was. The rest of the desktop
 * ambience (fog, glow, feather) stays static as in 1.79;
 * only the taskbar line and its rising dots move, as آرام
 * asked, exactly like the composer bar alone moved in 1.82.
 */

/** Addition during execution (آرام, composer screenshot):
 * «اجعل الخط يتحرك مثلما كان سابقا» — the composer bar's
 * line keeps moving exactly as it did before: same speed,
 * transparency and contrast, unchanged. */
const val CROW183_COMPOSER_MOTION_AS_BEFORE = CROW182_COMPOSER_MOTION
const val CROW183_COMPOSER_SWEEP_MS = CROW182_COMPOSER_SWEEP_MS

/** The taskbar line travels around its frame like the composer's. */
const val CROW183_TASKBAR_MOTION = true

/** Same travel time as the composer bar's red line (1.82). */
const val CROW183_TASKBAR_SWEEP_MS = CROW182_COMPOSER_SWEEP_MS

/** Red dots rising from the taskbar line. */
const val CROW183_DOT_COUNT = 28

/** One full rise of a dot, line to top, in milliseconds. */
const val CROW183_DOT_RISE_MS = 14000

/** Dots are born on the taskbar's top line (fraction of height). */
const val CROW183_DOT_ORIGIN_Y = 0.895f

/** Dots finish fading near the top of the desktop. */
const val CROW183_DOT_TOP_Y = 0.035f

/** A dot's journey progress 0..1 from the shared phase. */
fun crow183DotProgress(phase: Float, index: Int): Float {
    val speed = 0.82f + (index % 5) * 0.09f
    val offset = (index * 0.173f) % 1f
    val p = (phase * speed + offset) % 1f
    return if (p < 0f) p + 1f else p
}

/** Dot height fraction: born on the line, rising to the top. */
fun crow183DotY(progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    return CROW183_DOT_ORIGIN_Y +
        (CROW183_DOT_TOP_Y - CROW183_DOT_ORIGIN_Y) * p
}

/** Dot horizontal birthplace spread along the taskbar line. */
fun crow183DotX(index: Int): Float =
    0.04f + 0.92f * ((index * 0.379f) % 1f)

/**
 * Graded transparency from start to end: the dot fades in as
 * it leaves the line, then its alpha decreases smoothly and
 * continuously the whole way up until it is fully faded at
 * the top — no sudden appearance, no sudden disappearance.
 */
fun crow183DotAlpha(progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    val fadeIn = (p / 0.08f).coerceIn(0f, 1f)
    val graded = (1f - p).pow(1.35f)
    return (fadeIn * graded).coerceIn(0f, 1f)
}

/** Dots shrink gently as they rise and fade. */
fun crow183DotRadiusScale(progress: Float): Float =
    1f - 0.45f * progress.coerceIn(0f, 1f)

/** Addition during execution (آرام): «قلل مدة الضغط على
 * الرسالة قليلا» — long-press a little shorter: 750ms. */
const val CROW183_LONG_PRESS_MS = 750L
