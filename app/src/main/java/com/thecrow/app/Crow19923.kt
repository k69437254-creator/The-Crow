package com.thecrow.app

// Crow Agent 1.99.23 — آرام live video 2026-12-25: «ما خطبه؟
// كلما اذكر التطبيق ينفذ». He wrote «انسى امر التطبيق نهائياً
// يا غبي» and «انسى التطبيق لا تصنع» and «توقف», and Crow
// REOPENED the Lumen Notes pinned plan and executed it instead
// of cancelling. Roots, one class:
//  1) crow187IsAppOrder: a short phrase containing «التطبيق»
//     matched the name-alone path, and «لا تصنع» matched the
//     creation verb «صنع» — negation was never checked, so a
//     cancellation read as a build order, and that false order
//     then CLEARED the stop latch (1.96 rule) and re-posted
//     the pinned plan.
//  2) «انسى/ألغِ/اترك التطبيق» was not a stop phrase, so no
//     latch, no plan cancellation.
// Fix, general (examples are acceptance, not boundaries):
// negation/cancellation of the whole class — forget/leave/
// cancel verbs, «لا + فعل تنفيذ», «ما/مو أريد + بناء», English
// don't/never/forget/cancel — is NEVER a build order, never
// resumes work, never clears the latch; with a work target it
// IS a stop that latches and cancels the pinned plan + task.
// A build runs only on a positive explicit creation order.
// «لا توقف، سوّي تطبيق…» stays a positive order (negating the
// stop is not negating the build), and a fresh positive clause
// after cancelling an old one («انسى ذاك، سوّي تطبيق مذكرة»)
// still executes the NEW order only.

const val CROW19923_BATCH = true

private val CROW19923_EXEC_VERBS = listOf(
    "تصنع", "تصنعلي", "تسوي", "تسويلي", "تبني", "تبنيلي",
    "تنشئ", "تنشي", "تنشأ", "تصمم", "تبرمج", "تجهز", "تعمل",
    "تنفذ", "تكمل", "تواصل", "تستمر", "ترفع", "تنشر", "تشتغل",
    "تبدا", "تبدي", "تطور", "تخترع", "تثبت", "تنزل", "تحمل")

private val CROW19923_CANCEL_VERBS = listOf(
    "انسى", "انسه", "انساه", "انساها", "انسي", "الغي", "الغيه",
    "الغيها", "الغاء", "اترك", "اتركه", "اتركها", "عوف", "عوفه",
    "عوفها", "بطل", "بطلها", "كنسل", "الغ", "forget", "cancel",
    "drop", "abort", "scrap")

private val CROW19923_WORK_TARGETS = listOf(
    "التطبيق", "تطبيق", "الامر", "امر", "المهمه", "مهمه",
    "الشغل", "شغل", "البناء", "بناء", "المشروع", "مشروع",
    "الخطه", "خطه", "الموضوع", "السالفه", "هذا", "هاي", "ذاك",
    "app", "application", "apk", "task", "plan", "project",
    "build", "it", "that")

/** A fresh POSITIVE creation clause after position [from]:
 *  creation verb + app noun, not itself negated. Pure. */
private fun crow19923PositiveClauseAfter(t: String,
                                         from: Int): Boolean {
    if (from >= t.length) return false
    val rest = t.substring(from)
    val verb = Regex("(سوي|اصنع|ابني|انشئ|انشي|صمم|برمج|جهز|" +
        "اعمل|قم بصنع|قوم بصنع|create|build|make|develop)")
        .find(rest) ?: return false
    val before = rest.substring(0, verb.range.first)
    if (before.trimEnd().endsWith("لا") ||
        before.trimEnd().endsWith("ما") ||
        before.trimEnd().endsWith("مو")) return false
    val after = rest.substring(verb.range.first)
    return listOf("تطبيق", "ابلكيشن", "برنامج", "مشروع", "app",
        "application", "apk").any { after.contains(it) }
}

/**
 * True when آرام negates/cancels work in any phrasing of the
 * class. Never for «لا توقف» (don't stop) and never when a
 * fresh positive creation clause follows the cancellation
 * (that new order is his, the cancelled one is dead). Pure.
 */
fun crow19923IsNegationOrCancel(text: String): Boolean {
    val t = crow141Normalize(text)
    if (t.isBlank()) return false
    // Negating the STOP is a continue order, not a cancel —
    // unless a real cancel phrase also stands in the message.
    val dontStop = listOf("لا توقف", "لا تتوقف", "لاتوقف",
        "لا توقفه", "لا توقفها", "لا تنهي", "لا تغلق",
        "dont stop", "do not stop", "don t stop")
        .any { t.contains(crow141Normalize(it)) }
    var cancelEnd = -1
    // «لا/ما/مو + فعل تنفيذ» — negated execution verb class.
    for (neg in listOf("لا", "ما", "مو", "ماكو داعي")) {
        for (v in CROW19923_EXEC_VERBS) {
            val p = "$neg $v"
            val i = t.indexOf(crow141Normalize(p))
            if (i >= 0) cancelEnd = maxOf(cancelEnd,
                i + crow141Normalize(p).length)
        }
    }
    // Forget/leave/cancel verb (+ work target, or bare with
    // «نهائيا/خلاص» force, or English forget it/cancel that).
    for (v in CROW19923_CANCEL_VERBS) {
        val nv = crow141Normalize(v)
        val m = Regex("(^| )" + Regex.escape(nv) + "( |$)")
            .find(t) ?: continue
        val after = t.substring(m.range.last + 1)
        val target = CROW19923_WORK_TARGETS.any {
            after.contains(crow141Normalize(it)) }
        val force = listOf("نهائيا", "خلاص", "تماما", "ابد")
            .any { t.contains(crow141Normalize(it)) }
        if (target || force || nv in listOf("forget", "cancel",
                "abort", "scrap"))
            cancelEnd = maxOf(cancelEnd, m.range.last + 1)
    }
    // «ما/مو/لا أريد» + work target = stated refusal of the work.
    for (p in listOf("ما اريد", "مو اريد", "لا اريد", "ما ابي",
            "مو ابي", "ما احتاج", "مو محتاج", "dont want",
            "do not want", "never build", "never make",
            "dont build", "do not build", "dont create",
            "do not create", "dont make", "do not make",
            "dont continue", "do not continue",
            // 1.99.25: crow141Normalize turns "don't" into
            // "don t", so the apostrophe forms never matched
            // "dont …" and «don't build the app» failed CI.
            "don t want", "don t build", "don t create",
            "don t make", "don t continue")) {
        val np = crow141Normalize(p)
        val i = t.indexOf(np)
        // 1.99.24: «مو اريد تبني شي» — refusal + execution verb
        // (or «شي») is a work refusal even with no app noun;
        // requiring a work target let it through and failed CI.
        if (i >= 0 && (CROW19923_WORK_TARGETS.any {
                t.contains(crow141Normalize(it)) } ||
                CROW19923_EXEC_VERBS.any {
                    t.contains(crow141Normalize(it)) } ||
                t.contains("شي")))
            cancelEnd = maxOf(cancelEnd, i + np.length)
    }
    if (cancelEnd < 0) return false
    if (dontStop && cancelEnd <= t.indexOf("توقف") + 4 &&
        !CROW19923_CANCEL_VERBS.any {
            t.contains(crow141Normalize(it)) }) return false
    // A fresh positive order after the cancellation wins for
    // the NEW work only («انسى ذاك التطبيق، سوّي تطبيق مذكرة»).
    if (crow19923PositiveClauseAfter(t, cancelEnd)) return false
    return true
}

/**
 * Cancellation aimed at work — a STOP: latch + cancel pinned
 * plan/task. Bare negation of one verb («لا تصنع») with a work
 * target or standing alone after work counts; a question about
 * cancelling does not. Pure.
 */
fun crow19923IsWorkCancel(text: String): Boolean {
    if (!crow19923IsNegationOrCancel(text)) return false
    val t = crow141Normalize(text)
    // 1.99.55: asking/quoting about cancelling anywhere in
    // the message («يعني لا تصنع التطبيق؟», «قال لي لا
    // تصنع») is talk, not a stop order.
    if (text.contains("؟") || text.contains("?")) {
        val imperative = listOf("توقف", "انسى", "الغي",
            "اترك").any { t.startsWith(crow141Normalize(it)) }
        if (!imperative) return false
    }
    if (listOf("قال لي", "قاللي", "يقول", "يعني", "قصدك",
            "he said", "she said").any {
            t.contains(crow141Normalize(it)) }) return false
    val question = listOf("ليش", "لماذا", "هل", "شلون", "كيف",
        "شنو", "متى").any { t.startsWith(crow141Normalize(it)) }
    if (question) return false
    // «بطل التطبيق» = star of the app, not cancel.
    if (t.startsWith(crow141Normalize("بطل")) &&
        !listOf("نهائيا", "خلاص", "لا تصنع", "لا تسوي").any {
            t.contains(crow141Normalize(it)) }) return false
    return true
}

fun crow19923PromptNote(): String = """
قاعدة 1.99.23 الملزمة:
- ذكر التطبيق أو نفيه أو «انسى/ألغِ/اترك/لا تصنع/ما أريد» بأي صياغة ليس أمر بناء أبداً ولا يستأنف شغلاً ولا يمسح قفل التوقف؛ البناء فقط بأمر إنشاء صريح إيجابي. «توقف» وإلغاء العمل قفل دائم يلغي الخطة المثبتة والمهمة، ولا تُفتح إلا بأمر جديد صريح، والكلام العادي أو ذكر التطبيق لا يمسح القفل.
""".trimIndent()
