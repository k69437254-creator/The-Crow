package com.thecrow.app

/**
 * 1.64 — آرام's five live complaints, fixed at their roots:
 *
 * 1. Long-press on a message takes a full 3 seconds before the
 *    options open (his explicit correction: «لازم تصير 3 ثواني»).
 * 2. No «رد» row in the options; reply is swipe-the-message-left
 *    with a crow-style swipe effect. The quote bar above the input
 *    and the agent understanding the quoted message stay (1.62).
 * 3. Long-press while the agent works must never stop or silence
 *    him: the options menu is a non-focusable popup, not a Dialog
 *    window, so it cannot steal window focus from the live
 *    computer/browser or pause his work; opening it touches no
 *    busy/stop state at all.
 * 4. No «مشاركة» row in the options (nor share-file: same class).
 * 5. No false completion: «خلصت يا سيدي» was the blank-reply
 *    fallback and completion claims passed once the shared claim
 *    counter was exhausted, with file-write success treated as
 *    task success. A completion claim (or a blank reply on a
 *    tool task) now needs real evidence matching the task kind —
 *    for build/fix, a verified successful build — otherwise the
 *    loop is forced to keep working itself, and if it still
 *    cannot prove completion it says so honestly and keeps the
 *    task open for self-resume instead of lying.
 */

/** Long-press duration before message options open (آرام: 3s). */
const val CROW164_LONG_PRESS_MS = 3000L

/** Swipe-left reply: visual offset clamp + trigger (dp values). */
const val CROW164_SWIPE_MAX_DP = 96f
const val CROW164_SWIPE_TRIGGER_DP = 72f

/** Only leftward swipe moves the bubble; clamped, never right. */
fun crow164SwipeOffsetDp(rawDp: Float): Float =
    rawDp.coerceIn(-CROW164_SWIPE_MAX_DP, 0f)

/** Reply fires once the left swipe passes the trigger. */
fun crow164SwipeTriggers(offsetDp: Float): Boolean =
    offsetDp <= -CROW164_SWIPE_TRIGGER_DP

/** 0..1 progress for the crow reply badge fade/scale. */
fun crow164SwipeProgress(offsetDp: Float): Float =
    (-offsetDp / CROW164_SWIPE_TRIGGER_DP).coerceIn(0f, 1f)

/**
 * Options rows, in order. Reply and share are deliberately absent:
 * reply is the swipe, share was removed at آرام's order.
 */
fun crow164MenuItems(mine: Boolean, hasText: Boolean,
                     hasFile: Boolean): List<String> {
    val items = mutableListOf<String>()
    if (!mine) items += "غلط"
    if (hasText) { items += "نسخ"; items += "تحديد" }
    if (hasFile) { items += "حفظ الملف"; items += "فتح الملف" }
    return items
}

/** Completion-claim wording (class, not one phrase). */
fun crow164ClaimsCompletion(text: String): Boolean {
    val t = text.lowercase()
    if (listOf("ما خلصت", "بعد ما خلصت", "لم أنته", "ما كملت",
            "بعدني", "ما زلت", "لسا", "not done", "not finished")
            .any { t.contains(it) }) return false
    return listOf("خلصت", "كملت", "أنجزت", "انجزت", "انتهيت",
        "تم بنجاح", "اكتمل", "جاهز يا", "خلصنا", "done",
        "finished", "completed").any { t.contains(it) }
}

/** Last structured tool status in the evidence, if any. */
fun crow164LastEvidenceStatus(evidence: List<String>): String {
    val joined = evidence.joinToString("\n")
    val statuses = Regex("حالة=(SUCCEEDED|FAILED|BLOCKED|" +
        "WAITING_FOR_USER|WAITING_FOR_LOGIN|CANCELLED|success|failure|blocked)")
        .findAll(joined).map { it.groupValues[1] }.toList()
    return statuses.lastOrNull() ?: ""
}

/** Verified successful build evidence (build/fix acceptance). */
fun crow164HasBuildSuccess(evidence: List<String>): Boolean {
    val e = evidence.joinToString("\n").lowercase()
    val buildWords = listOf("بناء", "build", "ci", "actions",
        "workflow", "apk")
    val okWords = listOf("نجح", "ناجح", "success", "succeeded",
        "أخضر", "اخضر", "completed/success")
    return buildWords.any { e.contains(it) } &&
        okWords.any { e.contains(it) } &&
        !e.substringAfterLast("بناء").contains("فشل")
}

/**
 * Why this final text may not be delivered as completion, or null
 * when it may. Blank text on a tool task is treated as an
 * unproven completion, never dressed up as «خلصت».
 */
fun crow164CompletionIssue(text: String, evidence: List<String>,
                           kind: String, needsTools: Boolean,
                           explicitExecute: Boolean): String? {
    if (!needsTools && !explicitExecute) return null
    val blank = text.isBlank()
    if (!blank && !crow164ClaimsCompletion(text)) return null
    // A real blocker in آرام's hands is an honest stop, not a lie.
    if (!blank && crow160AsksRealBlocker(text)) return null
    if (evidence.isEmpty())
        return "أعلنتَ الإنجاز (أو رجعتَ فارغاً) بلا أي دليل أداة " +
            "بهذه المهمة — ممنوع. نفّذ المهمة الآن بأدوات حقيقية " +
            "حتى نتيجتها والتحقق منها، ولا ترجع لآرام قبل الدليل."
    val last = crow164LastEvidenceStatus(evidence)
    if (last in setOf("FAILED", "BLOCKED", "CANCELLED", "failure"))
        return "آخر نتيجة أداة عندك فاشلة/محظورة ومع ذلك أعلنتَ " +
            "الإنجاز — هذا كذب. أصلح سبب الفشل بنفسك الآن، " +
            "أعد المحاولة بطريقة صحيحة، وتحقق من النتيجة قبل " +
            "أي إعلان إنجاز."
    if (kind in setOf("build", "fix") &&
        !crow164HasBuildSuccess(evidence))
        return "أعلنتَ الإنجاز بلا دليل بناء/اختبار ناجح — نجاح " +
            "كتابة ملف أو رفعه مو إنجاز مهمة بناء. أكمل بنفسك: " +
            "ارفع كوميتاً واحداً مكتملاً، راقب البناء، أصلح كل " +
            "أسباب فشله دفعة واحدة حتى يخضرّ، وارجع بدليل " +
            "البناء الناجح فقط."
    if (blank)
        return "رجعتَ برد فارغ والمهمة تحتاج أدوات — الفراغ مو " +
            "إنجاز. أكمل المهمة بنفسك الآن حتى نتيجتها " +
            "والدليل، دون انتظار تنبيه آرام."
    return null
}

/** Honest non-completion: task stays open, self-resume promised. */
fun crow164HonestIncomplete(): String =
    "ما خلصت بعد يا سيدي، وما راح أدّعي إنجاز ما تحقق. " +
        "مهمتك ما زالت مفتوحة عندي وسأستأنفها تلقائياً " +
        "وأكملها بنفسي حتى نتيجتها والدليل."
