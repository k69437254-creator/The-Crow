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

/** Addition during execution (آرام, header screenshot):
 * «يجب ان يظهر الكلام بالإنجليزي معه نقاط في النهاية ...
 * وهذه النقاط تتدرج بالظهور . .. ... كدلالة على التحميل»
 * — the status word shows in English with dots at its end
 * appearing gradually . then .. then ... as a loading sign,
 * in the header and the status bubble, every state,
 * superseding the earlier no-dots rule. */

/** Dots cycle: one full . .. ... round, milliseconds. */
const val CROW184_DOTS_MS = 1200

/** Gradually appearing dots for a phase 0..1: . .. ... */
fun crow184Dots(phase: Float): String =
    ".".repeat(1 + (phase.coerceIn(0f, 0.999f) * 3).toInt())

/** Status word in English, every state (pure, testable).
 * Detailed Arabic activity lines map by their leading verb;
 * anything unrecognised still shows English, never Arabic. */
fun crow184EnglishStatus(text: String): String {
    val t = crow177StatusWordArabic(text)
    val pairs = listOf(
        "ينتظر موافقتك" to "Waiting for your approval",
        "ينتظر تسجيل دخولك" to "Waiting for your login",
        "ينتظر عودة النت" to "Waiting for connection",
        "يفحص وينتظر" to "Checking",
        "يفكّر" to "Thinking", "يفكر" to "Thinking",
        "ينفّذ" to "Executing", "ينفذ" to "Executing",
        "يفحص" to "Checking", "يتأكد" to "Verifying",
        "يبحث" to "Searching", "يقرأ" to "Reading",
        "يكتب" to "Writing", "يحلّل" to "Analyzing",
        "يحلل" to "Analyzing", "يُولّد" to "Generating",
        "يولّد" to "Generating", "يولد" to "Generating",
        "ينتظر" to "Waiting", "يرسل" to "Sending",
        "يتصفح" to "Browsing", "يبني" to "Building",
        "يصلح" to "Fixing", "يرفع" to "Pushing",
        "يثبّت" to "Installing", "يثبت" to "Installing",
        "يراسل" to "Messaging", "يفتح" to "Opening",
        "يشغّل" to "Running", "يشغل" to "Running",
        "يستعرض" to "Reviewing", "ينشئ" to "Creating",
        "يختبر" to "Testing", "يستعمل" to "Using",
        "يجري محادثة" to "Conversing", "يحادث" to "Conversing",
        "يستشير" to "Consulting", "ينزّل" to "Downloading",
        "ينزل" to "Downloading", "يحمّل" to "Loading",
        "يعمل" to "Working", "يشتغل" to "Working")
    for ((ar, en) in pairs) if (t.startsWith(ar)) return en
    return if (t.all { it.code < 128 }) t.ifBlank { "Working" }
        else "Working"
}
