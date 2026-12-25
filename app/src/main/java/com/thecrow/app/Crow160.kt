package com.thecrow.app

/**
 * Crow 1.60 — never stop mid-task without a real reason.
 *
 * Aram live 2026-12-24 07:09: «ليش توقف؟» — Crow said «تقدم كبير!
 * مشكلة Gradle/Java انحلت. هسة ic_launcher not found محتاجين أيقونة
 * للتطبيق. خليني أضيف أيقونة بسيطة:» then went «متصل» and stopped.
 * Root class, general principle (not that one sentence): the promise
 * guard only knew «خليني أتأكد/أفحص» phrases, so any other next-step
 * narration («خليني أضيف/أصلح/أكمل…», a tail ending in a colon, «هسة
 * محتاجين…») ended the turn as if it were a result, and the stall
 * watchdog only notified — it never resumed the dead turn itself.
 *
 * Rule: a reply that announces a next step is not a result. While a
 * task is unfinished (failure evidence, or an explicit execute order)
 * and no real blocker that only آرام can clear is being asked for,
 * the loop forces a real tool call and continues to the result.
 * The watchdog self-resumes a dead/stalled turn from its checkpoint.
 */

/** True when the reply tail announces a next step instead of
 *  delivering a result — any verb, any phrasing. */
fun crow160UnfinishedNextStep(text: String): Boolean {
    val t = text.trim()
    if (t.isBlank()) return false
    val tail = t.takeLast(260).lowercase()
    // «خليني/دعني/خلّيني + أي فعل» — intention, not execution.
    if (Regex("(خليني|خلّيني|خلينى|دعني|دعينا)\\s+\\S+")
            .containsMatchIn(tail)) return true
    // «راح/سأ/سوف + فعل» in the tail with nothing done after it.
    if (Regex("(راح|رح)\\s+(أ|ا)\\S+").containsMatchIn(tail) &&
        !tail.contains("خلصت") && !tail.contains("كملت")) return true
    if (Regex("س(أ|ا)(ضيف|صلح|كمل|نفذ|رفع|بني|عدل|غير|بدأ|تابع)")
            .containsMatchIn(tail)) return true
    // «هسة/الآن محتاجين/نحتاج/لازم…» — a pending need, not a result.
    if (Regex("(هسة|هسه|الآن|الان)\\s+[^.\\n]{0,60}" +
            "(محتاجين|نحتاج|لازم|يبقى|بقي|تبقى|المتبقي)")
            .containsMatchIn(tail)) return true
    if (listOf("الخطوة الجاية", "الخطوة التالية", "الخطوه الجايه",
            "next step", "let me add", "let me fix", "let me continue",
            "i'll add", "i will add", "i'll fix", "i will fix")
            .any { tail.contains(it) }) return true
    // Ends mid-announcement: a trailing colon after a work verb.
    if ((t.endsWith(":") || t.endsWith(":")) &&
        listOf("أضيف", "اضيف", "أصلح", "اصلح", "أكمل", "اكمل",
            "أنفذ", "انفذ", "أرفع", "ارفع", "أبني", "ابني", "أعدل",
            "اعدل", "أبدأ", "ابدا", "add", "fix")
            .any { tail.contains(it) }) return true
    return false
}

/** A real blocker only آرام can clear (code/captcha/login/approval/
 *  a question he must answer) is a legitimate stop; anything else
 *  mid-task is not. */
fun crow160AsksRealBlocker(text: String): Boolean {
    val t = text.lowercase()
    val asks = t.contains("؟") || t.contains("?")
    val blocker = listOf("كابتشا", "captcha", "رمز التحقق", "كود التحقق",
        "سجل دخول", "تسجيل دخول", "موافقتك", "وافق", "أرسل لي الرقم",
        "ارسل لي الرقم", "أعطني الكود", "اعطني الكود", "رقم هاتفك",
        "تحقق بشري", "2fa", "otp").any { t.contains(it) }
    return asks && blocker
}

/** Issue text when the model tries to end an unfinished task with
 *  next-step narration; null when stopping is legitimate. */
fun crow160MidTaskStopIssue(text: String, toolEvidence: List<String>,
                            explicitExecute: Boolean): String? {
    if (!crow160UnfinishedNextStep(text)) return null
    if (crow160AsksRealBlocker(text)) return null
    val evidence = toolEvidence.joinToString("\n").lowercase()
    val unfinished = explicitExecute || listOf(
        "فشل", "failed", "failure", "not found", "error", "خطأ",
        "تعذّر", "تعذر", "مكسور", "غير موجود", "exit=", "exception")
        .any { evidence.contains(it) }
    if (!unfinished) return null
    return "أنهيتَ ردك بإعلان خطوة جاية («خليني أضيف/أصلح…») والمهمة " +
        "بعدها ما خلصت — هذا توقف وسط المهمة بلا سبب. ممنوع: نفّذ " +
        "الخطوة الآن بأداة حقيقية بهذا الرد نفسه وكمل حتى النتيجة " +
        "والدليل، أو قل بصدق العائق الحقيقي الذي بيد آرام وحده."
}

/** Watchdog self-resume decision (pure, testable): a busy turn whose
 *  job died, or that made no real progress for 5 minutes, resumes
 *  itself from checkpoint — at most once per 5 minutes, never after
 *  آرام's stop latch. */
fun crow160ShouldSelfResume(busy: Boolean, jobActive: Boolean,
                            lastProgressAt: Long, now: Long,
                            lastResumeAt: Long,
                            stopLatched: Boolean): Boolean {
    if (!busy || stopLatched) return false
    if (now - lastResumeAt < 300_000L) return false
    // 1.99 (آرام: «لازم يبقى شغال بشكل دائم»): an active job
    // is never cancelled mid-task for slow progress (long
    // build polling is real work); only a dead turn resumes.
    return !jobActive
}

fun crow160PromptNote(): String =
    "\nقاعدة عدم التوقف وسط المهمة: إعلان خطوة جاية («خليني أضيف/أصلح/" +
    "أكمل»، «هسة محتاجين…»، رد ينتهي بنقطتين) مو نتيجة ولا ينهي " +
    "المهمة؛ نفّذها بأداة بنفس الرد وكمل حتى النتيجة والدليل. " +
    "التوقف المشروع فقط: نتيجة كاملة، أو عائق حقيقي بيد آرام وحده " +
    "(كود/كابتشا/دخول/موافقة) تسأله عنه صراحة، أو أمر إيقاف منه.\n"

/** Bare resume word: «كمل» and its class — a real resume order. */
fun crow160IsResumeWord(text: String): Boolean =
    text.trim().trim('.', '!', '؟', '?') in setOf(
        "كمل", "كمّل", "واصل", "استمر", "استأنف", "اكمل", "أكمل",
        "كمله", "كمّله", "واصله", "continue", "resume")

/** Progress line worth sending: specific accomplished work only.
 *  Generic filler («كملت: عمل», «اشتغلت على workspace/projects»)
 *  is silence, not progress. Pure. */
fun crow160ProgressWorthSending(line: String): Boolean {
    val t = line.replace(Regex("[\\u2066-\\u2069]"), "").trim()
    if (t.isBlank()) return false
    val body = t.removePrefix("كملت:").trim()
    if (body.length < 12) return false
    val generic = listOf("عمل", "اشتغلت على workspace",
        "يشتغل على workspace", "اشتغلت على projects",
        "اشتغلت على المشروع", "نفّذت عمل", "نفذت عمل",
        "اشتغلت على ملف", "كملت عمل")
    if (generic.any { body.startsWith(it) }) return false
    // A bare path with no verb/object detail is not progress.
    if (Regex("^(اشتغلت|يشتغل) على [\\w./-]+$").matches(body))
        return false
    return true
}

/** Semantic progress dedupe: a round message whose every line was
 *  already sent (even inside a different round) is not sent again. */
fun crow160ProgressIsNew(message: String,
                         previousCrowMessages: List<String>): Boolean {
    fun lines(s: String) = s.lineSequence().map {
        it.replace(Regex("[\\u2066-\\u2069]"), "").trim()
    }.filter { it.isNotBlank() && !it.startsWith("✅") && !it.startsWith("🔨") }.toSet()
    val mine = lines(message)
    if (mine.isEmpty()) return false
    val seen = previousCrowMessages.takeLast(16)
        .flatMap { lines(it) }.toSet()
    return mine.any { it !in seen }
}
