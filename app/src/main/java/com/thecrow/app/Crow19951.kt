package com.thecrow.app

// 1.99.51 (آرام): «ممنوع هلوسة وممنوع كلام مو حقيقي
// ما يمت للهدف بصلة». Every answer about the work comes
// deterministically from the pinned goal and the real
// ledger; any claim without matching evidence is blocked
// before delivery, never narrated.

const val CROW19951_BATCH = true

/** Question about the work itself. Pure. */
fun crow19951IsWorkQuestion(text: String): Boolean {
    if (crow19949ExplicitAppCreation(text)) return false
    val t = crow162Normalize(text)
    return crow19950IsIdeaQuestion(text) ||
        crow19949IsGuardianQuestion(text) ||
        listOf("وين وصلت", "اين وصلت", "شنو سويت",
            "شسويت", "تقدم الشغل", "حاله الشغل",
            "حالة الشغل", "شنو صار بالبناء",
            "البناء شنو", "نجح البناء", "فشل البناء",
            "شنو الهدف", "هدفك شنو", "على شنو تشتغل",
            "شنو تشتغل", "progress", "status of the build")
            .any { t.contains(crow162Normalize(it)) }
}

/** Work answer ONLY from pinned goal + real ledgers. */
fun crow19951WorkAnswer(store: CrowStore): String {
    val plan = store.plan196
    val goalPart = if (plan == null || plan.goal.isBlank())
        "ما عندي هدف مثبت لشغل حالي."
    else "الهدف المثبت: " + plan.goal.trim() +
        (if (plan.appName.isNotBlank())
            " — التطبيق " + plan.appName else "") +
        ". أنجزت " + plan.done.size + " من 5 مراحل" +
        (if (plan.finished) " واكتملت الخطة."
         else if (plan.failed) " والخطة مسجلة فاشلة."
         else " والمتبقي " +
            plan.remaining().joinToString("، ") + ".")
    return goalPart + " " +
        crow19915ConsultSummary(store) + " " +
        crow1996ConsultSummary(store)
}

/** Invented work claim: asserts the app idea/features
 *  with no overlap with the pinned goal, or any action
 *  claim with zero evidence. Blocked, never delivered. */
fun crow19951WorkClaimIssue(text: String, goal: String,
        evidence: List<String>): String? {
    val t = crow162Normalize(text)
    val assertsIdea = listOf("فكره التطبيق هي",
        "فكرة التطبيق هي", "التطبيق عباره عن",
        "التطبيق عبارة عن", "تصميم ذكي")
        .any { t.contains(crow162Normalize(it)) }
    if (assertsIdea && goal.isNotBlank()) {
        val goalTokens = crow162Normalize(goal)
            .split(Regex("\\s+")).filter { it.length >= 3 &&
                it !in setOf("ابني", "تطبيق", "اصنع",
                    "سوّي", "سوي", "اريد", "أريد") }
            .toSet()
        val overlap = goalTokens.count { t.contains(it) }
        if (overlap == 0)
            return "ادعيتَ فكرة/تصميماً لا يمت للهدف " +
                "المثبت «${goal.take(140)}» بصلة — هلوسة " +
                "ممنوعة. جاوب من الهدف المثبت والسجل " +
                "الحقيقي فقط، أو قل بصدق ما لا تعرفه."
    }
    if (evidence.isEmpty() && crow196ClaimsAction(text))
        return "ادعيتَ فعلاً بالشغل بلا دليل مطابق — " +
            "ممنوع هلوسة وممنوع كلام مو حقيقي. نفّذ " +
            "بأداة حقيقية وارجع بالدليل، أو قل بصدق " +
            "من الهدف المثبت والسجل فقط."
    return null
}

fun crow19951PromptNote(): String =
    "\nقاعدة 1.99.51 الملزمة من آرام: ممنوع هلوسة " +
    "وممنوع كلام مو حقيقي ما يمت للهدف بصلة. كل جواب " +
    "عن الشغل من الهدف المثبت والسجل الحقيقي حتمياً، " +
    "وأي ادعاء بلا دليل مطابق يُحجب قبل التسليم. " +
    "مدمج حتمياً.\n"
