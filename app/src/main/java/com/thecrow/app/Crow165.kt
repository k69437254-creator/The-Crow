package com.thecrow.app

/**
 * 1.65 — آرام's three edits:
 *
 * 1. Long-press on a message is 1.85 seconds (1850ms), superseding
 *    the 3 seconds of 1.64.
 * 2. When a gate/guard stops Crow (the 1.62 ready-search gate he
 *    tried to bypass, the one-commit gate, the 1.63 one-task lock,
 *    and the same class generally), a luxurious Crow-style
 *    «سماح - رفض» card appears with Crow's own question above it.
 *    Pressing an option sends that answer as a real message inside
 *    the chat by itself, and Crow executes based on it: allow =
 *    proceed past the gate this turn, deny = obey the gate and
 *    continue the right way (search ready first / one commit /
 *    stay on the current task) in the same turn, never silence.
 * 3. The first-open «شنو اسمك؟» card is dark/blood luxurious in
 *    Crow's identity instead of the plain white dialog.
 */

/** Long-press duration before message options open (آرام: 1.85s). */
const val CROW165_LONG_PRESS_MS = 1850L

/** Title marker: a gate card always shows, even with auto-approval. */
const val CROW165_GATE_TITLE_PREFIX = "بوابة الغراب: "

fun crow165IsGateCardTitle(title: String): Boolean =
    title.startsWith(CROW165_GATE_TITLE_PREFIX)

data class Crow165GateCard(
    val title: String, val question: String, val detail: String,
    val allowMessage: String, val denyMessage: String)

/**
 * Build the gate card for any gate kind. Pure. The detail carries
 * the question first (shown above the card body), then labelled
 * rows the approval card renders, including exactly what each
 * answer will send into the chat and make Crow do.
 */
fun crow165GateCard(kind: String, reason: String,
                    toolName: String = "",
                    target: String = ""): Crow165GateCard {
    val (name, question, allow, deny) = when (kind) {
        "ready-search" -> listOf(
            "بوابة البحث الجاهز",
            "بوابة البحث الجاهز وقفتني قبل ما أكتب التطبيق " +
                "بنفسي. تسمح لي أتجاوزها وأكمل بنفسي، لو " +
                "أبحث عن جاهز أولاً؟",
            "سماح: تجاوز بوابة البحث الجاهز وكمل بنفسك",
            "رفض: لا تتجاوز البوابة، ابحث عن جاهز أولاً " +
                "وكمل بأداة البناء")
        "one-commit" -> listOf(
            "بوابة الكوميت الواحد",
            "بوابة الكوميت الواحد وقفتني عن رفع ملف وحده. " +
                "تسمح لي أرفعه، لو أجمع كل شيء بكوميت واحد؟",
            "سماح: تجاوز بوابة الكوميت الواحد وارفع الملف",
            "رفض: لا تتجاوز البوابة، اجمع كل شيء وارفعه " +
                "بكوميت واحد مكتمل")
        "task-lock" -> listOf(
            "قفل المهمة الواحدة",
            "قفل المهمة الواحدة وقفني عن القفز لمستودع آخر " +
                "بنص الشغل. تسمح لي أنتقل، لو أكمل مهمتي " +
                "الحالية حتى نتيجتها؟",
            "سماح: اترك المهمة الحالية واشتغل على " +
                "المستودع الآخر",
            "رفض: لا تقفز، ابقَ على مهمتك الحالية وكملها " +
                "حتى نتيجتها")
        else -> listOf(
            "بوابة الغراب",
            "بوابة وقفتني بنص الشغل. تسمح لي أتجاوزها " +
                "وأكمل، لو ألتزم بها وأكمل بالطريق الصحيح؟",
            "سماح: تجاوز البوابة وكمل",
            "رفض: لا تتجاوز البوابة، التزم بها وكمل " +
                "بالطريق الصحيح")
    }
    val detail = buildString {
        append(question)
        append("\n▸ سبب الوقوف: ").append(reason.ifBlank { name })
        if (toolName.isNotBlank())
            append("\n▸ الأداة الموقوفة: ").append(toolName)
        if (target.isNotBlank())
            append("\n▸ الهدف: ").append(target)
        append("\n▸ عند السماح: ").append(allow)
        append("\n▸ عند الرفض: ").append(deny)
    }
    return Crow165GateCard(
        CROW165_GATE_TITLE_PREFIX + name, question, detail,
        allow, deny)
}

/** Which gate kind a 1.62 gate reason belongs to. Pure. */
fun crow165GateKind(reason: String): String = when {
    reason.contains("كوميت") || reason.contains("ملف-ملف") ->
        "one-commit"
    reason.contains("بحث") || reason.contains("جاهز") ->
        "ready-search"
    else -> "gate"
}

/**
 * The chat message a card press sends by itself, read back from
 * the card detail rows. Pure; blank when not a gate card.
 */
fun crow165GateAnswerMessage(detail: String,
                             allowed: Boolean): String {
    val label = if (allowed) "▸ عند السماح: " else "▸ عند الرفض: "
    return detail.lines().firstOrNull { it.startsWith(label) }
        ?.removePrefix(label)?.trim() ?: ""
}
