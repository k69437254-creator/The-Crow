package com.thecrow.app

/**
 * 1.49 — Aram live (screenshot 1000258373): he said «توقف», Crow
 * replied «أوقفت كل شيء فعلاً… ما أعيد فتحها إلا إذا أمرتني
 * صراحة من جديد» while the DuckDuckGo window stayed visible,
 * header «الغراب يتأكد…» and the mouse pill «يقرأ» still running.
 * Claimed stop, no actual stop.
 *
 * Roots, same class:
 *  1. send() called CrowPresence.allowAgentShow() for EVERY new
 *     message, so his next ordinary complaint («والله مليت منك»)
 *     silently cleared the window suppression and the new turn's
 *     tools reopened the computer — a resume he never ordered.
 *  2. Cancelling workJob does not stop already-running tool
 *     coroutines / page loads / mouse updates in other scopes;
 *     their late show()/log()/onEvent calls resurrect the window,
 *     the live label and the busy header after the stop claim.
 *  3. The stopped reply was sent without verifying the actual
 *     state (busy / popup / header) first.
 *
 * Fix, general by Aram's principle (examples are acceptance, not
 * boundaries): a stop is a verified state transition. Latching
 * bumps a work epoch; every late callback from the dead epoch is
 * dropped. The window cannot be shown by agent use while the
 * latch holds. Ordinary talk/complaint/questions after a stop
 * never clear the latch and never run computer/tools; only a new
 * explicit order (any phrasing of the class: imperative task,
 * stated desire for a task, execute/continue, named conversation,
 * explicit computer open, attachment task) resumes work. The
 * stopped claim is sent only after busy=false, popup closed and
 * header «متصل» are verified in the real UI state.
 */

/** Work generation: bumped on every stop latch. Callbacks captured
 *  under an older epoch are dead and must not touch UI/state. */
object Crow149Epoch {
    @Volatile var current: Long = 0L
        private set
    fun bump(): Long { current += 1; return current }
    fun isCurrent(epoch: Long): Boolean = epoch == current
}

/** Verified stopped state — the claim is allowed only when true. */
fun crow149StopVerified(busy: Boolean, popupOpen: Boolean,
                        splitOpen: Boolean, header: String,
                        latched: Boolean): Boolean =
    latched && !busy && !popupOpen && !splitOpen &&
        header == "متصل"

/**
 * True only for a NEW EXPLICIT order that may resume work after a
 * stop, in any phrasing of the class. Ordinary talk, complaints,
 * questions and progress questions never resume. Pure.
 */
fun crow149MayResume(text: String, recent: String = "",
                     hasAttachment: Boolean = false): Boolean {
    val t = crow141Normalize(text)
    if (hasAttachment && t.isBlank()) return true
    if (listOf("اشرح لي ليش", "ليش توقفت", "لماذا توقفت",
            "ما اريد شرح", "مو اريد شرح").any {
            t.contains(crow141Normalize(it)) }) return false
    if (t.isBlank()) return false
    if (crow141IsStopRequest(text)) return false
    // 1.99.23: negation/cancel never resumes, never clears
    // the latch — «لا تصنع» contains «صنع» but orders nothing.
    if (crow19923IsNegationOrCancel(text)) return false
    if (crow144ProgressQuestion(text)) return false
    if (crow144ExplicitExecuteOrder(text, recent)) return true
    // 1.99.70 (آرام: يفهم الأوامر كلها وينفذ كلشي):
    // one explicit-order gate for busy/idle/stopped —
    // «طلع لك الحساب ترا اختاره» / «لازم تنتظر» resume
    // and execute, never direct talk.
    if (crow19970IsExplicitOrder(text)) return true
    // 1.96: an app order is a NEW explicit order — a stale stop
    // latch (e.g. «طفيه» meant for the VPN) never swallows it
    // into clarifying questions (آرام's dreams-app screenshot).
    if (crow187IsAppOrder(text, recent)) return true
    if (crow141ExplicitNewConversationOrder(text)) return true
    if (explicitComputerRequest(text)) return true
    // Questions are talk, not orders («ليش توقفت؟» / «شنو هذا؟»).
    val question = listOf("ليش", "لماذا", "هل", "شلون", "كيف",
        "متى", "شنو", "ماذا", "وين", "اين", "منو", "من هو")
        .any { t.startsWith(crow141Normalize(it)) }
    if (question) return false
    // Imperative task verbs, any dialect/language form of the class.
    val imperative = listOf(
        "افتح", "ابحث", "دور", "فتش", "سوي", "سو", "نفذ", "ابني",
        "قم", "اصنع", "صنع", "انشئ",
        "ابن", "اصلح", "صلح", "ارسل", "راسل", "حاور", "ناقش",
        "شغل", "نزل", "حمل", "اكتب", "اقرا", "افحص", "تحقق",
        "تاكد", "جيب", "اعمل", "انشئ", "صمم", "ترجم", "حلل",
        "ارسم", "ولد", "جهز", "رتب", "احسب", "لخص",
        "ادخل", "سجل", "ثبت", "ارفع", "انشر", "كمل", "واصل",
        "استمر", "ابدا", "خلينا", "يلا",
        "open", "search", "build", "fix", "send", "write",
        "read", "check", "make", "create", "design", "download",
        "install", "run", "continue", "start", "go")
    val padded = " $t "
    if (imperative.any { padded.contains(" ${crow141Normalize(it)} ") })
        return true
    // Stated desire for a task («أريد تطبيق…» / «احتاج…» / «سويلي…»).
    val desire = listOf("اريد", "أريد", "احتاج", "ابغى", "بدي",
        "سويلي", "سو لي", "جهزلي", "ابنيلي", "اصنعلي", "اعملي",
        "i want", "i need", "make me", "build me")
    if (desire.any { t.contains(crow141Normalize(it)) }) return true
    return false
}

fun crow149PromptNote(): String = """
قاعدة 1.49 الملزمة:
- «توقف» بأي صياغة إيقاف فعلي متحقق منه: إلغاء كل عمل جارٍ، إغلاق النافذة، ورجوع «متصل» قبل أي ادعاء إيقاف. ممنوع ادعاء الإيقاف والنافذة ظاهرة أو المؤشر شغال.
- بعد الإيقاف لا استئناف ولا فتح كمبيوتر ولا أدوات من كلام عادي أو شكوى أو سؤال؛ الاستئناف فقط بأمر صريح جديد من آرام بأي صياغة، والسوالف العادية تُجاب كلاماً فقط دون لمس الكمبيوتر.
""".trimIndent()

/**
 * 1.49 addition (Aram screenshot 1000258374): «شبيك؟» — a clear
 * ordinary question — showed «الغراب يفكّر…» and delayed, and the
 * stopped reply was repeated three times. General principle:
 * ordinary talk / a clear question gets a DIRECT fast answer with
 * «يكتب» indicator, no tool loop, no heavy context, no thinking
 * theatre. Thinking/executing only for what truly deserves it:
 * imperative tasks, current-info/search needs, links, media,
 * attachments, complex/long analysis. Pure.
 */
fun crow149DirectAnswer(text: String, recent: String = "",
                        hasAttachment: Boolean = false): Boolean {
    if (hasAttachment) return false
    val t = crow141Normalize(text)
    if (t.isBlank() || t.length > 220) return false
    if (crow141IsStopRequest(text)) return false
    if (crow144ProgressQuestion(text)) return false
    if (crow19970IsExplicitOrder(text)) return false
    if (crow149MayResume(text, recent)) return false
    if (extractUrl(text) != null) return false
    // Needs live/current info or real search — not direct.
    val live = listOf("اليوم", "هسه", "الان", "سعر", "نتيجه",
        "مباراه", "طقس", "اخبار", "آخر", "اخر", "حاليا", "مباشر",
        "today", "price", "weather", "news", "latest")
    if (live.any { t.contains(crow141Normalize(it)) }) return false
    // Complex analysis deserves thinking, not a direct reply.
    val complex = listOf("بالتفصيل", "حلل", "قارن", "برمج",
        "كود", "مشكله معقده", "اشرح بعمق", "دراسه", "بحث عميق")
    if (complex.any { t.contains(crow141Normalize(it)) }) return false
    return true
}

/** Same/near-same reply as the last crow message must not repeat. */
fun crow149IsDuplicateReply(reply: String,
                            recentCrow: List<String>): Boolean {
    if (reply.isBlank()) return true
    return recentCrow.takeLast(3).any {
        crow142IsNearDuplicate(reply, it) }
}

/**
 * 1.49 addition (Aram screenshot 1000258375): ordinary talk while
 * Linux kept installing gradle/java in the terminal from a stopped
 * task — header «ينفّذ», badge «يستعمل لينكس». Cancelling the chat
 * job never killed the actual OS processes. Every real process
 * Crow spawns registers here; Aram's stop kills them ALL forcibly,
 * no background work survives, no self-resume.
 */
object Crow149Processes {
    private val procs =
        java.util.Collections.synchronizedSet(mutableSetOf<Process>())
    fun register(p: Process) { procs.add(p) }
    fun unregister(p: Process) { procs.remove(p) }
    fun aliveCount(): Int = procs.count { it.isAlive }
    fun killAll(): Int {
        var killed = 0
        synchronized(procs) {
            procs.forEach {
                if (it.isAlive) {
                    try { it.destroyForcibly(); killed++ }
                    catch (_: Throwable) { }
                }
            }
            procs.clear()
        }
        return killed
    }
}
