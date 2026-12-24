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

/** One honest progress line from a real tool result. 1.57:
 *  human specific wording, structured outcome — a success is
 *  never a "problem", never raw tool text. Pure. */
fun crow156ProgressLine(name: String, result: String): String =
    crow157ProgressLine(name, org.json.JSONObject(), result)

/** Aggregate one round's tool results into ONE progress message
 *  (continuous reporting without flooding). Pure. */
fun crow156RoundMessage(pairs: List<Pair<String, String>>): String =
    crow157RoundMessage(pairs.map {
        Triple(it.first, org.json.JSONObject(), it.second) })

/** Send only genuinely new progress — no repeated wording. Pure. */
fun crow156ShouldSend(message: String,
                      previousCrowMessages: List<String>): Boolean {
    if (message.isBlank()) return false
    // 1.60: semantic dedupe — same lines inside another round
    // message are still a repeat.
    return crow160ProgressIsNew(message, previousCrowMessages)
}
