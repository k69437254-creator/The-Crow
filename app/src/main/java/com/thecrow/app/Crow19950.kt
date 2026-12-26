package com.thecrow.app

// 1.99.50 (آرام live 07:23): repair attempt 12 on a
// notes repo, and the crow's answer about the app idea
// («CrowDesign تصميم ذكي») was wrong — it invented from
// a file name instead of the pinned original goal.
// Fix: idea questions answered deterministically from
// the pinned plan's original goal; and no futile repair
// attempts without progress — the same error signature
// three times in a row escalates straight to the proven
// verified template path instead of circling.

const val CROW19950_BATCH = true

/** «شنو فكرة التطبيق؟» and its class. Pure. */
fun crow19950IsIdeaQuestion(text: String): Boolean {
    val t = crow162Normalize(text)
    if (crow19949ExplicitAppCreation(text)) return false
    return listOf("فكره التطبيق", "فكرة التطبيق",
        "شنو فكره", "ما فكره", "فكرته شنو",
        "شنو هذا التطبيق", "هذا التطبيق شنو",
        "شنو يسوي التطبيق", "وظيفه التطبيق",
        "what is the app idea", "app idea")
        .any { t.contains(crow162Normalize(it)) }
}

/** Idea answer from the pinned original goal only —
 *  never invented from a file or class name. */
fun crow19950IdeaAnswer(store: CrowStore): String {
    val plan = store.plan196
    return if (plan == null || plan.goal.isBlank())
        "ما عندي هدف أصلي مثبت لخطة حالية حتى أجاوب " +
            "منه، وما أخترع فكرة من اسم ملف."
    else "فكرة التطبيق من هدفك الأصلي المثبت: " +
        plan.goal.trim() +
        if (plan.appName.isNotBlank())
            " — واسمه " + plan.appName + "."
        else "."
}

/** Error signature: conclusion + missing symbols. Pure. */
fun crow19950ErrorSignature(log: String): String =
    crow19928CompactErrors(log)
        .map { it.symbol.ifBlank { it.text.take(60) } }
        .distinct().sorted().joinToString("|")
        .ifBlank { crow19935ErrorLinesOnly(log).take(120) }

/** Same signature 3x consecutively = futile circling. */
fun crow19950IsFutile(history: List<String>,
        signature: String): Boolean =
    signature.isNotBlank() && history.takeLast(2)
        .let { it.size == 2 && it.all { s -> s == signature } }

fun crow19950PromptNote(): String =
    "\nقاعدة 1.99.50 الملزمة من آرام: جواب فكرة التطبيق " +
    "من الهدف الأصلي المثبت فقط، لا اختراع من اسم ملف " +
    "أو كلاس. ولا محاولات إصلاح عبثية بلا تقدم: نفس " +
    "الخطأ ثلاث مرات يصعّد مباشرة لمسار مثبت متحقق. " +
    "مدمج حتمياً.\n"
