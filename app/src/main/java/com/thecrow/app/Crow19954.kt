package com.thecrow.app

import android.webkit.CookieManager
import android.webkit.WebStorage
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

// Crow Agent 1.99.54 — ready connectors, Manus-style: a
// catalog, tap one, a professional detail sheet (name,
// description, permissions) shows first, then the user
// himself signs in once on the OFFICIAL page inside Crow's
// own browser (saved session) or GitHub's official device
// flow (token encrypted, never shown, never pasted by
// hand). A real sign-in auto-links — no manual verify tap
// anywhere. «إنهاء الجلسة» really ends it: that origin's
// cookies and web storage are cleared, any active session
// on it ends, and its flags are removed. Honest limit,
// stated in the UI: the first sign-in cannot be removed —
// no service lets an agent log in as the user without him;
// OAuth client secrets for Google/Meta are not invented.

const val CROW19954_BATCH = true

/** Bidi isolate (U+2066..U+2069) around a Latin name inside
 *  Arabic text, so names never overlap or reorder. Pure. */
fun crow19954Isolate(text: String): String =
    "\u2066" + text + "\u2069"

data class Crow19954Connector(
    val id: String, val name: String, val emoji: String,
    val description: String, val loginUrl: String,
    val homeUrl: String, val kind: String)

val CROW19954_CONNECTORS = listOf(
    Crow19954Connector("github", "GitHub", "🐙",
        "إدارة مستودعاتك ومتابعة البناء والإصدارات، بربط رسمي " +
            "برمز موافقة؛ التوكن مشفّر ولا يظهر أبداً.",
        "https://github.com/login",
        "https://github.com", "oauth_device"),
    Crow19954Connector("browser", "My Browser", "🌐",
        "متصفح الغراب الخاص بجلساته المحفوظة، يعمل فيه " +
            "الوكيل مباشرة أمامك خطوة بخطوة.",
        "https://www.google.com", "https://www.google.com",
        "browser"),
    Crow19954Connector("gmail", "Gmail", "✉️",
        "قراءة بريدك والبحث فيه والرد عليه من جلسة رسمية " +
            "محفوظة، والإرسال بطلبك الصريح فقط.",
        "https://mail.google.com", "https://mail.google.com",
        "web_session"),
    Crow19954Connector("google_calendar", "Google Calendar", "📅",
        "عرض مواعيدك وإنشاء الأحداث وتعديلها في تقويمك " +
            "من جلسة رسمية محفوظة.",
        "https://calendar.google.com",
        "https://calendar.google.com", "web_session"),
    Crow19954Connector("google_workspace", "Google Workspace", "🗂️",
        "ملفاتك ومستنداتك في " + crow19954Isolate("Drive") +
            " و" + crow19954Isolate("Docs") + " و" +
            crow19954Isolate("Sheets") +
            " من جلسة رسمية واحدة محفوظة.",
        "https://drive.google.com", "https://drive.google.com",
        "web_session"),
    Crow19954Connector("outlook", "Outlook Mail", "📧",
        "بريد " + crow19954Isolate("Outlook") +
            " في جلسة " + crow19954Isolate("Microsoft") +
            " رسمية محفوظة؛ قراءة وبحث ورد بطلبك.",
        "https://outlook.live.com/mail/",
        "https://outlook.live.com/mail/", "web_session"),
    Crow19954Connector("instagram", "Instagram", "📸",
        "تصفح حسابك ومنشوراتك ورسائلك، والنشر والتعليق " +
            "بطلبك الصريح، من جلسة رسمية محفوظة.",
        "https://www.instagram.com", "https://www.instagram.com",
        "web_session"),
    Crow19954Connector("facebook", "Facebook", "👥",
        "حسابك وصفحاتك ومجموعاتك وأصدقاؤك في جلسة رسمية " +
            "محفوظة، والنشر بطلبك الصريح.",
        "https://www.facebook.com", "https://www.facebook.com",
        "web_session"),
    Crow19954Connector("meta_ads", "Meta Ads Manager", "📣",
        "حملاتك الإعلانية وميزانياتها وأداؤها في جلسة " +
            crow19954Isolate("Meta") +
            " رسمية محفوظة، والتعديل بطلبك الصريح.",
        "https://adsmanager.facebook.com",
        "https://adsmanager.facebook.com", "web_session"),
    Crow19954Connector("youtube", "YouTube", "▶️",
        "قناتك واشتراكاتك وقوائم التشغيل في جلسة رسمية " +
            "محفوظة، والرفع والنشر بطلبك الصريح.",
        "https://www.youtube.com", "https://www.youtube.com",
        "web_session"),
    Crow19954Connector("telegram", "Telegram", "✈️",
        "محادثاتك وقنواتك ومجموعاتك في جلسة ويب رسمية " +
            "محفوظة، والإرسال بطلبك الصريح.",
        "https://web.telegram.org", "https://web.telegram.org",
        "web_session"),
    Crow19954Connector("x", "X", "𝕏",
        "تصفح حسابك ومنشوراتك ومتابعيك، والنشر والرد " +
            "بطلبك الصريح، من جلسة رسمية محفوظة.",
        "https://x.com", "https://x.com", "web_session"),
    Crow19954Connector("whatsapp", "WhatsApp", "💬",
        "محادثاتك ومجموعاتك في جلسة ويب رسمية محفوظة، " +
            "وإرسال الرسائل بطلبك الصريح فقط.",
        "https://web.whatsapp.com", "https://web.whatsapp.com",
        "web_session"),
    Crow19954Connector("tiktok", "TikTok", "🎵",
        "حسابك وفيديوهاتك ومتابعوك في جلسة رسمية محفوظة، " +
            "والنشر بطلبك الصريح.",
        "https://www.tiktok.com/login",
        "https://www.tiktok.com", "web_session"),
    Crow19954Connector("discord", "Discord", "🎮",
        "سيرفراتك وقنواتك ومحادثاتك في جلسة رسمية محفوظة، " +
            "والإرسال بطلبك الصريح.",
        "https://discord.com/login", "https://discord.com/app",
        "web_session"),
    Crow19954Connector("reddit", "Reddit", "👽",
        "حسابك ومجتمعاتك ومنشوراتك في جلسة رسمية محفوظة، " +
            "والنشر والتعليق بطلبك الصريح.",
        "https://www.reddit.com/login",
        "https://www.reddit.com", "web_session"),
    Crow19954Connector("linkedin", "LinkedIn", "💼",
        "حسابك المهني وشبكتك ورسائلك في جلسة رسمية محفوظة، " +
            "والنشر بطلبك الصريح.",
        "https://www.linkedin.com/login",
        "https://www.linkedin.com", "web_session"),
    Crow19954Connector("twitch", "Twitch", "🟣",
        "قناتك وبثوثك ومتابعوك في جلسة رسمية محفوظة، " +
            "وإدارة البث بطلبك الصريح.",
        "https://www.twitch.tv/login",
        "https://www.twitch.tv", "web_session"),
    Crow19954Connector("pinterest", "Pinterest", "📌",
        "لوحاتك ودبابيسك وأفكارك المحفوظة في جلسة رسمية " +
            "محفوظة، والحفظ والنشر بطلبك الصريح.",
        "https://www.pinterest.com/login/",
        "https://www.pinterest.com", "web_session"),
    Crow19954Connector("snapchat", "Snapchat", "👻",
        "حسابك وقصصك وأصدقاؤك في جلسة ويب رسمية محفوظة، " +
            "والإرسال بطلبك الصريح.",
        "https://web.snapchat.com",
        "https://web.snapchat.com", "web_session"),
    Crow19954Connector("spotify", "Spotify", "🎧",
        "مكتبتك وقوائم التشغيل والبودكاست في جلسة رسمية " +
            "محفوظة، والتشغيل والإنشاء بطلبك.",
        "https://accounts.spotify.com/login",
        "https://open.spotify.com", "web_session"),
    Crow19954Connector("notion", "Notion", "📓",
        "صفحاتك وملاحظاتك ومساحة عملك في جلسة رسمية " +
            "محفوظة، والإنشاء والتعديل بطلبك الصريح.",
        "https://www.notion.so/login",
        "https://www.notion.so", "web_session"),
    Crow19954Connector("slack", "Slack", "🔷",
        "مساحات عملك وقنواتك ورسائل فريقك في جلسة رسمية " +
            "محفوظة، والإرسال بطلبك الصريح.",
        "https://slack.com/signin", "https://app.slack.com",
        "web_session"))

fun crow19954Connector(id: String): Crow19954Connector? =
    CROW19954_CONNECTORS.firstOrNull {
        it.id.equals(id.trim(), ignoreCase = true) ||
            it.name.equals(id.trim(), ignoreCase = true) }

/** Connected = the user completed the official sign-in and
 *  the session/token really exists. GitHub: encrypted token
 *  or the connector flag. Browser: always available. Web
 *  session: the confirmed sign-in flag (set only after
 *  real session evidence). Pure-ish. */
fun crow19954IsConnected(store: CrowStore,
        c: Crow19954Connector): Boolean = when (c.kind) {
    // 1.99.71: has() never decrypts — composition
    // checks for 23 connectors were AES-GCM decrypting
    // on every recomposition. The flag is only ever
    // written as "1", so presence is the same truth.
    "oauth_device" -> store.secrets.has("github_token") ||
        store.secrets.has("connector_github_connected")
    "browser" -> true
    else -> store.secrets.has("connector_${c.id}_connected")
}

/** Real session evidence: a known session-cookie NAME for
 *  the official domain in Crow's browser. Values are never
 *  read. Weak hints are not proof: Discord's Cloudflare
 *  cookies (__dcfduid/__sdcfduid) exist for signed-out
 *  visitors too, so cookie evidence alone never links
 *  Discord (storage/logged-in-page evidence still can);
 *  WhatsApp's wa_lang_pref is only a language preference,
 *  so wa_ul is required. */
fun crow19954HasSession(c: Crow19954Connector): Boolean =
    try {
        val cookies = CrowBrowser.cookieManagerFor(c.id)
            .getCookie(c.homeUrl).orEmpty()
            .ifBlank { CookieManager.getInstance()
                .getCookie(c.homeUrl).orEmpty() }
        val names = cookies.split(';')
            .map { it.substringBefore('=').trim().lowercase() }
            .filter { it.isNotBlank() }
        when (c.id) {
            "discord" -> false
            "whatsapp" -> "wa_ul" in names
            else -> crow19955HasSessionCookie(c.id, cookies)
        }
    } catch (e: Throwable) { false }

fun crow19954MarkConnected(store: CrowStore,
        c: Crow19954Connector) {
    if (c.kind == "web_session" || c.id == "github") {
        // Permanent: flush the session cookies to disk now so
        // the connection survives app restarts/updates.
        CrowBrowser.flushCookies(c.id)
        try { CookieManager.getInstance().flush() }
        catch (e: Throwable) { }
        store.secrets.put("connector_${c.id}_connected", "1")
    }
}

/** Official site icon (real logo) for a connector, loaded
 *  from the service's own favicon; no ownership claimed.
 *  My Browser uses a Chromium icon, never google.com's,
 *  and Meta Ads a Meta icon distinct from Facebook's. */
fun crow19954LogoUrl(c: Crow19954Connector): String =
    "https://www.google.com/s2/favicons?domain=" +
        crow19962LogoDomain(c.id) + "&sz=128"

/** Permissions shown on the detail sheet before sign-in,
 *  in professional Arabic. Pure. */
fun crow19954Permissions(c: Crow19954Connector): List<String> {
    val specific = when (c.id) {
        "github" -> listOf(
            "قراءة مستودعاتك وتعديلها وإنشاء مستودعات جديدة بطلبك",
            "متابعة عمليات البناء والإصدارات ونتائجها",
            "التوكن مشفّر على جهازك ولا يظهر ولا يُشارك")
        "browser" -> listOf(
            "تصفح المواقع بجلساتك المحفوظة في متصفح الغراب",
            "تنفيذ خطواتك على الصفحات التي تفتحها أمامك")
        "gmail", "outlook" -> listOf(
            "قراءة بريدك والبحث فيه وعرض الرسائل عليك",
            "إرسال الرسائل والرد عليها بطلبك الصريح فقط")
        "google_calendar" -> listOf(
            "عرض مواعيدك وأحداثك القادمة",
            "إنشاء الأحداث وتعديلها وحذفها بطلبك الصريح")
        "meta_ads" -> listOf(
            "عرض حملاتك الإعلانية وميزانياتها وأدائها",
            "إنشاء الحملات وتعديلها بطلبك الصريح فقط")
        else -> listOf(
            "استعمال جلستك الرسمية المحفوظة داخل متصفح الغراب",
            "قراءة محتوى حسابك وتنفيذ أوامرك داخله أمامك",
            "الإرسال والنشر والحذف بطلبك الصريح فقط")
    }
    return specific + listOf(
        "تسجيل الدخول الأول بيدك على الصفحة الرسمية، " +
            "ولا تجاوز لرمز التحقق أو التحقق بخطوتين",
        "يمكنك إنهاء الجلسة في أي وقت من هذه القائمة، " +
            "فتُمسح جلسة هذا التطبيق وحده")
}

/** «إنهاء الجلسة»: really end this connector's session —
 *  expire that origin's cookies, delete its web storage,
 *  end the active connector session if it is this one,
 *  and clear its flags. A settings GitHub token set aside
 *  during a connector session is restored, never lost;
 *  the connector token itself is removed. Other sites'
 *  sessions in the shared browser are untouched. */
fun crow19954EndSession(store: CrowStore,
        c: Crow19954Connector): String {
    if (c.kind == "browser")
        return "المتصفح هو سطح عمل الغراب الدائم، وليس " +
            "جلسة تطبيق تُنهى من هنا."
    // End the live session first (restores any set-aside
    // settings token for GitHub).
    if (Crow19957Session.activeId.value == c.id ||
        store.secrets.get("connector_session_id") == c.id)
        crow19957Exit(store, silent = true)
    // Expire this origin's cookies (names only; values are
    // never read) and delete its web storage.
    try {
        val cm = CookieManager.getInstance()
        val urls = listOf(c.homeUrl, c.loginUrl).distinct()
        for (url in urls) {
            val host = url.removePrefix("https://")
                .removePrefix("http://").substringBefore("/")
            val bare = host.removePrefix("www.")
            val names = cm.getCookie(url).orEmpty()
                .split(';')
                .map { it.substringBefore('=').trim() }
                .filter { it.isNotBlank() }
            for (name in names) {
                val expire = name + "=; Max-Age=0; " +
                    "Expires=Thu, 01 Jan 1970 00:00:00 GMT; Path=/"
                cm.setCookie(url, expire)
                for (domain in listOf(host, "." + host,
                        bare, "." + bare).distinct())
                    cm.setCookie(url,
                        expire + "; Domain=" + domain)
            }
            try {
                WebStorage.getInstance()
                    .deleteOrigin("https://" + host)
            } catch (e: Throwable) { }
        }
        cm.flush()
    } catch (e: Throwable) { }
    // 1.99.66: clear ITS private profile (cookies +
    // IndexedDB/localStorage) too, not only shared jar.
    CrowBrowser.clearEnvProfile(c.id)
    store.secrets.put("connector_${c.id}_connected", "")
    store.secrets.put("connector_${c.id}_account", "")
    if (c.kind == "oauth_device") {
        val connectorLinked = store.secrets
            .get("connector_github_connected") == "1"
        val setAside = store.secrets
            .get("github_token_disabled_settings")
        if (connectorLinked)
            store.secrets.put("github_token", "")
        // Restore a set-aside settings token rather than
        // destroying it with the connector session.
        if (setAside.isNotBlank() &&
            store.secrets.get("github_token").isBlank())
            store.secrets.put("github_token", setAside)
        store.secrets.put("github_token_disabled_settings", "")
        store.secrets.put("connector_github_connected", "")
        store.secrets.put("connector_github_primary", "")
        if (!connectorLinked && store.secrets
                .get("github_token").isNotBlank())
            return "أنهيت جلسة " + crow19954Isolate(c.name) +
                " ومسحت جلستها من المتصفح. توكن الإعدادات " +
                "الذي أدخلته بنفسك باقٍ كما هو، لأنه ليس " +
                "جزءاً من جلسة الموصّل."
        store.githubLogin = ""
    }
    return "أنهيت جلسة " + crow19954Isolate(c.name) +
        " ومسحت كوكيزها وتخزينها من متصفح الغراب؛ " +
        "لن يعمل الوكيل داخلها بعد الآن، ويمكنك ربطها " +
        "من جديد متى شئت."
}

/** Kept name for existing callers: ending the session is
 *  the real disconnect now. */
fun crow19954Disconnect(store: CrowStore,
        c: Crow19954Connector): String =
    crow19954EndSession(store, c)

fun crow19954StatusText(store: CrowStore): String =
    CROW19954_CONNECTORS.joinToString("\n") { c ->
        (if (crow19954IsConnected(store, c)) "✓ " else "○ ") +
            crow19954Isolate(c.name) + " — " +
            if (crow19954IsConnected(store, c))
                "مربوط، ويعمل الوكيل داخله بطلبك"
            else "غير مربوط؛ اضغطه واطّلع على تفاصيله ثم " +
                "سجّل دخولك بنفسك مرة واحدة"
    }

fun crow19954PromptNote(): String =
    "\nموصّلات جاهزة 1.99.54: قائمة بالإعدادات (GitHub، " +
    "متصفحي، Gmail، تقويم جوجل، Instagram، Outlook Mail، " +
    "Google Workspace، Meta Ads Manager، YouTube، " +
    "Telegram، Facebook، X وغيرها). ضغط تطبيق غير مربوط " +
    "يعرض أولاً شاشة تفاصيله وصلاحياته وزر «اتصال»، ثم " +
    "يسجل المستخدم دخوله بنفسه مرة واحدة رسمياً داخل " +
    "متصفحك أو برمز موافقة GitHub، والتوكن/الجلسة محفوظة " +
    "مشفرة ولا تظهر ولا تُلصق يدوياً أبداً، والربط يتم " +
    "تلقائياً بعد تسجيل الدخول دون أي زر تحقق يدوي. " +
    "«إنهاء الجلسة» يمسح كوكيز ذلك التطبيق وتخزينه " +
    "وينهي جلسته فعلاً. حد صادق: أول تسجيل دخول لا " +
    "يُلغى — لا خدمة تسمح لك تسجل دخولك كالمستخدم دونه، " +
    "وكابتشا/2FA يعرض عليه دون تجاوز. لا تشتغل داخل " +
    "موصّل غير مربوط ولا تدّعِ ربطاً بلا جلسة/توكن حقيقي. " +
    "إن أمرك المستخدم من المحادثة باستعمال تطبيق معين " +
    "افتح موصّله المربوط ونفّذ ما يريد بالضبط داخل حسابه " +
    "الذي ربطه، بأدوات المتصفح الحقيقية، وأكّد النتيجة " +
    "بدليل من الصفحة نفسها. الربط دائم وآمن: الجلسة " +
    "محفوظة ومفرّغة للقرص والتوكن مشفر وباقٍ."

/** Auto-link poll: while the host screen is open, a real
 *  sign-in links itself. Place this in the connectors
 *  section, the connectors panel, and the computer screen
 *  so linking is caught wherever the user finishes. */
@Composable
fun Crow19954AutoLinkPoll(store: CrowStore,
        onLinked: (List<String>) -> Unit) {
    androidx.compose.runtime.LaunchedEffect(Unit) {
        while (true) {
            val newly = crow19960AutoLink(store)
            if (newly.isNotEmpty()) onLinked(newly)
            kotlinx.coroutines.delay(12000)
        }
    }
}

/** Ready connectors section: tap an unlinked app to see
 *  its detail sheet, connect, sign in yourself once
 *  officially, and the agent works inside. */
@Composable
fun Crow19954ConnectorsSection(store: CrowStore,
        onOpen: (String) -> Unit,
        onNote: (String) -> Unit) {
    var refresh by remember { mutableStateOf(0) }
    var detail by remember {
        mutableStateOf<Crow19954Connector?>(null) }
    // A real sign-in auto-links while this section is open:
    // the card flips to مربوط with no manual verify tap.
    Crow19954AutoLinkPoll(store) { newly ->
        refresh++
        onNote("ارتبط " + newly.joinToString("، ") {
            crow19954Isolate(it) } +
            " ✓ جلستك محفوظة، ويعمل الوكيل داخله بطلبك، " +
            "ويظهر في قائمة + وخانة الموصلات.")
    }
    fun openConnector(c: Crow19954Connector,
                      connected: Boolean) {
        if (c.kind == "oauth_device" && !connected) {
            onNote("سجّل دخولك بنفسك في صفحة " +
                crow19954Isolate(c.name) +
                " الرسمية داخل متصفح الغراب وسيُربط " +
                "تلقائياً، أو اربط برمز موافقة من بطاقة " +
                crow19954Isolate("GitHub Link") +
                ". التوكن مشفّر ولا يظهر ولا يُلصق.")
            onOpen(c.loginUrl)
        } else {
            onOpen(if (connected) c.homeUrl else c.loginUrl)
            if (!connected) onNote(
                "سجّل دخولك بنفسك في صفحة " +
                    crow19954Isolate(c.name) +
                    " الرسمية داخل متصفح الغراب، وسيُربط " +
                    "تلقائياً ويظهر هنا مربوطاً وفي قائمة + " +
                    "وخانة الموصلات.")
        }
    }
    Crow162SettingsSection("🔗", "موصلات التطبيقات",
        "كل تطبيقاتك هنا بأسمائها وصورها الحقيقية: اختر تطبيقاً واضغطه لعرض تفاصيله وصلاحياته، ثم سجّل دخولك بنفسك مرة واحدة رسمياً، وبعدها يستعمله الوكيل بشكل حقيقي وينفذ أوامرك من المحادثة بحذافيرها. الربط دائم وآمن، والجلسة والتوكن مشفّران وباقيان ولا يظهران. أول تسجيل دخول رسمي بيدك، ولا تجاوز لرمز التحقق أو التحقق بخطوتين.") {
        // refresh read so state changes recompose the list
        @Suppress("UNUSED_EXPRESSION") refresh
        CROW19954_CONNECTORS.forEach { c ->
            val connected = crow19954IsConnected(store, c)
            val account19958 = crow19958AccountName(store, c)
            Crow195LuxuryPanel(c.name,
                if (connected && account19958.isNotBlank())
                    "مربوط ✓ — الحساب: " +
                        crow19954Isolate(account19958)
                else if (connected) "مربوط ✓"
                else "غير مربوط",
                connected) {
                Row(Modifier.fillMaxWidth(),
                    verticalAlignment =
                        Alignment.CenterVertically) {
                    Crow19954Logo(c)
                    Spacer(Modifier.width(10.dp))
                    Text(crow19954Isolate(c.name), color = Bone,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(6.dp))
                Text(c.description, color = Dim,
                    fontSize = 12.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(),
                    horizontalArrangement =
                        Arrangement.spacedBy(8.dp)) {
                    Crow195LuxuryButton(
                        when {
                            connected -> "افتح واشتغل داخله"
                            c.kind == "oauth_device" ->
                                "اربط برمز موافقة"
                            else -> "اربط وسجّل دخولك"
                        },
                        Modifier.weight(1f)) {
                        // Unlinked: detail sheet first, then
                        // the official sign-in page.
                        if (connected) openConnector(c, true)
                        else detail = c
                    }
                    if (connected && c.kind != "browser")
                        Crow195GhostButton("إنهاء الجلسة",
                            Modifier.weight(1f)) {
                            onNote(crow19954EndSession(store, c))
                            refresh++
                        }
                }
            }
        }
        Text("الحد الصادق: أول تسجيل دخول بيدك مرة واحدة " +
            "لكل موصّل، فلا توجد خدمة تسمح للوكيل بالدخول " +
            "كأنك دونك. بعدها تُحفظ الجلسة أو التوكن مشفّرة " +
            "ويعمل الوكيل داخل التطبيق بطلبك، ويظهر لك رمز " +
            "التحقق أو التحقق بخطوتين دون تجاوز.",
            color = Dim, fontSize = 12.sp, lineHeight = 18.sp,
            modifier = Modifier.padding(top = 4.dp))
    }
    detail?.let { c ->
        Crow19954DetailSheet(c,
            onConnect = {
                detail = null
                openConnector(c, false)
            },
            onClose = { detail = null })
    }
}

/** Connector detail sheet shown before sign-in: name,
 *  professional description, permissions, and the
 *  «اتصال» button that opens the official login page. */
@Composable
fun Crow19954DetailSheet(c: Crow19954Connector,
        onConnect: () -> Unit,
        onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose) {
        CompositionLocalProvider(
            LocalLayoutDirection provides
                LayoutDirection.Rtl) {
            Column(Modifier.fillMaxWidth()
                .heightIn(max = 640.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF17101C))
                .border(1.dp, Blood.copy(alpha = 0.75f),
                    RoundedCornerShape(24.dp))
                .verticalScroll(rememberScrollState())
                .padding(18.dp)) {
                Row(Modifier.fillMaxWidth(),
                    verticalAlignment =
                        Alignment.CenterVertically) {
                    Crow19954Logo(c)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(crow19954Isolate(c.name),
                            color = Bone, fontSize = 19.sp,
                            fontWeight = FontWeight.Bold)
                        Text("موصّل تطبيق جاهز للربط",
                            color = Dim, fontSize = 12.5.sp)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(c.description, color = Bone,
                    fontSize = 14.sp, lineHeight = 21.sp)
                Spacer(Modifier.height(14.dp))
                Text("الصلاحيات عند الربط", color = Bone,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                crow19954Permissions(c).forEach { p ->
                    Row(Modifier.fillMaxWidth()
                        .padding(bottom = 7.dp)) {
                        Text("•", color =
                            Color(0xFFE8A0B0),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(8.dp))
                        Text(p, color = Dim, fontSize = 13.sp,
                            lineHeight = 19.sp,
                            modifier = Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("بالضغط على «اتصال» تُفتح صفحة تسجيل " +
                    "الدخول الرسمية داخل متصفح الغراب، " +
                    "فتسجّل دخولك بنفسك مرة واحدة ويُربط " +
                    "التطبيق تلقائياً دون أي خطوة إضافية.",
                    color = Dim, fontSize = 12.5.sp,
                    lineHeight = 19.sp)
                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth(),
                    horizontalArrangement =
                        Arrangement.spacedBy(8.dp)) {
                    Crow195LuxuryButton("اتصال",
                        Modifier.weight(1f)) { onConnect() }
                    Crow195GhostButton("إلغاء",
                        Modifier.weight(1f)) { onClose() }
                }
            }
        }
    }
}

/** Real official logo image; unique emoji medallion
 *  fallback while loading or offline. Logos belong to
 *  their owners. */
private val crow19969LogoCache =
    java.util.concurrent.ConcurrentHashMap<String,
        android.graphics.Bitmap>()

@Composable
fun Crow19954Logo(c: Crow19954Connector,
                  size: androidx.compose.ui.unit.Dp = 40.dp) {
    var bitmap by remember(c.id) {
        mutableStateOf(crow19969LogoCache[c.id]) }
    androidx.compose.runtime.LaunchedEffect(c.id) {
        if (bitmap == null) bitmap =
            kotlinx.coroutines.withContext(
            kotlinx.coroutines.Dispatchers.IO) {
            try {
                val conn = java.net.URL(crow19954LogoUrl(c))
                    .openConnection()
                    as java.net.HttpURLConnection
                conn.connectTimeout = 8000
                conn.readTimeout = 8000
                if (conn.responseCode !in 200..299) null
                else conn.inputStream.use {
                    android.graphics.BitmapFactory
                        .decodeStream(it) }
                    ?.also { crow19969LogoCache[c.id] = it }
            } catch (e: Throwable) { null }
        }
    }
    val bmp = bitmap
    if (bmp != null)
        androidx.compose.foundation.Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = c.name,
            modifier = Modifier.width(size).height(size)
                .clip(RoundedCornerShape(size * 0.25f)))
    else Box(Modifier.width(size).height(size)
        .clip(RoundedCornerShape(size * 0.25f))
        .background(Color(0xFF2A0E18))
        .border(1.dp, Blood.copy(alpha = 0.6f),
            RoundedCornerShape(size * 0.25f)),
        contentAlignment = Alignment.Center) {
        Text(c.emoji,
            fontSize = (size.value * 0.55f).sp) }
}
