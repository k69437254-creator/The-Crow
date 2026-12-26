package com.thecrow.app

// Crow Agent 1.99.64 — آرام live screenshot, three roots:
//  1) Composer rode above the messages under Settings /
//     My Computer. It is now anchored to the bottom of the
//     chat box itself (overlay column aligned BottomCenter),
//     so no column measurement can lift it to the top.
//  2) Velora Studio plan waited for «ربط GitHub» and
//     delivered a ZIP instead of a real APK while GitHub
//     was connected. Root: entering the GitHub connector
//     session set the settings token aside and BLANKED
//     github_token (1.99.57), and the build checked only
//     github_token — so a connected build read as
//     unlinked and fell into the ZIP branch. The build now
//     uses the EFFECTIVE token (live token, else the
//     set-aside token while the connector is linked), and
//     ZIP is never delivered when GitHub is connected.
//  3) Remaining stages rendered reversed (5،4،3،2،1) in
//     RTL: the number list is bidi-isolated LTR.

const val CROW19964_BATCH = true

/** Effective GitHub API token for building: the live
 *  token, else the settings token set aside while the
 *  GitHub connector session is primary/linked. Pure-ish. */
fun crow19964GithubToken(store: CrowStore): String {
    val live = store.secrets.get("github_token")
    if (live.isNotBlank()) return live
    val setAside = store.secrets
        .get("github_token_disabled_settings")
    if (setAside.isNotBlank() &&
        (store.secrets.get("connector_github_connected") == "1" ||
            store.secrets.get("connector_github_primary") == "1" ||
            store.secrets.get("connector_session_id") == "github"))
        return setAside
    return ""
}

/** GitHub counts as connected for a build when an
 *  effective API token exists OR the connector account
 *  itself is linked — never «waiting to link» then. */
fun crow19964GithubConnected(store: CrowStore): Boolean =
    crow19964GithubToken(store).isNotBlank() ||
        store.secrets.get("connector_github_connected") == "1"

/** ZIP may be delivered only when GitHub was never
 *  linked at all. Pure. */
fun crow19964MayDeliverZip(connected: Boolean,
                           hasToken: Boolean): Boolean =
    !connected && !hasToken

/** Remaining stages with the number list bidi-isolated
 *  so RTL rendering keeps 1، 2، 3، 4، 5 in order. Pure. */
fun crow19964RemainingText(left: List<Int>): String {
    fun iso(s: String) = "\u2066" + s + "\u2069"
    return when {
        left.isEmpty() -> "اكتملت جميع المراحل ✓"
        left.size == 1 -> "بقيت مرحلة واحدة: " + iso("${left[0]}")
        left.size == 2 -> "بقيت مرحلتان: " +
            iso(left.joinToString("، "))
        else -> "المراحل المتبقية " + iso("(${left.size})") +
            ": " + iso(left.joinToString("، "))
    }
}

fun crow19964PromptNote(): String =
    "\nقاعدة 1.99.64 الملزمة من آرام: شريط المحادثة أسفل " +
    "المحادثة دائماً لا فوقها. بناء التطبيق يتصل بموصّل " +
    "GitHub ويبني APK حقيقياً بنفس المستودع؛ ممنوع تسليم " +
    "ZIP بدل APK وممنوع «بانتظار ربط GitHub» وهو موصّل، " +
    "وخطة قديمة لا تحكم على طلب جديد. ترتيب المراحل " +
    "المتبقية صحيح 1 ثم 2 ثم 3 لا معكوساً.\n"

/** Platform named in a messaging order, any connector;
 *  Telegram when none is named. Pure. */
fun crow19964PlatformFor(text: String): String {
    val t = text.lowercase()
    return when {
        listOf("انستغرام", "انستقرام", "instagram", "insta")
            .any { it in t } -> "Instagram"
        listOf("فيسبوك", "facebook", "فيس").any { it in t } ->
            "Facebook"
        listOf("واتساب", "whatsapp", "واتس").any { it in t } ->
            "WhatsApp"
        listOf("تيكتوك", "tiktok").any { it in t } -> "TikTok"
        listOf("ديسكورد", "discord").any { it in t } -> "Discord"
        listOf("غيتهوب", "github").any { it in t } -> "GitHub"
        listOf("يوتيوب", "youtube").any { it in t } -> "YouTube"
        listOf("اكس", "تويتر", "twitter").any { it in t } -> "X"
        else -> "Telegram"
    }
}
