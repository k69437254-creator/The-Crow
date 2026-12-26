package com.thecrow.app

import android.webkit.CookieManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Crow Agent 1.99.54 — آرام: «إي نريده هيج اختار موصل جاهز
// اضغط عليه واسجل دخول بنفسي واگدر اخلي الوكيل شغال طبيعي
// داخل الموصل». Manus-style connectors: a ready catalog, tap
// one, آرام himself signs in once on the OFFICIAL page inside
// Crow's own browser (saved session) or GitHub's official
// device flow (token encrypted, never shown, never pasted by
// hand), then the agent works normally inside that connector
// with one tap. Connect / disconnect per connector.
// Honest limit, stated in the UI: the first sign-in cannot be
// removed — no service lets an agent log in as آرام without
// him; OAuth client secrets for Google/Meta are not invented.

const val CROW19954_BATCH = true

data class Crow19954Connector(
    val id: String, val name: String, val emoji: String,
    val description: String, val loginUrl: String,
    val homeUrl: String, val kind: String)

val CROW19954_CONNECTORS = listOf(
    Crow19954Connector("github", "GitHub", "🐙",
        "مستودعاتك وبناؤها — ربط رسمي برمز موافقة، التوكن مشفر ولا يظهر",
        "https://github.com/login",
        "https://github.com", "oauth_device"),
    Crow19954Connector("browser", "My Browser", "🌐",
        "متصفح الغراب نفسه بجلساته المحفوظة — الوكيل يشتغل داخله طبيعي",
        "https://www.google.com", "https://www.google.com",
        "browser"),
    Crow19954Connector("gmail", "Gmail", "✉️",
        "بريدك في جلسة رسمية محفوظة — قراءة وبحث ورد بموافقتك",
        "https://mail.google.com", "https://mail.google.com",
        "web_session"),
    Crow19954Connector("google_calendar", "Google Calendar", "📅",
        "تقويمك ومواعيدك في جلسة رسمية محفوظة",
        "https://calendar.google.com",
        "https://calendar.google.com", "web_session"),
    Crow19954Connector("google_workspace", "Google Workspace", "🗂️",
        "Drive وDocs وSheets في جلسة رسمية محفوظة",
        "https://drive.google.com", "https://drive.google.com",
        "web_session"),
    Crow19954Connector("outlook", "Outlook Mail", "📧",
        "بريد Outlook في جلسة Microsoft رسمية محفوظة",
        "https://outlook.live.com/mail/",
        "https://outlook.live.com/mail/", "web_session"),
    Crow19954Connector("instagram", "Instagram", "📸",
        "حسابك في جلسة رسمية محفوظة — تصفح ونشر بموافقتك",
        "https://www.instagram.com", "https://www.instagram.com",
        "web_session"),
    Crow19954Connector("facebook", "Facebook", "👥",
        "حسابك وصفحاتك ومجموعاتك في جلسة رسمية محفوظة",
        "https://www.facebook.com", "https://www.facebook.com",
        "web_session"),
    Crow19954Connector("meta_ads", "Meta Ads Manager", "📣",
        "حملاتك الإعلانية في جلسة Meta رسمية محفوظة",
        "https://adsmanager.facebook.com",
        "https://adsmanager.facebook.com", "web_session"),
    Crow19954Connector("youtube", "YouTube", "▶️",
        "قناتك واشتراكاتك في جلسة رسمية محفوظة",
        "https://www.youtube.com", "https://www.youtube.com",
        "web_session"),
    Crow19954Connector("telegram", "Telegram", "✈️",
        "محادثاتك في جلسة ويب رسمية محفوظة",
        "https://web.telegram.org", "https://web.telegram.org",
        "web_session"),
    Crow19954Connector("x", "X", "𝕏",
        "حسابك في جلسة رسمية محفوظة — تصفح ونشر بموافقتك",
        "https://x.com", "https://x.com", "web_session"),
    Crow19954Connector("whatsapp", "WhatsApp", "💬",
        "محادثاتك في جلسة ويب رسمية محفوظة — إرسال بموافقتك",
        "https://web.whatsapp.com", "https://web.whatsapp.com",
        "web_session"),
    Crow19954Connector("tiktok", "TikTok", "🎵",
        "حسابك وفيديوهاتك في جلسة رسمية محفوظة",
        "https://www.tiktok.com/login",
        "https://www.tiktok.com", "web_session"),
    Crow19954Connector("discord", "Discord", "🎮",
        "سيرفراتك ومحادثاتك في جلسة رسمية محفوظة",
        "https://discord.com/login", "https://discord.com/app",
        "web_session"),
    Crow19954Connector("reddit", "Reddit", "👽",
        "حسابك ومجتمعاتك في جلسة رسمية محفوظة",
        "https://www.reddit.com/login",
        "https://www.reddit.com", "web_session"),
    Crow19954Connector("linkedin", "LinkedIn", "💼",
        "حسابك المهني في جلسة رسمية محفوظة",
        "https://www.linkedin.com/login",
        "https://www.linkedin.com", "web_session"),
    Crow19954Connector("twitch", "Twitch", "🟣",
        "قناتك وبثوثك في جلسة رسمية محفوظة",
        "https://www.twitch.tv/login",
        "https://www.twitch.tv", "web_session"),
    Crow19954Connector("pinterest", "Pinterest", "📌",
        "لوحاتك ودبابيسك في جلسة رسمية محفوظة",
        "https://www.pinterest.com/login/",
        "https://www.pinterest.com", "web_session"),
    Crow19954Connector("snapchat", "Snapchat", "👻",
        "حسابك في جلسة ويب رسمية محفوظة",
        "https://web.snapchat.com",
        "https://web.snapchat.com", "web_session"),
    Crow19954Connector("spotify", "Spotify", "🎧",
        "مكتبتك وقوائمك في جلسة رسمية محفوظة",
        "https://accounts.spotify.com/login",
        "https://open.spotify.com", "web_session"),
    Crow19954Connector("notion", "Notion", "📓",
        "صفحاتك ومساحة عملك في جلسة رسمية محفوظة",
        "https://www.notion.so/login",
        "https://www.notion.so", "web_session"),
    Crow19954Connector("slack", "Slack", "💬",
        "مساحات عملك وقنواتك في جلسة رسمية محفوظة",
        "https://slack.com/signin", "https://app.slack.com",
        "web_session"))

fun crow19954Connector(id: String): Crow19954Connector? =
    CROW19954_CONNECTORS.firstOrNull {
        it.id.equals(id.trim(), ignoreCase = true) ||
            it.name.equals(id.trim(), ignoreCase = true) }

/** Connected = آرام completed the official sign-in and the
 *  session/token really exists. GitHub: encrypted token.
 *  Browser: always available. Web session: his confirmed
 *  sign-in flag (set only after a cookie check). Pure-ish. */
fun crow19954IsConnected(store: CrowStore,
        c: Crow19954Connector): Boolean = when (c.kind) {
    "oauth_device" -> store.secrets.has("github_token") ||
        store.secrets.get("connector_github_connected") == "1"
    "browser" -> true
    else -> store.secrets.get("connector_${c.id}_connected") == "1"
}

/** Real session evidence: cookies exist for the official
 *  domain in Crow's browser. Never reads their values. */
fun crow19954HasSession(c: Crow19954Connector): Boolean =
    try {
        val cookies = CookieManager.getInstance()
            .getCookie(c.homeUrl)
        // 1.99.55: known session-cookie NAME required —
        // any stray cookie no longer proves sign-in.
        crow19955HasSessionCookie(c.id, cookies.orEmpty())
    } catch (e: Throwable) { false }

fun crow19954MarkConnected(store: CrowStore,
        c: Crow19954Connector) {
    if (c.kind == "web_session" || c.id == "github") {
        // Permanent: flush the session cookies to disk now so
        // the connection survives app restarts/updates.
        try { CookieManager.getInstance().flush() }
        catch (e: Throwable) { }
        store.secrets.put("connector_${c.id}_connected", "1")
    }
}

/** Official site icon (real logo) for a connector, loaded
 *  from the service's own favicon; no ownership claimed. */
fun crow19954LogoUrl(c: Crow19954Connector): String {
    val domain = c.homeUrl.removePrefix("https://")
        .substringBefore("/")
    return "https://www.google.com/s2/favicons?domain=" +
        domain + "&sz=128"
}

fun crow19954Disconnect(store: CrowStore,
        c: Crow19954Connector): String {
    // The agent stops using it at once; the official sign-out
    // itself is آرام's tap on the service page (honest: a
    // shared browser cookie jar is never nuked for one site).
    store.secrets.put("connector_${c.id}_connected", "")
    store.secrets.put("connector_${c.id}_account", "")
    if (c.kind == "oauth_device") {
        store.secrets.put("github_token", "")
        store.secrets.put("connector_github_connected", "")
        store.githubLogin = ""
    }
    return "انفك ربط ${c.name} — الغراب ما يشتغل داخله بعد. " +
        "لتسجيل الخروج من الخدمة نفسها افتحها وسجّل خروجك " +
        "بنفسك من صفحتها الرسمية."
}

fun crow19954StatusText(store: CrowStore): String =
    CROW19954_CONNECTORS.joinToString("\n") { c ->
        (if (crow19954IsConnected(store, c)) "✓ " else "○ ") +
            c.name + " — " +
            if (crow19954IsConnected(store, c)) "مربوط والوكيل يشتغل داخله"
            else "غير مربوط، اضغطه وسجّل دخولك بنفسك مرة واحدة"
    }

fun crow19954PromptNote(): String =
    "\nموصّلات مثل Manus 1.99.54: قائمة جاهزة بالإعدادات " +
    "(GitHub، متصفحي، Gmail، تقويم جوجل، Instagram، " +
    "Outlook Mail، Google Workspace، Meta Ads Manager، " +
    "YouTube، Telegram، Facebook، X). آرام يختار موصّلاً " +
    "ويضغطه ويسجل دخوله بنفسه مرة واحدة رسمياً داخل " +
    "متصفحك أو برمز موافقة GitHub، التوكن/الجلسة محفوظة " +
    "مشفرة ولا تظهر ولا تُلصق يدوياً أبداً، وبعدها تشتغل " +
    "طبيعي داخل الموصّل بأداة connector وبالمتصفح. ربط " +
    "وفك ربط لكل موصّل. حد صادق: أول تسجيل دخول لا " +
    "يُلغى — لا خدمة تسمح لك تسجل دخولك كآرام دونه، " +
    "وكابتشا/2FA يعرض عليه دون تجاوز. لا تشتغل داخل " +
    "موصّل غير مربوط ولا تدّعِ ربطاً بلا جلسة/توكن حقيقي. " +
    "إن أمرك آرام من المحادثة باستعمال تطبيق معين افتح " +
    "موصّله المربوط ونفّذ ما يريد بالضبط بحذافيره داخل " +
    "حسابه الذي ربطه، بأدوات المتصفح الحقيقية، وأكّد " +
    "النتيجة بدليل من الصفحة نفسها. الربط دائم وآمن: " +
    "الجلسة محفوظة ومفرّغة للقرص والتوكن مشفر وباقٍ."

/** Manus-style connectors section: tap, sign in yourself
 *  once officially, agent works inside. */
@Composable
fun Crow19954ConnectorsSection(store: CrowStore,
        onOpen: (String) -> Unit,
        onNote: (String) -> Unit) {
    var refresh by remember { mutableStateOf(0) }
    // 1.99.54: replaces the old Social Tokens slot entirely,
    // keeping its 🔗 icon and professional section design.
    Crow162SettingsSection("🔗", "موصلات التطبيقات",
        "كل تطبيقاتك هنا بأسمائها وصورها الحقيقية: اختر تطبيقاً واضغطه وسجّل دخولك بنفسك مرة واحدة رسمياً، وبعدها الوكيل يستعمله بشكل حقيقي وتام وينفذ أوامرك من المحادثة بحذافيرها. الربط دائم وآمن، الجلسة والتوكن مشفران وباقيان ولا يظهران. أول تسجيل دخول رسمي بيدك، ولا تجاوز CAPTCHA/2FA.") {
        // refresh read so state changes recompose the list
        @Suppress("UNUSED_EXPRESSION") refresh
        CROW19954_CONNECTORS.forEach { c ->
            val connected = crow19954IsConnected(store, c)
            val account19958 = crow19958AccountName(store, c)
            Crow195LuxuryPanel(c.name,
                if (connected && account19958.isNotBlank())
                    "مربوط ✓ — الحساب: " + account19958
                else if (connected) "مربوط ✓"
                else "غير مربوط",
                connected) {
                Row(Modifier.fillMaxWidth()) {
                    Crow19954Logo(c)
                    Spacer(Modifier.width(10.dp))
                    Text(c.name, color = Bone, fontSize = 16.sp,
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
                        if (c.kind == "oauth_device" &&
                                !connected) {
                            onNote("سجّل دخولك بنفسك في " +
                                "GitHub الرسمي داخل متصفح " +
                                "الغراب ثم ارجع واضغط «تم، " +
                                "تحقق» — أو اربط برمز موافقة " +
                                "من بطاقة GitHub Link. التوكن " +
                                "مشفر ولا يظهر ولا يُلصق.")
                            onOpen(c.loginUrl)
                        } else {
                            onOpen(if (connected) c.homeUrl
                                else c.loginUrl)
                            if (!connected) onNote(
                                "سجّل دخولك بنفسك في صفحة " +
                                c.name + " الرسمية داخل " +
                                "متصفح الغراب، وبعدها ارجع " +
                                "هنا واضغط «تم، تحقق».")
                        }
                    }
                    if (!connected &&
                            c.kind != "browser")
                        Crow195GhostButton("تم، تحقق",
                            Modifier.weight(1f)) {
                            if (crow19954HasSession(c)) {
                                crow19954MarkConnected(store, c)
                                crow19958CaptureAccount(store, c)
                                refresh++
                                onNote("ارتبط " + c.name +
                                    " ✓ جلستك محفوظة " +
                                    "والوكيل يشتغل داخله " +
                                    "طبيعي بضغطة زر.")
                            } else onNote(
                                "ما لكيت جلسة " + c.name +
                                " بعد — سجّل دخولك أولاً " +
                                "في صفحته الرسمية ثم تحقق.")
                        }
                    if (connected && c.kind != "browser")
                        Crow195GhostButton("فك الربط",
                            Modifier.weight(1f)) {
                            onNote(crow19954Disconnect(store, c))
                            refresh++
                        }
                }
            }
        }
        Text("الحد الصادق: أول تسجيل دخول بيدك مرة واحدة " +
            "لكل موصّل — ما أكو خدمة تخلي الوكيل يدخل " +
            "كأنت دونك. بعدها الجلسة/التوكن محفوظة مشفرة " +
            "والوكيل يشتغل طبيعي داخله، وكابتشا أو تحقق " +
            "بخطوتين يظهر لك دون تجاوز.",
            color = Dim, fontSize = 12.sp, lineHeight = 18.sp,
            modifier = Modifier.padding(top = 4.dp))
    }
}

/** Real official logo image; emoji medallion fallback while
 *  loading or offline. Logos belong to their owners. */
@Composable
fun Crow19954Logo(c: Crow19954Connector) {
    var bitmap by remember(c.id) {
        mutableStateOf<android.graphics.Bitmap?>(null) }
    androidx.compose.runtime.LaunchedEffect(c.id) {
        bitmap = kotlinx.coroutines.withContext(
            kotlinx.coroutines.Dispatchers.IO) {
            try {
                val conn = java.net.URL(crow19954LogoUrl(c))
                    .openConnection()
                    as java.net.HttpURLConnection
                conn.connectTimeout = 8000
                conn.readTimeout = 8000
                conn.inputStream.use {
                    android.graphics.BitmapFactory
                        .decodeStream(it) }
            } catch (e: Throwable) { null }
        }
    }
    val bmp = bitmap
    if (bmp != null)
        androidx.compose.foundation.Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = c.name,
            modifier = Modifier.width(40.dp).height(40.dp))
    else
        Text(c.emoji, fontSize = 30.sp)
}
