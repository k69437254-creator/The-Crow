package com.thecrow.app

/**
 * 1.51 — Aram's orders, general principles not example-matching:
 *
 * 1. Time understanding: ANY task with ANY duration in ANY phrasing
 *    («تناقش مع ديب سيك لمدة 5 دقائق ثم انهي وبلغني», «سولف ويه
 *    كوين نص ساعة», «ابحث ربع ساعة», "talk to Gemini for 2 hours")
 *    runs against a real deadline, ends by itself when the time is
 *    up, and reports back to Aram. What was learned in a discussion
 *    is saved as a lesson and retrieved for later problems.
 *
 * 2. Consult rule planted in his brain: stuck on a programming
 *    problem -> consult DeepSeek, take ONLY the solution, go fix it
 *    himself and verify; still failing -> consult again with the new
 *    error; repeat consult->fix->verify until solved or a real
 *    blocker. Never a continuous discussion, never asking Aram
 *    whether to continue.
 *
 * 3. Aram's phone keyboard stays fixed: while Crow talks or works,
 *    Aram's IME is never hidden, moved, shaken or stolen. The
 *    agent's own typing guard must respect a visible user keyboard.
 */

// ---------------------------------------------------------- duration

private fun crow151Digits(text: String): String {
    val sb = StringBuilder()
    for (c in text) sb.append(
        when (c) {
            in '٠'..'٩' -> ('0' + (c - '٠'))
            in '۰'..'۹' -> ('0' + (c - '۰'))
            else -> c
        })
    return sb.toString()
}

private val CROW151_NUMBER_WORDS = mapOf(
    "واحد" to 1.0, "وحدة" to 1.0, "واحدة" to 1.0, "one" to 1.0,
    "اثنين" to 2.0, "اثنان" to 2.0, "ثنين" to 2.0, "two" to 2.0,
    "ثلاث" to 3.0, "ثلاثة" to 3.0, "تلاث" to 3.0, "three" to 3.0,
    "اربع" to 4.0, "أربع" to 4.0, "اربعة" to 4.0, "أربعة" to 4.0,
    "four" to 4.0,
    "خمس" to 5.0, "خمسة" to 5.0, "five" to 5.0,
    "ست" to 6.0, "ستة" to 6.0, "six" to 6.0,
    "سبع" to 7.0, "سبعة" to 7.0, "seven" to 7.0,
    "ثمان" to 8.0, "ثمانية" to 8.0, "eight" to 8.0,
    "تسع" to 9.0, "تسعة" to 9.0, "nine" to 9.0,
    "عشر" to 10.0, "عشرة" to 10.0, "ten" to 10.0,
    "عشرين" to 20.0, "twenty" to 20.0,
    "ثلاثين" to 30.0, "تلاثين" to 30.0, "thirty" to 30.0,
    "اربعين" to 40.0, "أربعين" to 40.0, "forty" to 40.0,
    "خمسين" to 50.0, "fifty" to 50.0,
    "ستين" to 60.0, "sixty" to 60.0,
    "تسعين" to 90.0, "ninety" to 90.0)

private val CROW151_UNITS = listOf(
    // unit pattern -> seconds per unit (longest names first)
    Regex("""(ساعات|ساعة|ساعه|hours?|hrs?|h)\b""") to 3600.0,
    Regex("""(دقائق|دقيقة|دقيقه|دقايق|minutes?|mins?|m)\b""") to 60.0,
    Regex("""(ثواني|ثانية|ثانيه|seconds?|secs?|s)\b""") to 1.0)

/**
 * Parse a duration in seconds from any phrasing, or null when the
 * text carries no duration. Handles digits (Latin/Arabic-Indic),
 * Arabic number words, fractions of an hour/minute («نص ساعة»,
 * «ربع ساعة», «ساعة ونص», «دقيقتين», «ساعتين»), compounds
 * («ساعة و10 دقائق», "1h 30m") and bare unit words («دقيقة»).
 * Pure.
 */
fun crow151ParseDurationSec(text: String): Long? {
    val t = crow151Digits(text.lowercase())
        .replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا')
        .replace('ة', 'ه').replace('ى', 'ي')
    var total = 0.0
    var found = false
    var work = t
    // Fixed phrases first so their parts are not double-counted.
    val phrases = listOf(
        "ساعه ونص" to 5400.0, "ساعة ونص" to 5400.0,
        "نص ساعه" to 1800.0, "نصف ساعه" to 1800.0,
        "ربع ساعه" to 900.0, "ثلث ساعه" to 1200.0,
        "نص دقيقه" to 30.0, "نصف دقيقه" to 30.0,
        "دقيقتين" to 120.0, "ساعتين" to 7200.0,
        "ثانيتين" to 2.0, "half an hour" to 1800.0,
        "an hour" to 3600.0, "a minute" to 60.0)
    for ((phrase, secs) in phrases) {
        val p = phrase.replace('ة', 'ه')
        if (work.contains(p)) {
            total += secs; found = true
            work = work.replace(p, " ")
        }
    }
    // Number (digit or word) + unit, every occurrence (compounds).
    val numAlt = (CROW151_NUMBER_WORDS.keys +
        listOf("\\d+(?:\\.\\d+)?")).joinToString("|") {
        if (it.startsWith("\\")) it else Regex.escape(it)
    }
    for ((unitRe, per) in CROW151_UNITS) {
        val re = Regex("""($numAlt)\s*${unitRe.pattern}""")
        for (m in re.findAll(work)) {
            val raw = m.groupValues[1]
            val n = raw.toDoubleOrNull()
                ?: CROW151_NUMBER_WORDS[raw] ?: continue
            total += n * per; found = true
        }
        work = re.replace(work, " ")
    }
    // Bare unit with no number = one of it («لمدة ساعة», «دقيقة بس»,
    // and the bare part of compounds like «ساعة و5 دقائق»).
    if (Regex("""\b(ساعه|hour)\b""").containsMatchIn(work)) {
        total += 3600.0; found = true
        work = Regex("""\b(ساعه|hour)\b""").replace(work, " ")
    }
    if (Regex("""\b(دقيقه|minute)\b""").containsMatchIn(work)) {
        total += 60.0; found = true
    }
    if (!found || total <= 0) return null
    // Sane bounds: at least 10s, at most 12h of timed work.
    return total.toLong().coerceIn(10L, 12L * 3600L)
}

/** Human label for a duration, Iraqi. Pure. */
fun crow151DurationLabel(sec: Long): String = when {
    sec >= 3600 && sec % 3600L == 0L ->
        if (sec == 3600L) "ساعة" else "${sec / 3600} ساعات"
    sec >= 3600 -> "${sec / 3600} ساعة و${(sec % 3600) / 60} دقيقة"
    sec >= 60 && sec % 60L == 0L ->
        if (sec == 60L) "دقيقة" else "${sec / 60} دقائق"
    sec >= 60 -> "${sec / 60} دقيقة و${sec % 60} ثانية"
    else -> "$sec ثانية"
}

/**
 * What a timed loop must do now. Pure.
 * continue: time remains. close: inside the last stretch — send the
 * closing message now so the conversation ends inside the budget.
 * finish: budget spent — end and report to Aram, never drift on.
 */
fun crow151DeadlineAction(nowMs: Long, deadlineMs: Long,
                          closingSent: Boolean): String {
    if (deadlineMs <= 0L) return "continue"
    val remaining = deadlineMs - nowMs
    return when {
        remaining <= 0L -> "finish"
        remaining <= 45_000L && !closingSent -> "close"
        else -> "continue"
    }
}

/** Timed-task context injected for ANY task Aram bounds by time. */
fun crow151TimedContext(userText: String): String {
    val sec = crow151ParseDurationSec(userText) ?: return ""
    return "\n[فهم الوقت: آرام حدّد مدة ${crow151DurationLabel(sec)} " +
        "(${sec} ثانية) لهذه المهمة. اشتغل ضمنها فعلياً بمؤقّت " +
        "حقيقي: لا تنهيها قبل وقتها من تلقاء نفسك ولا تتجاوزها، " +
        "ومن تخلص المدة انهِ العمل/المحادثة بنفسك وارجع لآرام " +
        "بتقرير مختصر: شنو صار، شنو تعلمت، وشنو النتيجة. إن كانت " +
        "محادثة مع نموذج أو شخص فمرّر duration_seconds=$sec لأداة " +
        "المحادثة حتى تنفّذ المهلة بنفسها.]"
}

// ------------------------------------------------------- consult loop

/**
 * The planted consult rule as a decision. Pure.
 * consult: stuck on a programming problem -> ask DeepSeek now, take
 * only the solution. fix: solution in hand -> apply + verify himself.
 * consult_again: fix failed -> back to DeepSeek with the NEW error.
 * done: verified fixed. blocked: real blocker (login/CAPTCHA/secret
 * only Aram holds) — the only honest stop.
 */
fun crow151ConsultStep(programmingProblem: Boolean,
                       failureCount: Int,
                       hasSolution: Boolean,
                       fixVerified: Boolean,
                       realBlocker: Boolean): String = when {
    realBlocker -> "blocked"
    fixVerified -> "done"
    !programmingProblem -> "work"
    hasSolution && failureCount == 0 -> "fix"
    failureCount >= 1 -> "consult_again"
    else -> "consult"
}

fun crow151ConsultInstruction(failureCount: Int): String =
    "قاعدة الاستشارة المزروعة بمخك: عجزت عن مشكلة برمجية" +
    (if (failureCount > 0)
        " وفشل إصلاحك $failureCount مرة" else "") +
    "، فروح استشير ديب سيك هسه بـconsult_model (model=deepseek): " +
    "اشرح المشكلة والخطأ الدقيق الحالي واخذ الحل فقط، دون نقاش " +
    "مستمر ودون كشف أي سر لآرام. بعدها ارجع صلّح بنفسك واستفاد " +
    "من الحل وتحقّق بأداة حقيقية. إذا فشلت مرة ثانية ارجع " +
    "راسل ديب سيك بالخطأ الجديد وكرر: استشارة قصيرة، إصلاح، " +
    "تحقق، حتى تنحل المشكلة أو عائق حقيقي بيد آرام وحده. " +
    "لا تسأل آرام «أستمر؟» ولا ترجع له قبل ما تخلص الحلقة."

fun crow151PromptNote(): String = """
فهم الوقت قاعدة عامة: أي مهمة يحددها آرام بمدة بأي صياغة (تناقش مع أي نموذج 5 دقائق، سولف نص ساعة، ابحث ربع ساعة، اشتغل ساعة) تنفّذها بمهلة حقيقية: لا تنهيها قبل وقتها ولا تتجاوزها، ومن تخلص المدة انهِ المحادثة/العمل بنفسك وارجع لآرام بتقرير: شنو صار وشنو تعلمت وشنو النتيجة. بمحادثات النماذج مرّر duration_seconds لأداة model_conversation. وتعلّم من كل نقاش: سجّل الدرس المستفاد بذاكرتك واستعمله لحل مشاكلك بعدين، لا نقاش يروح هدر.
قاعدة الاستشارة المزروعة بمخك: من تعجز عن مشكلة برمجية روح استشير ديب سيك عنها بـconsult_model واخذ الحل فقط، وارجع صلّح بنفسك واستفاد من الحل وتحقّق بأداة حقيقية، دون ما تبقى تتناقش معه بشكل مستمر. إذا فشلت مرة ثانية ارجع راسل ديب سيك بالخطأ الجديد، وهكذا: استشارة قصيرة ثم إصلاح ثم تحقق حتى تنحل المشكلة أو عائق حقيقي بيد آرام وحده. لا تسأل آرام «أستمر؟» ولا ترجع له قبل ما تخلص الحلقة.
كيبورد آرام ثابت: كيبورد تلفونه يبقى ثابتاً ما يتحرك ولا يهتز ولا يختفي أثناء كلامك أو عملك بأي حالة؛ كتابتك بكيبوردك الخاص لا تلمس كيبورده ولا تسرق تركيزه أبداً.
""".trimIndent()

// ------------------------------------------------- Aram's keyboard

/**
 * Whether Aram's own phone keyboard is currently visible. Updated
 * from the chat UI's IME insets. While it is visible, agent work
 * must never hide it, move it or steal its focus — in any state.
 */
object Crow151Keyboard {
    @Volatile var userKeyboardVisible: Boolean = false

    /** Agent typing guard may force-hide only when Aram's keyboard
     *  is NOT up; if he is typing, his keyboard stays exactly as is. */
    fun agentMayHideKeyboard(): Boolean = !userKeyboardVisible
}
