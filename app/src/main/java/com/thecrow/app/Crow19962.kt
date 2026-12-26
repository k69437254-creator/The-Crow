package com.thecrow.app

// Crow Agent 1.99.62 — آرام live batch (16 items). Root
// fixes, not patches:
// 1/2/5/11 Inside a connector session a messaging order
//   («قم بمراسلة هذا الشخص @ro_gy» inside Telegram) is
//   in-session work: the outside gate is explicit-deny
//   only, social_conversation is allowed inside social
//   connectors, and the loop introduces Crow and keeps
//   discussing whenever the other person replies.
// 3/12/13 An app-build order auto-connects the GitHub
//   connector after the plan is posted, says so in a
//   message, and shows Using GitHub while building.
// 4/14 Using badges derive from the tool actually
//   running now — never a sticky Linux/Computer flag;
//   web search shows Using Computer.
// 6/7/10/15 A connector runs in its own titled
//   environment: window title and content are bound to
//   that connector's real host, other-site content is
//   never shown under its name, desktop shows connector
//   apps only when actually linked, and logos use
//   distinct official domains (never one Google icon).
// 8/9 Connectors is the 4th settings section; the hero
//   title stays English, its description is Arabic.
// 16 Popup window controls appear only on tap, fade
//   after 5 seconds.

const val CROW19962_BATCH = true
const val CROW19962_CONTROLS_MS = 5000L

/** Messaging-a-person intent in any wording, with or
 *  without naming the platform (inside a session the
 *  platform is the active connector). Pure. */
fun crow19962MessagingIntent(text: String): Boolean {
    val t = crow162Normalize(text)
    if (t.isBlank()) return false
    val verbs = listOf("مراسلة", "مراسله", "راسل", "راسله",
        "راسلها", "كلمه", "كلمها", "حادث", "دردش", "سولف",
        "تواصل", "ابعت", "ارسل رسالة", "ارسل رساله",
        "ابعث رسالة", "ناقش", "حاور", "تحدث مع", "تكلم مع",
        "message", "chat with", "talk to")
    if (verbs.any { crow162Normalize(it) in t }) return true
    // «هذا الشخص @handle» with any send/talk verb nearby.
    return crow19962PersonHandle(text).isNotBlank() &&
        listOf("شخص", "حساب", "person", "user")
            .any { it in t }
}

/** @handle named in the order, or "". Pure. */
fun crow19962PersonHandle(text: String): String =
    Regex("@([A-Za-z0-9_]{3,64})").find(text)
        ?.groupValues?.getOrNull(1).orEmpty()

/** First message introducing Crow to the other person,
 *  in the user's name. Pure. */
fun crow19962IntroMessage(userName: String): String {
    val name = userName.trim()
    return "مرحباً، أنا الغراب، وكيل " +
        (if (name.isBlank()) "آرام أويال" else name) +
        " الذكي. أرسلني لأتحدث معك هنا، وسأبقى أرد عليك " +
        "وأتناقش معك كلما رددت عليّ."
}

/** Using label for the tool actually running NOW.
 *  Build/GitHub work is Using GitHub (never Computer),
 *  real Linux is Using Linux, web search/browsing is
 *  Using Computer, in-connector work is Using <app>.
 *  Pure. */
fun crow19962UsingForTool(tool: String,
                          activeConnectorName: String = "",
                          appBuildActive: Boolean = false):
        String {
    val t = tool.trim().lowercase()
    if (t.isBlank()) return ""
    if (t.startsWith("build_") || t.startsWith("app_") ||
        t.startsWith("github_") || t == "github")
        return "Using GitHub"
    if (appBuildActive && t in setOf("create_file",
            "write_file", "run_code", "run_python"))
        return "Using GitHub"
    if (t.startsWith("linux") || t == "run_code" ||
        t == "run_python" || t == "terminal" ||
        t == "shell")
        return "Using Linux"
    val inConnector = activeConnectorName.isNotBlank() &&
        (t == "connector" || t.startsWith("browser_") ||
            t.startsWith("real_") || t.startsWith("social_") ||
            t == "full_browser" || t == "site_login")
    if (inConnector) return "Using " + activeConnectorName
    if (t.startsWith("browser_") || t.startsWith("real_") ||
        t.startsWith("social_") || t.contains("search") ||
        t.contains("fetch") || t in setOf("full_browser",
            "headless_browser", "deep_research_verified",
            "research", "connector", "site_login",
            "create_file", "write_file", "screenshot"))
        return "Using Computer"
    return if (activeConnectorName.isNotBlank())
        "Using " + activeConnectorName else ""
}

/** Visible Using badges: the current tool's label plus
 *  verified Tor/VPN only, and only while really working.
 *  No sticky Linux/Computer flag can resurrect a badge.
 *  Pure. */
fun crow19962BadgeLabels(currentUsing: String,
                         torActive: Boolean, torStatus: String,
                         vpnCountry: String, vpnStatus: String,
                         working: Boolean,
                         stopped: Boolean): List<String> {
    if (!working || stopped) return emptyList()
    val out = mutableListOf<String>()
    if (currentUsing.isNotBlank()) out += currentUsing
    out += crow140BannerLabels(torActive, torStatus,
        vpnCountry, vpnStatus, linuxActive = false)
    return out.distinct()
}

/** Distinct official logo domain per connector, so no
 *  two apps share one Google icon. Pure. */
fun crow19962LogoDomain(id: String): String = when (id) {
    "browser" -> "chromium.org"
    "gmail" -> "gmail.com"
    "google_calendar" -> "calendar.google.com"
    "google_workspace" -> "drive.google.com"
    "outlook" -> "outlook.com"
    "meta_ads" -> "meta.com"
    "telegram" -> "telegram.org"
    "whatsapp" -> "whatsapp.com"
    "spotify" -> "spotify.com"
    "x" -> "x.com"
    else -> crow19954Connector(id)?.homeUrl
        ?.removePrefix("https://")?.substringBefore("/")
        ?.removePrefix("www.") ?: "example.com"
}

/** Is this desktop web/tool app really a connector app
 *  (GitHub, Gmail, Telegram Web, Spotify…)? Such apps
 *  appear on the desktop ONLY as linked connectors,
 *  once, under their real name. Pure. */
fun crow19962ConnectorLikeLabel(label: String): Boolean {
    val t = crow162Normalize(label).trim()
        .removeSuffix(" web").removeSuffix(" app").trim()
    if (t.isBlank()) return false
    return CROW19954_CONNECTORS.any { c ->
        t == crow162Normalize(c.name) || t == c.id ||
            t == c.id.replace('_', ' ') ||
            crow19957ArabicAlias(c.id).any {
                t == crow162Normalize(it) } }
}

/** Desktop web apps that may show: never connector-like
 *  ones (linked connectors render themselves, unlinked
 *  ones stay hidden). Pure. */
fun crow19962VisibleWebApps(
        webApps: List<Pair<String, String>>):
        List<Pair<String, String>> =
    webApps.filter { !crow19962ConnectorLikeLabel(it.second) }

/** Settings section order: Connectors fourth. Pure. */
fun crow19962SettingsOrder(): List<String> = listOf(
    "Identity", "Crow Mind", "Crow Power", "موصلات التطبيقات",
    "Vision", "GitHub Link", "Consent", "Agent Phone",
    "Crow Mail", "Device Files", "Model Keys",
    "Media Key", "Local Log", "Crow Skills")

/** Popup controls: visible only for 5s after a tap.
 * 1.99.68 root (آرام live: «لا استطيع الضغط على
 * الخيارات»): pressing a control updated tappedAt
 * BEFORE the clock state caught up, so now-tapped was
 * negative, the row left composition mid-press, and
 * the click was cancelled before finger-up — every
 * press hid the very button being pressed. A stale
 * clock (negative age) is a just-tapped control:
 * visible. Only a real age >= 5s hides it. */
fun crow19962ControlsVisible(tappedAtMs: Long,
                             nowMs: Long): Boolean =
    tappedAtMs > 0 &&
        nowMs - tappedAtMs < CROW19962_CONTROLS_MS

private fun crow19962Host(url: String): String =
    url.trim().lowercase().removePrefix("https://")
        .removePrefix("http://").substringBefore("/")
        .substringBefore("?").removePrefix("www.")

/** Does the live page really belong to the target app?
 *  Content of another site is never shown under this
 *  connector's name. Pure. */
fun crow19962HostMatches(url: String,
                         targetUrl: String): Boolean {
    val a = crow19962Host(url)
    val b = crow19962Host(targetUrl)
    if (a.isBlank() || b.isBlank()) return false
    return a == b || a.endsWith(".$b") || b.endsWith(".$a")
}

/** Real window title bound to the app actually open:
 *  a browser window is titled by the connector whose
 *  host is really loaded, never by a stale session
 *  name. Pure. */
fun crow19962WindowTitle(appId: String, url: String): String {
    if (appId.startsWith("connector:"))
        return crow19954Connector(
            appId.removePrefix("connector:"))?.name
            ?: appId.removePrefix("connector:")
    if (appId == "browser")
        return crow19958ConnectorForUrl(url)?.name
            ?: "Web Browser"
    crow19954Connector(appId)?.let { return it.name }
    return appId.removePrefix("tool:").removePrefix("web:")
}

fun crow19962PromptNote(): String =
    "\nقواعد 1.99.62 الملزمة من آرام: داخل جلسة موصّل " +
    "أي طلب يخصه ينفذ داخله فوراً — مراسلة شخص " +
    "بتيليغرام مثلاً تتم بحلقة محادثة مستمرة تعرّف " +
    "فيها عن نفسك وتبقى تتناقش كلما رد الشخص، دون " +
    "رفض بحجة إنهاء الجلسة. افهم الكلام بكل أنواعه " +
    "وصياغاته واشتغل على أي موصّل تتصل به وافهم كل " +
    "أوامره ونفّذها بوضوح واستمر طويلاً دون انقطاع " +
    "حتى يطلب آرام التوقف. طلب بناء تطبيق: بعد خطة " +
    "العمل اتصل تلقائياً بموصّل GitHub وقل صراحة " +
    "برسالة إنك شغّلته، وشارتك أثناء البناء Using " +
    "GitHub لا كمبيوتر، وحين تبحث بالنت Using " +
    "Computer، وUsing Linux فقط حين شاشة لينكس " +
    "الحقيقية ظاهرة فعلاً — الشارات تظهر وتختفي حسب " +
    "استعمالك الفعلي لحظة بلحظة. الموصلات بيئة خاصة " +
    "حقيقية لكل تطبيق باسمه وصورته الحقيقية المميزة، " +
    "لا متصفح ويب ولا أيقونة Google مكررة ولا عنوان " +
    "تطبيق ومحتوى تطبيق آخر، وسطح المكتب يعرض فقط " +
    "التطبيقات الموصلة بالفعل. خيارات نافذة الكمبيوتر " +
    "تظهر بالضغط عليها 5 ثوانٍ ثم تتلاشى."

/** Addition during execution (آرام video): questions and
 *  ordinary talk NEVER open a work plan. «ليش ما تنفذ
 *  الاوامر» and «شنو هي الاوامر الي اگدر اخليك تنفذها من
 *  تدخل الموصلات» are questions to answer, not orders.
 *  Pure. */
fun crow19962IsQuestionTalk(text: String): Boolean {
    val t = crow162Normalize(text).trim()
    if (t.isBlank()) return false
    val starts = listOf("ليش", "شنو", "شلون", "كيف", "هل",
        "متى", "وين", "منو", "كم", "لماذا", "شنهي", "شنهو",
        "why", "what", "how", "when", "where", "who")
    if (starts.any { t == it || t.startsWith(it + " ") })
        return true
    // Complaint/question about execution itself, any wording.
    if (listOf("ما تنفذ", "متنفذ", "لا تنفذ", "مو تنفذ",
            "ليش ما", "شنو الاوامر", "شنو هي الاوامر",
            "الاوامر الي", "الاوامر اللي", "تقدر تنفذ",
            "تگدر تنفذ", "اگدر اخليك", "اقدر اخليك")
        .any { crow162Normalize(it) in t }) return true
    return (text.contains('؟') || text.contains('?')) &&
        !listOf("ابني", "اصنع", "سوي", "انشئ", "راسل",
            "مراسلة", "مراسله", "اخرج", "توقف")
            .any { crow162Normalize(it) in t }
}

/** Deterministic answer for connector-command questions —
 *  talk answered at once, no plan, no model invention. */
fun crow19962ConnectorCommandsAnswer(activeName: String): String {
    val where = if (activeName.isBlank())
        "من تدخل أي موصّل" else "وأنت داخل " + activeName
    return "الأوامر اللي تنفذ $where يا آرام، بأي صياغة " +
        "تكتبها:\n" +
        "• «راسل هذا الشخص @الاسم» — أراسله داخل الموصّل " +
        "نفسه، أعرّف عن نفسي وأبقى أناقشه كلما رد.\n" +
        "• أي طلب يخص الموصّل: افتح محادثة، ابحث، اقرأ، " +
        "انشر، رد، تابع — أنفذه داخله وأبقى بالجلسة " +
        "نشطاً لمدى طويل حتى توقفني.\n" +
        "• «اخرج» أو «اخرج من التطبيق» بأي صياغة — أنهي " +
        "الجلسة فوراً.\n" +
        "• «توقف» — أوقف كل شيء فوراً.\n" +
        "• «ابني تطبيق…» — أتصل بموصّل GitHub تلقائياً " +
        "وأبني داخله.\n" +
        "الأسئلة والكلام العادي أجاوبها كلاماً، ما أفتح " +
        "بها خطة عمل أبداً."
}
