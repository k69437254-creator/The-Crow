package com.thecrow.app

/**
 * 1.56.0 — Aram's order while Crow worked: «من يكون يشتغل بالفعل
 * وينفذ العمل لازم يبقى يرسلي رسائل شنو سوى، وشنو كمل، ما يكتفي
 * فقط بعرض يقرأ يتأكد ينفذ وغيرها. لازم يدزلي رسائل بشكل مستمر
 * شنو انجز وشنو المشكلة الي واجهها وشلون راح يحلها».
 *
 * General principle: while actually executing, Crow sends real
 * progress messages into the chat — what he just accomplished,
 * what problem he hit, and how he will solve it — derived from
 * real tool results only, one message per tool round (no flood),
 * never repeated wording, never invented progress. The header
 * verbs (يقرأ/يتأكد/ينفّذ) stay, but they are no longer the
 * only sign of life.
 */

/** One honest progress line from a real tool result. Pure. */
fun crow156ProgressLine(name: String, result: String): String {
    val body = redactSecrets(result).trim()
    val first = body.lineSequence().firstOrNull { it.isNotBlank() }
        ?.trim()?.take(220).orEmpty()
    val failed = listOf("تعذّر", "تعذر", "فشل", "خطأ", "error",
        "failed", "exception", "HTTP 4", "HTTP 5")
        .any { body.contains(it, ignoreCase = true) }
    return if (failed)
        "واجهتني مشكلة بـ$name: $first\nراح أعالج سببها وأعيد " +
            "المحاولة بطريقة ثانية، وأكمل المهمة دون ما أوقفها."
    else
        "كملت $name: $first"
}

/** Aggregate one round's tool results into ONE progress message
 *  (continuous reporting without flooding). Pure. */
fun crow156RoundMessage(pairs: List<Pair<String, String>>): String {
    if (pairs.isEmpty()) return ""
    val lines = pairs.map { crow156ProgressLine(it.first, it.second) }
        .distinct()
    return "🔨 تقدّم الشغل يا آرام:\n" + lines.joinToString("\n")
}

/** Send only genuinely new progress — no repeated wording. Pure. */
fun crow156ShouldSend(message: String,
                      previousCrowMessages: List<String>): Boolean {
    if (message.isBlank()) return false
    return previousCrowMessages.takeLast(12)
        .none { it.trim() == message.trim() }
}
