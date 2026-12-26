package com.thecrow.app

// Crow Agent 1.99.66 — آرام live batch (9 items). Roots:
//  1 Big empty gap above the composer: message list bottom
//    padding was a fixed 118dp while the composer is ~64dp,
//    so ~46dp of dead space sat under the last message.
//    Padding now follows the measured composer height.
//  2/3 «افتح تطبيق تلجرام» opened GitHub and «قم بمراسلة
//    maAr» / «راسل @ro_gy» opened a Velora/Nova build plan:
//    the app-order detector counted «قم ب» as a creation
//    verb and a short message after plan context as a bare
//    app name answering a question, and the build door ran
//    BEFORE messaging/connector routing in busy and agent
//    paths. Connector/messaging orders now outrank app
//    orders everywhere, and the detector refuses them.
//  4 GitHub opens ONLY on آرام's direct GitHub order or an
//    app-build order (انشئ/ابني تطبيق…): a hard gate in
//    the browser surface and in tool execution, not a
//    prompt suggestion.
//  5/6/7 Inside any connector, ANY order executes inside
//    that connector for real: message @user or a named
//    person with the message آرام asked for, stay in the
//    conversation and really reply whenever they reply,
//    until آرام stops it — every connector, not only
//    messaging, not only Telegram.
//  8 Hangs/heaviness: typing, sending and opening in-app
//    apps. The live window invalidated + requestLayout on
//    every recomposition, a 50ms trail loop ran forever,
//    and the composer sweep rebuilt its gradient stops
//    every frame. All three are now idle when idle.
//  9 Fixed condition: connectors open in a private real
//    environment, never the web browser. Each connector
//    gets its OWN WebView with its OWN AndroidX WebKit
//    profile (cookies/localStorage/IndexedDB partitioned
//    per app where the device WebView supports
//    MULTI_PROFILE), its own window identity
//    (connector:<id>), and a host lock: navigation inside
//    the environment cannot leave the app's own hosts
//    (plus its sign-in hosts). Honest limit: the official
//    web app renders inside that environment — a native
//    Telegram/WhatsApp cannot be embedded in another app,
//    and on a WebView provider without MULTI_PROFILE the
//    environment is still its own WebView + host lock but
//    shares the default cookie jar, said plainly.

const val CROW19966_BATCH = true

/** GitHub hard gate (آرام: «امنع فتح غيتهوب نهائياً! ينفتح
 *  بحالة واحدة فقط: بطلب مباشر مني، أو حين اقول انشئ
 *  تطبيق او ابني تطبيق»). Opened only by a direct GitHub
 *  order or a true app-build order; everything else that
 *  tries to open GitHub (browser surface or github_* /
 *  build tools) is refused deterministically. */
object Crow19966GithubGate {
    @Volatile var allowedReason: String = ""
    fun allow(reason: String) { allowedReason = reason }
    fun clear() { allowedReason = "" }
    fun isAllowed(): Boolean = allowedReason.isNotBlank()
}

/** Direct GitHub order in آرام's own words («افتح غيتهوب»,
 *  «استعمل github», «انشئ مستودع…» inside/no session,
 *  repo work he named). Pure. */
fun crow19966DirectGithubOrder(text: String): Boolean {
    val t = crow162Normalize(text)
    if (t.isBlank()) return false
    // 1.99.71: mention/question/negation never opens
    // GitHub («شلون افتح غيتهوب؟», «لا تفتح غيتهوب»).
    if (crow19923IsNegationOrCancel(text)) return false
    if (text.contains('؟') || text.contains('?')) return false
    if (listOf("شلون", "كيف", "ليش", "شنو", "هل ",
            "how", "why", "what").any { t.startsWith(it) })
        return false
    val namesGithub = listOf("غيتهوب", "غيت هب", "جيت هب",
        "قيتهب", "github").any { it in t }
    if (namesGithub) {
        val verbs = listOf("افتح", "استعمل", "استخدم", "شغل",
            "ادخل", "فعل", "روح", "open", "use", "enter",
            "launch", "انشئ", "اصنع", "ابني", "سوي", "ارفع",
            "ادفع", "push", "commit", "كوميت")
        if (verbs.any { it in t }) return true
    }
    // Repo work he explicitly ordered, GitHub unnamed
    // (create/fix/push in a named repo is his direct
    // GitHub work, never blocked).
    if (listOf("مستودع", "ريبو", "repo", "repository")
            .any { it in t } &&
        listOf("انشئ", "اصنع", "سوي", "ابني", "عدل", "اصلح",
            "صلح", "ارفع", "ادفع", "push", "commit",
            "كوميت", "احذف", "create", "fix", "edit")
            .any { it in t }) return true
    return false
}

/** May GitHub open for this turn at all? Direct order or
 *  a true app-build order — nothing else, ever. Pure. */
fun crow19966GithubMayOpen(text: String): Boolean =
    crow19966DirectGithubOrder(text) ||
        crow187IsAppOrder(text)

/** Is this URL GitHub itself? Pure. */
fun crow19966IsGithubUrl(url: String): Boolean {
    val host = try {
        java.net.URL(url).host.lowercase()
    } catch (e: Throwable) { return false }
    return host == "github.com" || host.endsWith(".github.com") ||
        host == "api.github.com" ||
        host.endsWith(".githubusercontent.com")
}

/** Person آرام named: @handle, or the name right after a
 *  messaging verb («قم بمراسلة maAr», «راسل أحمد»,
 *  «كلم فلان», «message John»). Pure. */
fun crow19966PersonFrom(text: String): String {
    crow19962PersonHandle(text).takeIf { it.isNotBlank() }
        ?.let { return it }
    val verbs = listOf("مراسلة", "مراسله", "راسل", "راسله",
        "راسلها", "كلم", "كلمه", "حادث", "دردش مع", "سولف ويه",
        "سولف ويا", "سولف مع", "احجي ويه", "احجي ويا",
        "تواصل مع", "تواصل ويه", "message", "chat with",
        "talk to", "dm")
    val t = text.trim()
    for (v in verbs) {
        val i = t.lowercase().indexOf(v)
        if (i < 0) continue
        val rest = t.substring(i + v.length).trim()
            .removePrefix("الشخص").trim()
            .removePrefix("حساب").trim()
            .removePrefix("المستخدم").trim()
            .removePrefix("@").trim()
        val first = rest.split(Regex("[\\s،,:؛]+"))
            .firstOrNull { it.isNotBlank() } ?: continue
        val stop = setOf("هذا", "هاي", "على", "في", "ب",
            "وقل", "وقول", "وكله", "وكول", "واكتب", "وخبره",
            "the", "a", "on", "in")
        if (first.lowercase() in stop) continue
        if (first.length in 2..40) return first
    }
    return ""
}

/** The exact message آرام asked Crow to write («قل له
 *  …», «اكتب له …», «دزله: …», quoted text), else "" so
 *  the intro message is used. Pure. */
fun crow19966RequestedMessage(text: String): String {
    val quoted = Regex("[«\"]([^»\"]{2,500})[»\"]")
        .find(text)?.groupValues?.getOrNull(1)?.trim()
    if (!quoted.isNullOrBlank()) return quoted
    val markers = listOf("قل له", "قول له", "كله", "كوله",
        "اكتب له", "اكتبله", "دزله", "دز له", "ارسل له",
        "ابعت له", "خبره", "بلغه", "tell him", "tell her",
        "say:")
    val t = text.trim()
    for (m in markers) {
        val i = t.lowercase().indexOf(m)
        if (i < 0) continue
        val rest = t.substring(i + m.length).trim()
            .trimStart(':', '：', '،', '-').trim()
        if (rest.length >= 2) return rest.take(500)
    }
    return ""
}

/** First message actually sent: آرام's requested words
 *  when he gave them, else Crow introducing himself in
 *  the user's name. Pure. */
fun crow19966FirstMessage(text: String,
                          userName: String): String =
    crow19966RequestedMessage(text)
        .ifBlank { crow19962IntroMessage(userName) }

/** Sign-in hosts every connector environment may pass
 *  through (official auth pages only). Pure data. */
val CROW19966_AUTH_HOSTS = setOf(
    "accounts.google.com", "login.microsoftonline.com",
    "login.live.com", "appleid.apple.com",
    "www.facebook.com", "m.facebook.com",
    "graph.facebook.com", "business.facebook.com",
    "challenges.cloudflare.com", "www.google.com",
    "oauth.telegram.org", "telegram.org")

/** Hosts a connector environment is locked to: its own
 *  home/login hosts + subdomains + official sign-in
 *  hosts. Pure. */
fun crow19966AllowedHosts(c: Crow19954Connector):
        Set<String> {
    val own = listOf(c.homeUrl, c.loginUrl).mapNotNull {
        try { java.net.URL(it).host.lowercase() }
        catch (e: Throwable) { null }
    }.toSet()
    val extra = when (c.id) {
        "telegram" -> setOf("web.telegram.org", "t.me",
            "telegram.org", "oauth.telegram.org")
        "github" -> setOf("github.com", "api.github.com")
        "gmail", "google_calendar", "google_workspace" ->
            setOf("mail.google.com", "calendar.google.com",
                "drive.google.com", "docs.google.com",
                "accounts.google.com")
        "youtube" -> setOf("youtube.com", "www.youtube.com",
            "m.youtube.com", "accounts.google.com",
            "music.youtube.com")
        "whatsapp" -> setOf("web.whatsapp.com",
            "whatsapp.com")
        "instagram" -> setOf("instagram.com",
            "www.instagram.com", "accountscenter.instagram.com")
        "facebook", "meta_ads" -> setOf("facebook.com",
            "www.facebook.com", "m.facebook.com",
            "business.facebook.com", "adsmanager.facebook.com")
        "x" -> setOf("x.com", "twitter.com", "api.twitter.com")
        "discord" -> setOf("discord.com", "discordapp.com")
        "tiktok" -> setOf("tiktok.com", "www.tiktok.com")
        "spotify" -> setOf("open.spotify.com",
            "accounts.spotify.com", "spotify.com")
        else -> emptySet()
    }
    // Sign-in hosts are per-connector, never global:
    // telegram.org in every environment let web.telegram
    // load inside GitHub's environment (CI root).
    val auth = when (c.id) {
        "telegram" -> setOf("oauth.telegram.org")
        "gmail", "google_calendar", "google_workspace",
        "youtube" -> setOf("accounts.google.com")
        "facebook", "meta_ads", "instagram" -> setOf(
            "www.facebook.com", "m.facebook.com",
            "graph.facebook.com")
        "outlook" -> setOf("login.microsoftonline.com",
            "login.live.com")
        else -> setOf("challenges.cloudflare.com",
            "appleid.apple.com")
    }
    return own + extra + auth
}

/** May this URL load inside connector [c]'s private
 *  environment? Same host or a subdomain of an allowed
 *  host only — the environment never wanders to another
 *  site (آرام fixed condition). Pure. */
fun crow19966HostAllowed(c: Crow19954Connector,
                         url: String): Boolean {
    if (url.startsWith("about:") || url.startsWith("data:") ||
        url.startsWith("blob:")) return true
    val host = try {
        java.net.URL(url).host.lowercase()
    } catch (e: Throwable) { return false }
    if (host.isBlank()) return false
    return crow19966AllowedHosts(c).any { a ->
        host == a || host.endsWith("." + a) ||
            a.endsWith("." + host) &&
                host.count { it == '.' } >= 1 &&
                a.removePrefix("www.") == host.removePrefix("www.")
    }
}

/** Message-list bottom padding from the MEASURED
 *  composer height: composer + 8dp breathing room, never
 *  the old fixed 118dp dead gap. Pure. */
fun crow19966ListBottomPaddingDp(composerHeightDp: Int): Int =
    if (composerHeightDp <= 0) 72
    else (composerHeightDp + 8).coerceIn(56, 220)

fun crow19966PromptNote(): String =
    "\nقواعد 1.99.66 الملزمة من آرام: ممنوع فتح GitHub " +
    "نهائياً إلا بطلبه المباشر أو حين يقول انشئ/ابني " +
    "تطبيق وما شابه — لا خطة بناء ولا Using GitHub من " +
    "أمر مراسلة أو فتح موصّل آخر أبداً. «افتح تطبيق " +
    "تلجرام» يفتح تيليغرام نفسه، و«راسل @يوزر» أو اسم " +
    "شخص يراسله فعلاً داخل الموصّل ويكتب الرسالة التي " +
    "طلبها آرام ويبقى مستمراً بالحديث معه ويرد عليه " +
    "بشكل حقيقي كلما رد، حتى يطلب آرام التوقف — ليس " +
    "فقط المراسلة بل أي شيء، وكذا كل الموصلات: أي أمر " +
    "داخل موصّل ينفّذ داخله بشكل صحيح وحقيقي. الموصلات " +
    "تُفتح في بيئة خاصة وحقيقية لكل تطبيق، ليست في " +
    "متصفح الويب، ولا تخرج بيئتها لموقع آخر.\n"
