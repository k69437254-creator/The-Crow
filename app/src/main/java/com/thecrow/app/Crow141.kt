package com.thecrow.app

import kotlinx.coroutines.CancellationException

/**
 * 1.41 — Aram live (screenshots 1000258320 / 1000258322): he said
 * «توقف» then «لا تراسل احد», Crow claimed «أوقفت المهمة فوراً»
 * and kept typing «بكل سرور،» in DeepSeek's box, polling for the
 * reply, header «يجري محادثة». Roots, all of the same class:
 *  1. «لا تراسل احد» was not a recognised stop phrase, and the
 *     stop check only ran while busy — stopWork() set busy=false
 *     at once, so the next message entered as a NEW agent turn and
 *     deterministic routing (saved session + recent context) put
 *     him straight back into the loop.
 *  2. Cancelling the job saved the session in its LIVE phase and
 *     re-saved the resume checkpoint AFTER stopWork had cleared
 *     it — so proactive review / auto-resume could reopen a
 *     conversation Aram had explicitly stopped.
 *  3. A stopped/done session file still counted as "has session"
 *     forever, hijacking later turns into the loop.
 * Fix: a durable STOP LATCH. Aram's stop (any phrasing of the
 * class) latches in memory AND in prefs, marks the session
 * stopped, clears checkpoint/pending, closes the popup and sets
 * the header «متصل». Every loop, typing path, resume path and
 * proactive path checks the latch; nothing reopens the stopped
 * conversation except a NEW EXPLICIT order from Aram naming a
 * conversation/message target. Ordinary chat is never hijacked,
 * and «لا توقف» (don't stop) is never read as a stop.
 *
 * Item 2 of the same batch: deep intent understanding — Arabic
 * normalisation (diacritics, ة/ه, ي/ى, hamza forms, tatweel,
 * repeated letters), Iraqi phrasing and common misspellings of
 * model/platform names, classified deterministically and injected
 * as context with the conversation/screenshot evidence, so Crow
 * executes what Aram means instead of the literal surface.
 */

// ------------------------------------------------------ normalisation

/** Arabic-aware normalisation for intent matching: hamza/ة/ى forms
 *  unified, diacritics and tatweel stripped, punctuation spaced,
 *  letters repeated 3+ times squashed («توقففف» -> «توقف»). Pure. */
fun crow141Normalize(text: String): String {
    var t = text.lowercase()
    t = t.replace(Regex("[\\u064B-\\u0652\\u0640]"), "")
    t = t.replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا')
        .replace('ة', 'ه').replace('ى', 'ي')
        .replace('ؤ', 'و').replace('ئ', 'ي')
    t = t.replace(Regex("[^\\p{L}\\p{N}]+"), " ")
    t = t.replace(Regex("(.)\\1{2,}"), "$1")
    return t.replace(Regex("\\s+"), " ").trim()
}

private fun crow141Has(t: String, vararg phrases: String): Boolean {
    val padded = " $t "
    return phrases.any { padded.contains(" ${crow141Normalize(it)} ") }
}

private fun crow141Contains(t: String, vararg phrases: String): Boolean =
    phrases.any { t.contains(crow141Normalize(it)) }

// ------------------------------------------------------------- stop

/**
 * True when Aram is ordering a stop NOW, in any phrasing of the
 * class: «توقف»، «لا تراسل احد»، «وقف المحادثة»، «كافي نقاش»،
 * «انهي المحادثة»، «لا ترد عليه»… Never for «لا توقف» (don't
 * stop), questions about a past stop («ليش توقفت؟»), or a
 * deferred stop («توقف بعدها» = stop after this one). Pure.
 */
fun crow141IsStopRequest(text: String): Boolean {
    val t = crow141Normalize(text)
    if (t.isBlank()) return false
    // 1.99.55: a long angry message containing an explicit
    // stop/cancel still stops — length never vetoes it.
    if (t.length > 90) return crow19923IsWorkCancel(text) ||
        listOf("توقف", "اوقف", "وقف كلشي", "stop everything",
            "stop now").any {
            t.contains(crow141Normalize(it)) } &&
        !listOf("لا توقف", "لا تتوقف").any {
            t.contains(crow141Normalize(it)) }
    // 1.44: a progress question («اين وصلت بعملك») is NEVER a
    // stop order — Aram live: it was misread as «أوقف» and
    // everything stopped mid-build.
    if (crow144ProgressQuestion(text)) return false
    // 1.99.23: cancelling the work («انسى امر التطبيق نهائياً» /
    // «انسى التطبيق لا تصنع» / «ألغِ المهمة») IS a stop.
    if (crow19923IsWorkCancel(text)) return true
    // "Don't stop" is the opposite order.
    if (crow141Contains(t, "لا توقف", "لا تتوقف", "لاتوقف",
            "لا توقفها", "لا توقفه", "لا تنهي", "لا تغلق"))
        return false
    // Deferred stop: finish this, then stop — not an instant stop.
    if (crow141Contains(t, "توقف بعدها", "وقف بعدها",
            "توقف بعد ما", "وقف بعد ما", "بعدها توقف"))
        return false
    // "Stop using X and continue the conversation" stops X, not
    // the conversation (existing 1.36 regression case).
    if (crow141Contains(t, "كمل المحادثه", "واصل الحديث",
            "استمر بالمحادثه", "كمل وياه", "واصل وياه",
            "استمر وياه") &&
        !crow141Contains(t, "وقف المحادثه", "اوقف المحادثه",
            "لا تراسل", "لا تكلم")) return false
    // Questions about stopping are talk, not an order.
    val question = crow141Has(t, "ليش", "لماذا", "هل", "شلون",
        "كيف", "متى", "شنو") &&
        !crow141Contains(t, "لا تراسل", "لا تكلم", "لا ترد")
    if (question) return false
    // Negated messaging: «لا تراسل احد» and its whole class.
    if (Regex("لا (تراسل|تكلم|تحاور|تناقش|ترد|تجاوب|تكتب|" +
            "ترسل|تكمل|تواصل|تستمر|تسولف|تدردش|تخابر|تبعث)")
            .containsMatchIn(t)) return true
    if (crow141Contains(t, "انهي المحادثه", "انهاء المحادثه",
            "اغلق المحادثه", "سكر المحادثه", "انهي النقاش",
            "اغلق النقاش", "الغي المهمه", "الغاء المهمه",
            "الغي المحادثه", "وقف المحادثه", "اوقف المحادثه",
            "توقف عن المحادثه", "وقف النقاش", "اوقف النقاش",
            "وقف المراسله", "اوقف المراسله", "وقف المهمه",
            "اوقف المهمه", "وقف كلشي", "اوقف كلشي",
            "وقف كل شيء", "توقف فورا", "اوقف فورا"))
        return true
    if (crow141Has(t, "كافي", "خلاص") &&
        crow141Contains(t, "محادثه", "نقاش", "مراسله", "حوار",
            "توقف", "وقف")) return true
    if (t in setOf("كافي", "خلاص", "بس", "stop", "halt")) return true
    // 1.49: elongated stop cries («كاااافس» / «بسسس» / «خلاصصص»)
    // are stop orders of the same class, any elongation/spelling.
    val squashed = t.replace(Regex("(.)\\1+"), "$1")
    if (squashed in setOf("كافس", "كافي", "خلاص", "بس", "توقف",
            "وقف", "اوقف")) return true
    return crow141Has(t, "توقف", "وقف", "اوقف", "ايقاف", "stop")
}

/**
 * A NEW EXPLICIT order to message/converse again — the only thing
 * that clears the stop latch. A bare go-ahead («جرب هسه») or
 * ordinary talk after a stop is NOT enough: Aram must name a
 * conversation/message act or target. Pure.
 */
fun crow141ExplicitNewConversationOrder(text: String): Boolean {
    if (crow141IsStopRequest(text)) return false
    val t = crow141Normalize(text)
    if (crow141Contains(t, "واصل الحديث", "استمر بالمحادثه",
            "كمل المحادثه", "اكمل المحادثه", "استأنف المحادثه",
            "ستانف المحادثه", "كمل وياه", "استمر وياه",
            "واصل وياه", "كمل النقاش", "استمر بالنقاش"))
        return true
    val verb = crow141Contains(t, "راسل", "حاور", "ناقش",
        "سولف", "دردش", "تكلم", "تحدث", "كلم", "استشر",
        "اسال", "ابعت", "ارسل")
    if (!verb) return false
    val target = crow136ModelUrlFor(text) != null ||
        crow140SocialIntent(text) ||
        crow141Contains(t, "النموذج", "نموذج", "ديب سيك",
            "ديبسيك", "غوين", "كوين", "جيميناي", "جمناي",
            "تشات جي بي تي", "كلود", "تليغرام", "تيليغرام",
            "انستا", "فيس", "واتساب", "شخص", "فلان")
    return target
}

// -------------------------------------------------------- stop latch

object Crow141Stop {
    @Volatile var latchedAt: Long = 0L
    @Volatile var reason: String = ""
}

fun crow141StopLatched(store: CrowStore): Boolean =
    Crow141Stop.latchedAt > 0 || store.stopLatchAt > 0

/**
 * Latch the stop durably and tear down everything that could
 * reopen the stopped work: session marked stopped (transcript
 * kept), checkpoint/pending cleared, popup closed, header idle.
 * Called BEFORE cancelling the job, so a late session save from
 * the dying loop can never resurrect a resume checkpoint.
 */
fun crow141LatchStop(store: CrowStore, reason: String) {
    // 1.49: kill the work generation first — every late callback
    // from the dying epoch (tool coroutines, page loads, mouse,
    // onEvent) is dropped and cannot resurrect window/header.
    Crow149Epoch.bump()
    // 1.49: kill every real background process (Linux/proot,
    // terminal, tunnel) — no gradle/java install survives a stop.
    Crow149Processes.killAll()
    try { CrowTunnel.stop() } catch (_: Throwable) { }
    Crow141Stop.latchedAt = System.currentTimeMillis()
    Crow141Stop.reason = reason
    store.stopLatchAt = Crow141Stop.latchedAt
    store.stopLatchReason = reason
    store.pendingTask = ""
    store.clearCheckpoint()
    // 1.99.23: stop CANCELS the pinned plan and the open task
    // outright — a later mention can never reopen them; only
    // a new explicit positive order starts new work.
    store.plan196 = null
    store.lockedRepo194 = ""
    store.clearOpenTask()
    crow136MarkStopped(store, reason)
    Crow135Pending.clear()
    CrowPresence.close()
    CrowTaskState.idle()
    LiveWork.log("أوقف آرام كل شيء — قفل إيقاف دائم",
        "لا محادثة ولا كتابة ولا فحص ولا استئناف ولا مبادرة عن " +
        "المهمة الموقوفة إلا بأمر صريح جديد منه", "done")
}

/** Only Aram's new explicit conversation order clears the latch. */
fun crow141ClearStopLatch(store: CrowStore) {
    Crow141Stop.latchedAt = 0L
    Crow141Stop.reason = ""
    store.stopLatchAt = 0L
    store.stopLatchReason = ""
}

/** Loop/typing guard: a latched stop aborts at the next step. */
fun crow141CheckStop(store: CrowStore) {
    if (crow141StopLatched(store))
        throw CancellationException(
            "أوقف آرام المهمة (قفل إيقاف): " +
            store.stopLatchReason.ifBlank { Crow141Stop.reason })
}

fun crow141StoppedReply(): String =
    "أوقفت كل شيء فعلاً يا آرام: لا محادثة ولا كتابة ولا فحص " +
    "ولا استئناف من تلقاء نفسي. ما أعيد فتحها إلا إذا أمرتني " +
    "صراحة من جديد بمراسلة نموذج أو شخص."

// ------------------------------------------------------------ intent

/**
 * Deep intent classification over normalised text + recent
 * context. Kinds: stop, close_computer, switch_model,
 * message_person, model_conversation, consult, build, fix,
 * search, media, ordinary, task. Ordinary talk stays ordinary —
 * never hijacked into a project or a conversation loop. Pure.
 */
fun crow141Intent(text: String, recent: String = ""): String {
    val t = crow141Normalize(text)
    if (t.isBlank()) return "ordinary"
    if (crow141IsStopRequest(text)) return "stop"
    if (crow141Contains(t, "اغلق الكمبيوتر", "سكر الكمبيوتر",
            "اغلقه", "سده", "اغلق النافذه", "سكر النافذه") &&
        t.length <= 40) return "close_computer"
    val model = crow136ModelUrlFor(text) != null ||
        crow141Contains(t, "ديب سيك", "ديبسيك", "غوين", "كوين",
            "جيميناي", "جمناي", "تشات جي بي تي", "كلود",
            "النموذج الاخر", "نموذج اخر", "نموذج ثاني")
    if (model && crow141Contains(t, "روح", "بدل", "انتقل",
            "غير", "نموذج اخر", "نموذج ثاني", "واحد ثاني",
            "غيره")) return "switch_model"
    if (crow141Contains(t, "استشر", "اساله عن الحل",
            "اسال نموذج", "خذ الحل منه", "ياخذ الحل"))
        return "consult"
    if (crow140SocialIntent(text)) return "message_person"
    if (crow136ConversationIntent(text, false, "", recent) != null ||
        (model && crow141Contains(t, "راسل", "حاور", "ناقش",
            "سولف", "واصل", "استمر", "كمل")))
        return "model_conversation"
    if (crow141Contains(t, "صلح", "اصلح", "عطل", "يفشل",
            "فشل", "خطا", "مشكله", "ما يشتغل", "علق"))
        return "fix"
    if (crow141Contains(t, "ابني", "ابن", "تطبيق", "apk",
            "بناء", "انشر", "ارفع التحديث")) return "build"
    if (crow141Contains(t, "ابحث", "دور", "فتش", "بحث عميق",
            "تحقق", "تاكد")) return "search"
    if (crow141Contains(t, "صوره", "فيديو", "اغنيه", "صوت",
            "شغل", "ارسم")) return "media"
    val greeting = crow141Contains(t, "شلونك", "هلا", "مرحبا",
        "حبيبي", "صباح", "مساء", "مشتاق", "افتقدتني")
    if (greeting && t.length <= 60) return "ordinary"
    if (t.length <= 25 && !crow141Contains(t, "نفذ", "سوي",
            "اعمل", "جيب", "افتح", "اغلق")) return "ordinary"
    return "task"
}

fun crow141IntentLabel(kind: String): String = when (kind) {
    "stop" -> "إيقاف فوري لكل شيء وعدم إعادة الفتح إلا بأمر صريح جديد"
    "close_computer" -> "إغلاق نافذة الكمبيوتر فعلاً والتحقق"
    "switch_model" -> "تبديل لنموذج آخر بمحادثة جديدة ورسالة أولى فعلية"
    "message_person" -> "مراسلة شخص بمنصة تواصل بحلقة مستمرة بموافقة آرام"
    "model_conversation" -> "محادثة مستمرة مع نموذج آخر بحلقة واحدة"
    "consult" -> "استشارة واحدة: الحل الدقيق فقط ثم الإصلاح بنفسه"
    "build" -> "بناء/تطوير حتى يخضرّ البناء"
    "fix" -> "إصلاح جذري مع تحقق، لا ترقيع"
    "search" -> "بحث/تحقق بمصادر حقيقية ودليل"
    "media" -> "وسائط حقيقية مطابقة للطلب"
    "ordinary" -> "سوالف طبيعية قصيرة، لا مشروع ولا حلقة ولا تقرير"
    else -> "تنفيذ قصد آرام كما يقصده من سياقه"
}

/**
 * Intent context injected before every decision: classification,
 * recent-context reading, screenshot-as-evidence, typo/incomplete
 * sentence handling, no-hijack and no-claim-without-evidence.
 */
fun crow141IntentContext(userText: String, recent: String,
                         hasAttachment: Boolean = false): String {
    val kind = crow141Intent(userText, recent)
    return "\n[نية آرام العميقة 1.41: ${crow141IntentLabel(kind)}. " +
        "افهم قصده من سياق محادثتكما الأخيرة" +
        (if (hasAttachment)
            " ومن لقطته/مرفقه كدليل على المشكلة لا كحد حرفي للطلب"
        else "") +
        "، حتى لو اختصر أو أخطأ إملائياً أو ترك الجملة ناقصة أو " +
        "كتب اسماً بالعربي (ديب سيك/غوين/تيليغرام). مثاله الواحد " +
        "قاعدة على صنفه كله. نفّذ أفضل تفسير آمن بأدواتك وتحقق " +
        "من النتيجة مقابل قصده قبل الرد؛ لا تختطف السوالف " +
        "العادية لمشروع أو محادثة، ولا تدّعِ تنفيذاً بلا نتيجة " +
        "أداة، ولا تسأل إلا عند استحالة حقيقية أو خطر أو معلومة " +
        "لا تُعرف إلا منه. «توقف/لا تراسل احد» إيقاف نهائي: لا " +
        "تعيد فتح أي محادثة بعدها إلا بأمر صريح جديد منه.]"
}

fun crow141PromptNote(): String = """
قاعدة 1.41 الملزمة:
- «توقف» وأي صيغة من صنفها («لا تراسل احد/لا ترد عليه/وقف المحادثة/كافي نقاش/انهي المحادثة») إيقاف نهائي فوري: ألغي الحلقة والكتابة والفحص والاستئناف والمبادرة عن تلك المهمة، سد كمبيوترك، وارجع «متصل». ممنوع إعادة فتح المحادثة أو الكتابة بخانتها أو انتظار ردها من تلقاء نفسك أو من سياق قديم؛ لا تفتح إلا بأمر صريح جديد من آرام يسمّي مراسلة نموذج أو شخص. ادعاء الإيقاف دون إيقاف فعلي كذب ممنوع.
- افهم طلبات آرام كلها كما يقصدها: سياق المحادثة واللقطات والأخطاء الإملائية والجمل الناقصة والأسماء بالعربي واللهجة العراقية، ومثاله الواحد قاعدة على صنفه. نفّذ أفضل تفسير آمن وتحقق بدليل أداة قبل أي ادعاء، ولا تختطف السوالف العادية لمشروع، ولا تسأل إلا عند استحالة حقيقية.
""".trimIndent()
