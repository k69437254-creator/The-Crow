package com.thecrow.app

import java.util.concurrent.ConcurrentLinkedQueue

/**
 * 1.54.0 — Aram's order while Crow was working: «اگدر اراسله حتى
 * وهو يشتغل بدون ما اوقفه… اكتبله ها وين وصلت او أي كلام آخر
 * ويجاوبني بدون ما تخرب المهمة او يتوقف، يبقى شغال طبيعي
 * يجاوبني ويبقى مستمر على عمله، بس لازم يجاوبني على الشي الي
 * يسويه بالفعل».
 *
 * Professional design, general principle:
 *  - While a task runs, Aram can message Crow at any moment. The
 *    running task is never stopped, restarted or corrupted.
 *  - Chat / questions get an immediate side answer built ONLY
 *    from his actual live state (header, current step, last
 *    steps, live terminal tail, tracked plan) — what he is really
 *    doing now, never invented progress.
 *  - A new instruction / addition / correction sent mid-work is
 *    acknowledged at once and injected into the running task at
 *    its next round, so the same task absorbs it and continues.
 *  - Stop / close-window / progress keep their existing instant
 *    paths; this layer sits beside them, never above them.
 */

/** Mid-work instructions waiting to enter the running task. */
object Crow154Inbox {
    private val queue = ConcurrentLinkedQueue<String>()
    fun offer(text: String) { if (text.isNotBlank()) queue.add(text) }
    fun drain(): List<String> {
        val out = mutableListOf<String>()
        while (true) out.add(queue.poll() ?: break)
        return out
    }
    fun pending(): Int = queue.size
    fun clear() = queue.clear()
}

/** "instruction" = a new order/addition/correction to absorb into
 *  the running task; "chat" = talk/question answered from live
 *  state. General intent, not Aram's example wording. Pure. */
fun crow154SideKind(text: String): String {
    val t = text.trim().lowercase()
    if (t.isBlank()) return "chat"
    // 1.63: a mid-work correction joins the same task and the
    // task continues — it is never chat and never a stop.
    if (crow163IsCorrection(text)) return "instruction"
    val instructionHeads = listOf(
        "ضيف", "أضف", "اضف", "سوّي", "سوي", "نفذ", "نفّذ", "غيّر",
        "غير", "بدّل", "بدل", "عدّل", "عدل", "احذف", "امسح", "ارفع",
        "ابني", "ابنِ", "اصنع", "اكتب", "افتح", "اغلق", "أغلق",
        "ابحث", "دور", "دوّر", "نزّل", "نزل", "ثبّت", "ثبت", "ارسل",
        "أرسل", "راسل", "كمل", "كمّل", "واصل", "استمر", "زيد",
        "قلل", "كبّر", "صغّر", "خلي", "خلّي", "اجعل", "حوّل",
        "بعد ما تخلص", "من تخلص", "وهم", "أيضاً", "ايضا", "كذلك",
        "بدلاً", "بدلا", "مو هيج", "مو هيچ", "غلط", "صحح", "صلح",
        "أصلح", "اصلح", "add ", "make ", "build ", "change ",
        "fix ", "also ", "instead")
    return if (instructionHeads.any { t.startsWith(it) ||
            t.contains(" $it") }) "instruction" else "chat"
}

/** His actual live state, as text — the only source a side answer
 *  may use. Pure. */
fun crow154LiveSnapshot(header: String, title: String,
                        stepTitles: List<String>,
                        terminalTail: String,
                        planSummary: String): String {
    val sb = StringBuilder()
    sb.append("الحالة: ").append(header.ifBlank { "شغال" })
    if (title.isNotBlank()) sb.append("\nالخطوة الحالية: ").append(title)
    if (planSummary.isNotBlank())
        sb.append("\nالخطة المتتبعة: ").append(planSummary)
    stepTitles.takeLast(5).forEach {
        sb.append("\n• ").append(it) }
    val tail = terminalTail.trim().lines().takeLast(4)
        .joinToString("\n")
    if (tail.isNotBlank()) sb.append("\nآخر ما بالتيرمنال:\n").append(tail)
    return sb.toString()
}

/** Immediate Iraqi side answer from actual live state — used as
 *  the fallback and as the factual spine of the model answer.
 *  Pure. */
fun crow154SideFallback(snapshot: String, kind: String): String =
    if (kind == "instruction")
        "تمام يا آرام، وصلتني إضافتك وضممتها للمهمة الجارية نفسها " +
        "بدون ما أوقفها. هسه أني:\n$snapshot\nأكمل وأرجع لك بالنتيجة والدليل."
    else
        "أني شغال يا آرام وما وقفت. هذا الي أسويه بالفعل هسه:\n" +
        "$snapshot\nأكمل على مهمتي وأرجع لك بالنتيجة والدليل."
