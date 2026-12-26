package com.thecrow.app

// Crow Agent 1.99.58 — آرام additions in the same execution:
// the REAL connected account name shows in Settings (the
// connector account, never the token account while a
// connector is linked), the manual-token fallback is
// disabled while a connector account is linked and is the
// real account only when no connector is linked, the real
// browser connector is usable, TikTok and the other famous
// tools are in the catalog, every settings section starts
// CLOSED and opens with a luxurious crow effect, unread
// guardian replies badge his picture in the Crow System
// list, and the settings hero is English with a lock icon.

const val CROW19958_BATCH = true
const val CROW19958_SETTINGS_TITLE = "Crow Settings"
const val CROW19958_SETTINGS_DESC =
    "Identity, mind, connectors and access — encrypted " +
    "on this device. Open any section to manage it."
const val CROW19958_CONNECTORS_TITLE = "Connectors"
const val CROW19958_CONNECTORS_DESC =
    "Your linked apps, ready for Crow to use live inside " +
    "your own saved sessions. Choose one to enter it, or " +
    "link a new app once with your own official sign-in."

/** Chat word «الموصلات» (exact/near, shadda-insensitive via
 *  crow162Normalize) opens the connectors panel. Pure. */
fun crow19958IsConnectorsWord(text: String): Boolean {
    val t = crow162Normalize(text).trim()
        .trim('.', '؟', '?', '!', '،', ' ')
    return t in setOf("الموصلات", "موصلات", "connectors",
        "افتح الموصلات", "اعرض الموصلات", "وريني الموصلات",
        "افتح موصلات", "اعرض موصلات")
}

/** Bare connector name (English id/name or Arabic alias,
 *  nothing else) — used only as the answer to the
 *  connectors panel question. Pure. */
fun crow19958BareConnector(text: String,
        pool: List<Crow19954Connector>):
        Crow19954Connector? {
    val t = crow162Normalize(text).trim()
        .trim('.', '؟', '?', '!', '،', ' ')
    if (t.isBlank() || t.length > 40) return null
    return pool.firstOrNull { c ->
        t == crow162Normalize(c.name) ||
            t == c.id.replace('_', ' ') ||
            t == c.id ||
            crow19957ArabicAlias(c.id).any {
                t == crow162Normalize(it) } }
}

/** «احذف الرسائل المثبتة» / «حذف المثبتة» / «الغيهن كلهن»
 *  (the last only with a pinned plan in context). Pure. */
fun crow19958IsDeletePinned(text: String,
        pinnedContext: Boolean): Boolean {
    val t = crow162Normalize(text).trim()
        .trim('.', '؟', '?', '!', '،', ' ')
    val pinnedWord = "مثبت" in t || "pinned" in t
    val deleteWord = listOf("احذف", "حذف", "الغي", "امسح",
        "شيل", "ازيل", "delete", "remove", "unpin")
        .any { it in t }
    if (pinnedWord && deleteWord) return true
    if (!pinnedContext) return false
    return t in setOf("الغيهن كلهن", "الغيهن", "احذفهن كلهن",
        "احذفهن", "امسحهن كلهن", "شيلهن كلهن", "الغهن كلهن")
}

/** Which connector a settings open-URL belongs to (the
 *  return target for Back from connector linking). Pure. */
fun crow19958ConnectorForUrl(url: String):
        Crow19954Connector? {
    val u = url.trim().lowercase()
    if (u.isBlank()) return null
    fun host(v: String) = v.lowercase()
        .removePrefix("https://").removePrefix("http://")
        .substringBefore("/")
    return CROW19954_CONNECTORS.firstOrNull { c ->
        u.startsWith(c.loginUrl.lowercase()) ||
            u.startsWith(c.homeUrl.lowercase()) ||
            host(u) == host(c.loginUrl) ||
            host(u) == host(c.homeUrl) }
}

/** Disconnect cleanup: the parked settings-token flag must
 *  never outlive the connector link. */
fun crow19958ClearGithubDisabled(store: CrowStore) {
    store.secrets.put("github_token_disabled_settings", "")
}

/** Is a GitHub account linked through the CONNECTORS list
 *  (official web session), as opposed to a settings token?
 *  Pure-ish. */
fun crow19958GithubConnectorLinked(store: CrowStore): Boolean =
    store.secrets.get("connector_github_connected") == "1"

/** Manual-token fallback: enabled only when NO connector
 *  account is linked; then the token account is the real
 *  one. Pure. */
fun crow19958FallbackEnabled(connectorLinked: Boolean):
        Boolean = !connectorLinked

/** The account name Settings must show for a connector:
 *  the real connected account captured at link time. For
 *  GitHub the connector account wins over the token login
 *  while the connector is linked; with no connector link
 *  the token login is the real account. Never invented:
 *  unknown stays blank. Pure-ish. */
fun crow19958AccountName(store: CrowStore,
        c: Crow19954Connector): String {
    val captured = store.secrets
        .get("connector_${c.id}_account").trim()
    if (c.id == "github") {
        return if (crow19958GithubConnectorLinked(store))
            captured
        else captured.ifBlank { store.githubLogin.trim() }
    }
    return captured
}

/** Extract a real account handle from the connector page
 *  the user just signed in on (URL + title + visible text).
 *  Profile-URL patterns per service, then a bare @handle.
 *  Cookie values and secrets are never read. Pure. */
fun crow19958ExtractAccount(id: String, url: String,
        title: String, text: String): String {
    val hay = url + "\n" + title + "\n" + text.take(6000)
    fun first(pattern: String): String =
        Regex(pattern, RegexOption.IGNORE_CASE)
            .find(hay)?.groupValues?.getOrNull(1)
            ?.trim()?.trim('@', '/', ' ', '·', '|', '-')
            .orEmpty()
    val reserved = setOf("login", "signin", "sign-in",
        "settings", "home", "explore", "search", "watch",
        "mail", "calendar", "drive", "app", "web", "accounts",
        "profile", "user", "users", "channel", "in", "company")
    fun clean(v: String): String =
        if (v.lowercase() in reserved || v.length < 2 ||
            v.length > 40) "" else v
    val byUrl = when (id) {
        "github" -> first(
            """github\.com/([A-Za-z0-9][A-Za-z0-9-]{0,38})(?:[/?#\s]|$)""")
        "instagram" -> first(
            """instagram\.com/([A-Za-z0-9._]{2,30})(?:[/?#\s]|$)""")
        "facebook" -> first(
            """facebook\.com/([A-Za-z0-9.]{3,50})(?:[/?#\s]|$)""")
        "youtube" -> first(
            """youtube\.com/@([A-Za-z0-9._-]{3,40})""")
        "telegram" -> first(
            """(?:t\.me|telegram\.org)/([A-Za-z0-9_]{4,32})""")
        "x" -> first(
            """(?:x\.com|twitter\.com)/([A-Za-z0-9_]{2,15})(?:[/?#\s]|$)""")
        "tiktok" -> first(
            """tiktok\.com/@([A-Za-z0-9._]{2,30})""")
        "reddit" -> first(
            """reddit\.com/user/([A-Za-z0-9_-]{3,30})""")
        "linkedin" -> first(
            """linkedin\.com/in/([A-Za-z0-9-]{3,60})""")
        "twitch" -> first(
            """twitch\.tv/([A-Za-z0-9_]{3,30})(?:[/?#\s]|$)""")
        "pinterest" -> first(
            """pinterest\.[a-z.]+/([A-Za-z0-9_]{3,30})(?:[/?#\s]|$)""")
        "spotify" -> first(
            """open\.spotify\.com/user/([A-Za-z0-9._-]{3,40})""")
        "gmail", "google_calendar", "google_workspace" ->
            first("""([A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,})""")
        "outlook" ->
            first("""([A-Za-z0-9._%+-]+@(?:outlook|hotmail|live)\.[A-Za-z.]{2,})""")
        else -> ""
    }
    clean(byUrl).let { if (it.isNotBlank()) return it }
    // Bare @handle in the visible page (profile header).
    val at = first("""@([A-Za-z0-9._]{3,30})\b""")
    return clean(at)
}

/** Capture the real connected account from Crow's browser
 *  page right after a verified sign-in and store only the
 *  public handle in the encrypted store. Returns it (may
 *  be blank when the page does not honestly reveal it). */
fun crow19958CaptureAccount(store: CrowStore,
        c: Crow19954Connector): String {
    val name = try {
        crow19958ExtractAccount(c.id, CrowBrowser.url.value,
            CrowBrowser.title.value, "")
    } catch (e: Throwable) { "" }
    if (name.isNotBlank())
        store.secrets.put("connector_${c.id}_account", name)
    return name
}

/** Settings sections: closed on entry, always. Pure. */
fun crow19958SectionStartsOpen(): Boolean = false

/** Unread guardian badge on his picture in the Crow System
 *  list: shown only for unopened replies. Pure. */
fun crow19958GuardianBadgeVisible(unread: Int): Boolean =
    unread > 0

fun crow19958PromptNote(): String =
    "\nموصّلات 1.99.58: بالإعدادات يظهر اسم الحساب " +
    "الموصّل الحقيقي من الموصلات لا حساب التوكن، وخيار " +
    "التوكن البديل معطّل ما دام حساب موصلات مربوطاً " +
    "وإن لم يربط من الموصلات فالتوكن هو الحقيقي. موصّل " +
    "المتصفح الحقيقي قابل للاستعمال، والقائمة فيها " +
    "GitHub وتيليغرام وإنستغرام وفيسبوك ويوتيوب " +
    "وواتساب والمتصفح وتيكتوك وباقي الأدوات المشهورة. " +
    "قوائم الإعدادات مغلقة عند الدخول وتفتح بتأثير " +
    "فخم، وإشعارات الراعي غير المفتوحة تظهر على صورته " +
    "بقائمة نظام الغراب، وعنوان الإعدادات Crow Settings " +
    "بأيقونة قفل ووصف احترافي. كلمة «الموصلات» بالمحادثة " +
    "تفتح خانة الموصلات المربوطة وتسأل أيها يستعمل، واسم " +
    "الموصّل وحده بعدها يدخله. «احذف الرسائل المثبتة» " +
    "تحذف رسائل الخطة المثبتة وشريطها نهائياً. شارة Using " +
    "للموصّل تظهر أثناء العمل الفعلي فقط، وكل رسالة داخل " +
    "جلسة موصّل تعرض شاشة الكمبيوتر الحية باسمه الحقيقي."
