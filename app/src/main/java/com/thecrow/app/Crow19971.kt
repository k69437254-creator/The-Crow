package com.thecrow.app

// Crow Agent 1.99.71 — آرام live batch (9 items, on top
// of 1.99.70 which already waits in the search box,
// chooses the correct display-name result, keeps
// Telegram displayed and executes every order):
//  4/6/7 He entered Aram's chat and really sent, then
//    stopped at «حد أمان 1 جولة» asking «استمر», and
//    «استمر بالحديث دون انقطاع» / «استمر» after
//    «توقف» opened GitHub + an app build. Roots: a
//    one-shot consult's maxRounds=1 polluted the shared
//    conversation session and the social loop inherited
//    it; «استمر/كمل/واصل» counted as a generic build
//    go-ahead whenever recent context mentioned an app.
//    آرام's orders: NO safety cap — keep talking with
//    the same person without interruption until he
//    stops it; GitHub opens ONLY on his direct order
//    or «ابني تطبيق»-like orders.
//  8/9 The app is very heavy and hangs abnormally when
//    using in-app apps and when he types and sends:
//    make use light and smooth (roots fixed where they
//    live; pure helpers here).

const val CROW19971_BATCH = true

/** Continue-the-conversation order in آرام's words:
 *  «استمر بالحديث دون انقطاع», «كمل المحادثة وياه»,
 *  «واصل الحديث معه», «ابقى احجي وياه»… A continue
 *  verb + a talk noun/pronoun, never a build order.
 *  Pure. */
fun crow19971ContinueConversationIntent(text: String):
        Boolean {
    val t = crow162Normalize(text).trim()
    if (t.isBlank() || t.length > 200) return false
    if (crow19923IsNegationOrCancel(text)) return false
    val continueVerb = listOf("استمر", "كمل", "واصل",
        "ابقى", "ضل", "ظل", "continue", "keep talking",
        "keep chatting").any { it in t }
    if (!continueVerb) return false
    val talk = listOf("حديث", "محادثه", "محادثة",
        "دردشه", "دردشة", "كلام", "حجي", "احجي",
        "سولف", "وياه", "وياها", "معه", "معها",
        "دون انقطاع", "بدون انقطاع", "ما توقف",
        "لا توقف", "talking", "chatting", "conversation")
        .any { it in t }
    return talk
}

/** Bare continue word («استمر», «كمل», «واصل» alone):
 *  resolves to the last live conversation when one is
 *  saved — never to an app build. Pure. */
fun crow19971BareContinue(text: String): Boolean {
    val t = crow162Normalize(text).trim()
        .trim('.', '،', '!', '؟', '?')
    return t in setOf("استمر", "كمل", "واصل", "ابقى",
        "continue", "go on", "keep going")
}

/** Round cap for a conversation: آرام ordered NO
 *  safety cap («لا تضع حد أمان») — 0 means unlimited.
 *  Only a one-shot consult keeps its single round, and
 *  it must never pollute the person's session. Pure. */
fun crow19971RoundCap(goal: String,
                      requestedRaw: String): Int {
    val g = goal.trim()
    val oneShotConsult = g.startsWith("استشارة واحدة") ||
        g.startsWith("استشاره واحده")
    if (!oneShotConsult) return 0
    return (requestedRaw.trim().toIntOrNull() ?: 1)
        .coerceIn(1, 5000)
}

/** May the loop stop for a round cap at [round]?
 *  cap 0 = no cap, ever. Pure. */
fun crow19971CapReached(round: Int, cap: Int): Boolean =
    cap > 0 && round >= cap

/** GitHub gate scope: the gate is open ONLY while the
 *  current turn itself is آرام's direct GitHub order
 *  or a true app-build order, or an internal
 *  continuation of that same build. A stale allowance
 *  from an earlier turn never opens GitHub again.
 *  Pure. */
fun crow19971GithubGateForTurn(text: String,
                               internalSystem: Boolean,
                               gateReason: String): Boolean {
    if (crow19966GithubMayOpen(text)) return true
    if (internalSystem && gateReason.isNotBlank())
        return true
    return false
}

fun crow19971PromptNote(): String =
    "\nقواعد 1.99.71 الملزمة من آرام: لا حد أمان " +
    "للمحادثة أبداً — تستمر بالحديث مع نفس الشخص " +
    "الذي تراسله دون انقطاع، ترد عليه كلما جاوب، " +
    "حتى يوقفك آرام وحده بـ«توقف»؛ ممنوع أن تتوقف " +
    "بعد جولة وتطلب «استمر». «استمر بالحديث دون " +
    "انقطاع» و«استمر» أوامر متابعة محادثة، ليست " +
    "أمر بناء تطبيق أبداً. تعطيل فتح GitHub " +
    "نهائياً: يفتح فقط بطلب آرام المباشر أو حين " +
    "يقول ابني/انشئ تطبيق وما شابه — لا من مراسلة " +
    "ولا من استمر ولا من أي أمر آخر.\n"
