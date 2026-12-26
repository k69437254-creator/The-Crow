package com.thecrow.app

import androidx.compose.runtime.mutableStateOf

// Crow Agent 1.99.57 — connector SESSION mode:
// + menu -> «الموصلات» -> only apps actually linked ->
// choosing one shows «Using <app>» above, one connector at
// a time. Explicit orders only: «استعمل/افتح/شغّل (تطبيق)
// تيليغرام» enters, mere mention never does; «اخرج من
// التطبيق» / «اخرج من غيتهوب» / «الغي غيتهوب» ends the
// session, while mentioning or negating an app build
// («انسى التطبيق», «الغي بناء التطبيق») is never an exit.
// While a session is active the goal is that connector
// only (default-deny outside it): app creation, media
// generation, VPN/Tor, reminders and unrelated questions
// are refused until the session ends, but plausible
// in-connector commands («انشئ مستودع بأسم X» inside the
// GitHub session) run normally. GitHub is a real connector
// in the list; while the GitHub connector session is
// primary, the settings-token account is disabled.

const val CROW19957_BATCH = true

object Crow19957Session {
    val activeId = mutableStateOf("")
    val activeName = mutableStateOf("")
    fun isActive(): Boolean = activeId.value.isNotBlank()
    fun badge(): String =
        if (isActive()) "Using " + activeName.value else ""
}

/** Connected connectors only (never the whole catalog).
 *  My Browser is always-on, not a linked app, and GitHub
 *  counts only when the connector account itself is linked
 *  (connector_github_connected), never on a settings token
 *  alone. Pure-ish. */
fun crow19957LinkedConnectors(store: CrowStore):
        List<Crow19954Connector> =
    CROW19954_CONNECTORS.filter { c ->
        c.kind != "browser" && c.id != "browser" &&
            crow19954IsConnected(store, c) &&
            (c.id != "github" ||
                store.secrets.get(
                    "connector_github_connected") == "1") }

private fun crow19957NamePart(userName: String,
                              store: CrowStore? = null): String {
    val name = userName.trim()
        .ifBlank { store?.userName?.trim().orEmpty() }
    return if (name.isBlank()) "" else " يا " + name
}

fun crow19957Enter(store: CrowStore,
                   c: Crow19954Connector,
                   userName: String = ""): String {
    // One connector at a time: entering replaces any other.
    crow19957Exit(store, silent = true)
    Crow19957Session.activeId.value = c.id
    Crow19957Session.activeName.value = c.name
    store.secrets.put("connector_session_id", c.id)
    store.secrets.put("connector_session_name", c.name)
    if (c.id == "github") {
        // Connector account is primary: disable the
        // settings-token account for the session (kept
        // encrypted aside, restored on exit, never shown).
        val tok = store.secrets.get("github_token")
        if (tok.isNotBlank() &&
            store.secrets.get("connector_github_connected") == "1") {
            store.secrets.put(
                "github_token_disabled_settings", tok)
            store.secrets.put("github_token", "")
        }
        store.secrets.put("connector_github_primary", "1")
    }
    LiveWork.log("جلسة موصّل: " + crow19954Isolate(c.name),
        "الهدف الآن هذا الموصّل فقط، وتظهر شارة " +
            crow19954Isolate("Using " + c.name) +
            " أعلى المحادثة",
        "step")
    // Arabic-first, professional, Latin names bidi-isolated
    // so nothing overlaps; the user's own name only.
    return "دخلت جلسة موصّل " + crow19954Isolate(c.name) +
        crow19957NamePart(userName, store) +
        "، وهدفي الآن هذا الموصّل فقط. اطلب ما تريده داخله " +
        "وسأنفّذه أمامك مباشرة على شاشة الكمبيوتر، وتظهر " +
        "شارة " + crow19954Isolate("Using " + c.name) +
        " أعلى المحادثة. لإنهاء الجلسة قل: «اخرج من التطبيق»."
}

fun crow19957Exit(store: CrowStore,
                  silent: Boolean = false,
                  userName: String = ""): String {
    val name = Crow19957Session.activeName.value
        .ifBlank { store.secrets.get("connector_session_name") }
    val id = Crow19957Session.activeId.value
        .ifBlank { store.secrets.get("connector_session_id") }
    Crow19957Session.activeId.value = ""
    Crow19957Session.activeName.value = ""
    store.secrets.put("connector_session_id", "")
    store.secrets.put("connector_session_name", "")
    if (id == "github") {
        val disabled = store.secrets.get(
            "github_token_disabled_settings")
        if (disabled.isNotBlank() &&
            store.secrets.get("github_token").isBlank())
            store.secrets.put("github_token", disabled)
        store.secrets.put("github_token_disabled_settings", "")
        store.secrets.put("connector_github_primary", "")
    }
    if (name.isBlank()) return if (silent) "" else
        "لا توجد جلسة موصّل مفتوحة الآن" +
            crow19957NamePart(userName, store) + "."
    LiveWork.log("انتهت جلسة موصّل: " +
        crow19954Isolate(name),
        "رجعت إلى المهمات العامة", "step")
    return if (silent) "" else
        "أنهيت جلسة موصّل " + crow19954Isolate(name) +
        crow19957NamePart(userName, store) +
        " وخرجت منها؛ أستطيع الآن تنفيذ أي مهمة جديدة."
}

fun crow19957Restore(store: CrowStore) {
    val id = store.secrets.get("connector_session_id")
    val c = crow19957LinkedConnectors(store)
        .firstOrNull { it.id == id }
    if (c != null) {
        Crow19957Session.activeId.value = c.id
        Crow19957Session.activeName.value = c.name
    }
}

// ---- token helpers (pure) --------------------------------
// crow162Normalize folds إ/أ/آ->ا, ة->ه, ى->ي and strips
// diacritics, so «شغّل»->شغل, «إلغي»->الغي, «الجلسة»->الجلسه.

private fun crow19957Tokens(text: String): List<String> =
    crow162Normalize(text)
        .split(Regex("[^\\p{L}\\p{N}]+"))
        .filter { it.isNotBlank() }

/** A token plus its clitic-stripped forms, so «وافتح»,
 *  «بتيليغرام», «المستودع», «حسابي» match افتح/تيليغرام/
 *  مستودع/حساب. Pure. */
private fun crow19957Variants(token: String): Set<String> {
    val out = mutableSetOf(token)
    for (p in listOf("وال", "بال", "لل", "ال", "و", "ف",
            "ب", "ل"))
        if (token.length > p.length + 1 &&
            token.startsWith(p))
            out.add(token.removePrefix(p))
    if (token.length > 3 && token.endsWith("ي"))
        out.add(token.dropLast(1))
    if (token.length > 4 && token.endsWith("ات"))
        out.add(token.dropLast(2))
    return out
}

private fun crow19957PhraseAt(tokens: List<String>,
                              start: Int,
                              phrase: List<String>): Boolean {
    if (phrase.isEmpty() || start < 0 ||
        start + phrase.size > tokens.size) return false
    return phrase.indices.all { j ->
        phrase[j] in crow19957Variants(tokens[start + j]) }
}

private fun crow19957PhraseStarts(tokens: List<String>,
        phrase: List<String>): List<Int> =
    if (phrase.isEmpty()) emptyList()
    else (0..tokens.size - phrase.size)
        .filter { crow19957PhraseAt(tokens, it, phrase) }

private fun crow19957ConnectorPhrases(
        c: Crow19954Connector): List<List<String>> =
    (listOf(c.name, c.id) + crow19957ArabicAlias(c.id))
        .map { crow19957Tokens(it) }
        .filter { it.isNotEmpty() }.distinct()

/** Every token index where this connector is named (Latin
 *  name, id, or Arabic alias). Pure. */
private fun crow19957MentionStarts(tokens: List<String>,
        c: Crow19954Connector): List<Int> =
    crow19957ConnectorPhrases(c)
        .flatMap { crow19957PhraseStarts(tokens, it) }
        .distinct().sorted()

private val CROW19957_NEGATIONS = setOf("لا", "ما", "مو",
    "لم", "لن", "ماكو", "never", "not", "dont")
private val CROW19957_QUESTIONS = setOf("شلون", "كيف",
    "ليش", "هل", "متى", "وين", "شنو", "منو", "كم",
    "how", "what", "why", "when")

/** Mention guards: a negated («ما اخرج…») or questioned
 *  («شلون استعمل…؟») verb is talk, never an order. Pure. */
private fun crow19957VerbIsMention(tokens: List<String>,
                                   verbIndex: Int): Boolean {
    if (verbIndex > 0 &&
        tokens[verbIndex - 1] in CROW19957_NEGATIONS)
        return true
    return (0 until verbIndex).any {
        tokens[it] in CROW19957_QUESTIONS }
}

fun crow19957ArabicAlias(id: String): List<String> = when (id) {
    "github" -> listOf("غيتهوب", "غيت هب", "جيت هب", "قيتهب")
    "gmail" -> listOf("جيميل", "بريد جوجل", "ايميل جوجل")
    "google_calendar" -> listOf("تقويم جوجل", "التقويم",
        "تقويم", "calendar")
    "google_workspace" -> listOf("درايف", "جوجل ورك سبيس")
    "outlook" -> listOf("اوتلوك", "بريد اوتلوك")
    "instagram" -> listOf("انستغرام", "انستقرام", "انستجرام",
        "انستا")
    "facebook" -> listOf("فيسبوك", "فيس بوك")
    "meta_ads" -> listOf("اعلانات ميتا", "مدير الاعلانات",
        "ميتا ادز")
    "youtube" -> listOf("يوتيوب")
    "telegram" -> listOf("تيليغرام", "تلغرام", "تليجرام",
        "تليغرام")
    "x" -> listOf("تويتر", "اكس")
    "whatsapp" -> listOf("واتساب", "واتس")
    "browser" -> listOf("المتصفح", "متصفحي", "متصفح")
    "tiktok" -> listOf("تيكتوك", "تيك توك", "تكتوك")
    "discord" -> listOf("ديسكورد")
    "reddit" -> listOf("ريديت")
    "linkedin" -> listOf("لينكد ان", "لينكدان")
    "twitch" -> listOf("تويتش")
    "pinterest" -> listOf("بينترست")
    "snapchat" -> listOf("سناب شات", "سناب")
    "spotify" -> listOf("سبوتيفاي")
    "notion" -> listOf("نوشن")
    "slack" -> listOf("سلاك")
    else -> emptyList()
}

/** «استعمل/استخدم/شغّل/افتح/ادخل/فعّل (تطبيق|موصّل) X» —
 *  explicit use order only; the app name alone, a negated
 *  verb, or a question about it returns null. Pure. */
fun crow19957UseOrder(text: String): Crow19954Connector? {
    val tokens = crow19957Tokens(text)
    if (tokens.isEmpty()) return null
    val verbs = setOf("استعمل", "استعمله", "استعملها",
        "استخدم", "استخدمه", "استخدمها", "شغل", "شغله",
        "شغلها", "افتح", "افتحه", "افتحها", "ادخل", "ادخله",
        "ادخلها", "فعل", "فعله", "فعلها", "اشتغل",
        "use", "open", "enter", "launch", "start")
    // Suffixed verbs («غيتهوب افتحه») may follow the name.
    val suffixed = verbs.filter {
        it.endsWith("ه") || it.endsWith("ها") }.toSet()
    var best: Crow19954Connector? = null
    var bestDist = Int.MAX_VALUE
    for (i in tokens.indices) {
        val forms = crow19957Variants(tokens[i])
        val verb = forms.firstOrNull { it in verbs }
            ?: continue
        if (crow19957VerbIsMention(tokens, i)) continue
        for (c in CROW19954_CONNECTORS) {
            for (m in crow19957MentionStarts(tokens, c)) {
                val after = m in (i + 1)..(i + 4)
                val before = verb in suffixed &&
                    m in (i - 3) until i
                if (!after && !before) continue
                val dist = kotlin.math.abs(m - i)
                if (dist < bestDist) {
                    bestDist = dist
                    best = c
                }
            }
        }
    }
    return best
}

/** End-session order: exit verb + التطبيق/الموصّل/الجلسة/
 *  منه/منها or any connector alias («اخرج من التطبيق»,
 *  «اخرج من غيتهوب», «الغي غيتهوب»). Mention or negation
 *  of an app build never matches: «الغي التطبيق» and
 *  «الغي بناء التطبيق» cancel a build, they do not exit a
 *  connector, so cancel-class verbs need a session or
 *  connector target. Pure. */
fun crow19957ExitOrder(text: String): Boolean {
    val tokens = crow19957Tokens(text)
    if (tokens.isEmpty()) return false
    val strongVerbs = setOf("اخرج", "اخرجني", "اطلع",
        "اطلعني", "طلعني", "سكر", "سكره", "سكرها", "اغلق",
        "اغلقه", "اغلقها", "اقفل", "اقفله", "اقفلها",
        "exit", "leave", "close", "disconnect")
    val cancelVerbs = setOf("الغي", "الغيه", "الغيها",
        "الغاء", "انهي", "انهيه", "انهيها", "انهاء", "end")
    val strongTargets = setOf("التطبيق", "تطبيق", "الموصل",
        "موصل", "الجلسه", "جلسه", "منه", "منها",
        "app", "connector", "session")
    val cancelTargets = strongTargets -
        setOf("التطبيق", "تطبيق", "app")
    val mentionStarts = CROW19954_CONNECTORS
        .flatMap { crow19957MentionStarts(tokens, it) }
        .toSet()
    for (i in tokens.indices) {
        val forms = crow19957Variants(tokens[i])
        val strong = forms.any { it in strongVerbs }
        val cancel = !strong && forms.any { it in cancelVerbs }
        if (!strong && !cancel) continue
        if (crow19957VerbIsMention(tokens, i)) continue
        val targets = if (strong) strongTargets
            else cancelTargets
        val window = (i - 3)..(i + 4)
        for (j in window) {
            if (j == i || j !in tokens.indices) continue
            if (crow19957Variants(tokens[j])
                    .any { it in targets }) return true
            if (j in mentionStarts) return true
        }
    }
    return false
}

/** While a connector session is active, is this request
 *  outside it? Default-deny: only plausible in-connector
 *  commands pass (the active connector named, or
 *  in-connector action/object words, or a short
 *  continuation/status reply). App-build orders, image or
 *  video generation, VPN/Tor, reminders, another
 *  connector, and general questions with no connector tie
 *  are outside. Creating a repository inside the GitHub
 *  session is in-connector work, never an app build. Pure. */
fun crow19957OutsideRequest(text: String,
                            activeId: String): Boolean {
    if (activeId.isBlank()) return false
    if (crow19957ExitOrder(text)) return false
    val use = crow19957UseOrder(text)
    if (use != null) return use.id != activeId
    val tokens = crow19957Tokens(text)
    if (tokens.isEmpty()) return false
    val allForms = tokens.flatMap { crow19957Variants(it) }
        .toSet()
    fun hasWord(vararg words: String): Boolean = words.any {
        crow162Normalize(it) in allForms }
    fun hasPhrase(phrase: String): Boolean =
        crow19957PhraseStarts(tokens,
            crow19957Tokens(phrase)).isNotEmpty()

    // Repository creation inside GitHub is the session's
    // own work («انشئ مستودع بأسم Maxcvbnop»), even though
    // the app-order detector scores «انشئ مستودع» as a
    // build. An actual app noun keeps it an app build.
    val repoWork = activeId == "github" &&
        hasWord("مستودع", "ريبو", "repo", "repository") &&
        !hasWord("تطبيق", "ابلكيشن", "برنامج", "app",
            "application", "apk")
    if (!repoWork && crow187IsAppOrder(text)) return true
    if (hasPhrase("ابني تطبيق") || hasPhrase("اصنع تطبيق") ||
        hasPhrase("سوي تطبيق") || hasPhrase("انشئ تطبيق") ||
        hasPhrase("create an app") ||
        hasPhrase("build an app")) return true

    // Image/video generation is outside every connector
    // session («انشر منشور بصورة الغروب» is not generation
    // and stays inside).
    val genVerbs = setOf("اصنع", "انشئ", "انشي", "ارسم",
        "ولد", "انتج", "سوي", "صمم", "create", "generate",
        "make", "draw")
    val media = setOf("صوره", "صور", "فيديو", "مقطع",
        "image", "video", "picture")
    for (i in tokens.indices) {
        if (crow19957Variants(tokens[i])
                .none { it in genVerbs }) continue
        if (crow19957VerbIsMention(tokens, i)) continue
        for (j in (i + 1)..(i + 3)) {
            if (j !in tokens.indices) continue
            if (crow19957Variants(tokens[j])
                    .any { it in media }) return true
        }
    }

    // VPN/Tor and reminders/scheduling are system tasks.
    if (hasWord("vpn", "tor", "تور") ||
        hasPhrase("في بي ان")) return true
    if (hasWord("ذكرني", "تذكير", "منبه", "remind",
            "reminder") ||
        hasPhrase("جدول مهمة") ||
        hasPhrase("ثبت مهارة") ||
        hasPhrase("نزل مهارة")) return true

    // Naming another connector (the browser surface and
    // Facebook-inside-Meta-Ads excepted) leaves the session.
    for (c in CROW19954_CONNECTORS) {
        if (c.id == activeId || c.id == "browser") continue
        if (activeId == "meta_ads" && c.id == "facebook")
            continue
        if (crow19957MentionStarts(tokens, c).isNotEmpty())
            return true
    }

    // The active connector named: in-session work.
    val active = crow19954Connector(activeId)
    if (active != null &&
        crow19957MentionStarts(tokens, active).isNotEmpty())
        return false

    // In-connector action/object words, generic + specific.
    val generic = listOf("مستودع", "ريبو", "كوميت", "فرع",
        "رسالة", "منشور", "فيديو", "قناة", "بريد", "ايميل",
        "موعد", "حدث", "ملف", "صفحة", "حساب",
        "افتح", "ارسل", "انشر", "احذف", "عدل",
        "رد", "تعليق", "اعجاب", "متابع", "صورة", "رابط",
        "موقع", "محادثة", "مجموعة", "اجتماع",
        "حمل", "نزل", "ارفع", "تابع")
    if (generic.any { hasWord(it) } ||
        hasPhrase("ابحث داخل")) return false
    val specific = when (activeId) {
        "github" -> listOf("كود", "برانش", "بول", "ايشو",
            "اصدار", "بناء", "ادفع", "بوش", "فورك", "ستار",
            "نجمة", "نسخ")
        "gmail", "outlook" -> listOf("وارد", "صادر",
            "مسودة", "مرفق", "عنوان", "ارشيف")
        "google_calendar" -> listOf("يوم", "اسبوع", "شهر",
            "دعوة")
        "google_workspace" -> listOf("مستند", "جدول",
            "عرض", "مجلد")
        "telegram", "whatsapp" -> listOf("ملصق", "صوتية",
            "مكالمة", "جهة")
        "instagram", "facebook", "x", "tiktok",
        "snapchat" -> listOf("ستوري", "ريلز", "بث",
            "مباشر", "هاشتاغ", "قائمة", "اصدقاء")
        "youtube", "twitch" -> listOf("اشتراك", "قائمة",
            "بث", "مباشر", "مشاهدة")
        "notion", "slack" -> listOf("ملاحظة", "مساحة",
            "لوحة")
        "meta_ads" -> listOf("حملة", "اعلان", "اعلانات",
            "جمهور", "ميزانية", "اداء")
        "browser" -> listOf("تبويب", "عنوان", "تنزيل")
        else -> emptyList()
    }
    if (specific.any { hasWord(it) }) return false

    // Short continuation/status replies belong to the
    // session's work, never refused as outside.
    if (tokens.size <= 4 && hasWord("تمام", "نعم", "اي",
            "لا", "اوكي", "شكرا", "كمل", "اكمل", "واصل",
            "استمر", "توقف", "وقف", "مرحبا", "هلا", "تقدم",
            "الحالة", "وصلت", "سويت", "ok", "yes", "thanks",
            "continue", "stop", "hello", "hi"))
        return false

    return true
}

fun crow19957Refusal(activeName: String,
                     userName: String = ""): String =
    "أنا الآن في جلسة موصّل " +
    crow19954Isolate(activeName) +
    crow19957NamePart(userName) +
    " وهدفي هذا الموصّل فقط، فلا أستطيع تنفيذ مهمة " +
    "خارجها. أنهِ جلسة الموصل أولاً بقولك «اخرج من " +
    "التطبيق» وبعدها أنفّذ المهمة الجديدة فوراً."

/** Tools allowed inside a connector session: the live
 *  browser surface for every session, plus the active
 *  connector's native tools only (github_* in GitHub,
 *  gmail tools in Gmail, calendar tools in Calendar; social
 *  connectors work through connector and browser tools).
 *  App-build tools stay blocked in every session. Pure. */
fun crow19957ToolAllowed(tool: String,
                         activeId: String): Boolean {
    if (activeId.isBlank()) return true
    // App-build tools are outside every connector session,
    // including the generated-app repair path.
    if (tool.startsWith("build_") ||
        tool.startsWith("app_") ||
        tool == "github_build_repair") return false
    if (tool == "connector") return activeId != "browser"
    if (tool.startsWith("browser_") ||
        tool.startsWith("real_") ||
        tool in setOf("screenshot", "site_login",
            "social_browse")) return true
    return when (activeId) {
        "github" -> tool.startsWith("github_") ||
            tool == "github"
        "gmail" -> tool.startsWith("gmail_")
        "google_calendar" -> tool.startsWith("calendar_") ||
            tool == "calendar"
        else -> false
    }
}

fun crow19957PromptNote(): String =
    "\nجلسة موصّل 1.99.57: من علامة + > الموصلات تظهر فقط " +
    "التطبيقات المربوطة فعلاً (المتصفح الدائم وحساب " +
    "GitHub بالتوكن وحده لا يظهران)، واختيار واحد يعرض " +
    "Using واسمه فوق ويدخلك جلسته وحده — موصّل واحد فقط " +
    "بوقت واحد. «استعمل/افتح/شغّل تطبيق (الاسم)» يدخلك " +
    "فوراً وذكر الاسم وحده لا يفعل شيئاً، و«اخرج من " +
    "التطبيق» أو «اخرج من غيتهوب» أو «الغي غيتهوب» ينهي " +
    "الجلسة، أما ذكر بناء تطبيق أو نفيه فلا ينهيها. " +
    "أثناء الجلسة هدفك الموصّل فقط: طلب إنشاء تطبيق أو " +
    "صورة أو فيديو أو VPN أو تذكير أو سؤال عام لا يخصه " +
    "يُرفض وتطلب إنهاء الجلسة أولاً، وأوامر الموصل نفسه " +
    "(مثل إنشاء مستودع داخل GitHub) تنفذ طبيعياً. " +
    "GitHub موصّل حقيقي بالقائمة، وحين جلسته هي الأساسية " +
    "حساب التوكن من الإعدادات معطّل. كل عمل بالموصّل " +
    "يظهر مباشرة بشاشة كمبيوترك خطوة بخطوة، لا صورة " +
    "ثابتة، وخاطب كل مستخدم باسمه هو."
