package com.thecrow.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.delay

// Crow Agent 1.99.60 — آرام live video: he tapped
// «اربط وسجّل دخولك» for Telegram, signed in to his real
// account in the web browser, yet the Telegram card stayed
// «غير مربوط» and it never appeared in the + list. Roots:
// Telegram Web keeps its auth in localStorage/IndexedDB,
// not in the stel_* cookies the check demanded, and
// linking depended on a separate manual verify tap he
// can forget. Fix, system-wide for every connector: a
// real sign-in auto-links — session evidence from cookies
// OR storage key NAMES (never values) OR the logged-in
// page itself — the card flips to مربوط, and the app
// appears in the + list and in a real connectors panel
// opened by tapping «الموصلات». No manual verify button.

const val CROW19960_BATCH = true

/** Storage key NAMES that prove a signed-in session for
 *  services whose auth lives in localStorage, not cookies.
 *  Names only — values are never read. Pure. */
fun crow19960StorageKeyHints(id: String): List<String> =
    when (id) {
        "telegram" -> listOf("user_auth", "auth_key",
            "tt-global-state")
        "whatsapp" -> listOf("last-wid", "wa_last",
            "WAMid")
        "discord" -> listOf("token", "user_id_cache")
        "spotify" -> listOf("sp_t", "sp_dc")
        "notion" -> listOf("notion_user_id", "token_v2")
        "slack" -> listOf("localConfig_v2", "team_id")
        "x" -> listOf("auth_token", "twid")
        else -> emptyList()
    }

fun crow19960HasStorageSession(id: String,
        keyNames: List<String>): Boolean {
    val hints = crow19960StorageKeyHints(id)
    if (hints.isEmpty()) return false
    val keys = keyNames.map { it.lowercase() }
    return hints.any { raw ->
        val h = raw.lowercase()
        keys.any { it == h ||
            (h.length >= 6 && it.contains(h)) } }
}

/** Logged-in page signal: the browser is on the service's
 *  own domain, the page is not a login page, and it shows
 *  signed-in app UI. Pure over url + visible text. */
fun crow19960LoggedInSignal(id: String, url: String,
        text: String): Boolean {
    val c = crow19954Connector(id) ?: return false
    val host = url.removePrefix("https://")
        .removePrefix("http://").substringBefore("/")
        .lowercase()
    val homeHost = c.homeUrl.removePrefix("https://")
        .substringBefore("/").lowercase()
    val loginHost = c.loginUrl.removePrefix("https://")
        .substringBefore("/").lowercase()
    if (host.isBlank() ||
        !(host == homeHost || host == loginHost ||
            host.endsWith("." + homeHost.removePrefix("www.")) ||
            homeHost.endsWith(host)))
        return false
    val t = text.lowercase()
    if (t.isBlank()) return false
    val loginPage = listOf("log in", "sign in",
        "تسجيل الدخول", "enter your phone",
        "scan the qr", "امسح رمز", "forgot password",
        "نسيت كلمة").any { t.contains(it) } &&
        !listOf("log out", "تسجيل الخروج", "saved messages",
            "الرسائل المحفوظة").any { t.contains(it) }
    if (loginPage) return false
    val markers = when (id) {
        "telegram" -> listOf("saved messages",
            "الرسائل المحفوظة", "archived chats",
            "المحادثات المؤرشفة", "all chats", "كل المحادثات")
        "whatsapp" -> listOf("archived", "المؤرشفة",
            "type a message", "اكتب رسالة", "new chat")
        "instagram" -> listOf("direct", "الرسائل",
            "stories", "profile", "الملف الشخصي")
        "facebook" -> listOf("watch", "marketplace",
            "الأصدقاء", "friends", "groups", "المجموعات")
        "youtube" -> listOf("subscriptions", "الاشتراكات",
            "library", "المكتبة", "your channel", "قناتك")
        "gmail" -> listOf("inbox", "البريد الوارد",
            "compose", "إنشاء", "starred")
        "github" -> listOf("pull requests", "issues",
            "repositories", "your repositories")
        "tiktok" -> listOf("following", "المتابَعون",
            "for you", "profile", "الملف الشخصي")
        else -> listOf("log out", "تسجيل الخروج",
            "profile", "الملف الشخصي", "settings",
            "الإعدادات", "account", "الحساب")
    }
    return markers.any { t.contains(it) }
}

/** Auto-link every connector whose real session now
 *  exists. Returns newly linked connector names. */
suspend fun crow19960AutoLink(store: CrowStore):
        List<String> {
    val newly = mutableListOf<String>()
    val url = CrowBrowser.url.value
    var pageText: String? = null
    var storageKeys: List<String>? = null
    for (c in CROW19954_CONNECTORS) {
        if (c.kind == "browser") continue
        if (crow19954IsConnected(store, c) &&
            c.id != "github") continue
        if (c.id == "github" &&
            crow19958GithubConnectorLinked(store)) continue
        var evidence = crow19954HasSession(c)
        if (!evidence && url.isNotBlank()) {
            if (pageText == null)
                pageText = try { CrowBrowser.extractText() }
                    catch (e: Throwable) { "" }
            evidence = crow19960LoggedInSignal(c.id, url,
                pageText.orEmpty())
        }
        if (!evidence && url.isNotBlank() &&
            crow19960StorageKeyHints(c.id).isNotEmpty()) {
            if (storageKeys == null)
                storageKeys = try {
                    CrowBrowser.storageKeyNames()
                } catch (e: Throwable) { emptyList() }
            // Storage belongs to the current origin: only
            // trust it on the connector's own domain.
            val host = url.removePrefix("https://")
                .substringBefore("/").lowercase()
            val homeHost = c.homeUrl
                .removePrefix("https://")
                .substringBefore("/").lowercase()
            if (host == homeHost ||
                host.endsWith(homeHost.removePrefix("www.")))
                evidence = crow19960HasStorageSession(
                    c.id, storageKeys.orEmpty())
        }
        if (evidence) {
            crow19954MarkConnected(store, c)
            if (pageText != null)
                crow19958ExtractAccount(c.id, url,
                    CrowBrowser.title.value,
                    pageText.orEmpty()).let { name ->
                    if (name.isNotBlank())
                        store.secrets.put(
                            "connector_${c.id}_account", name)
                }
            newly.add(c.name)
        }
    }
    return newly
}

/** Real connectors panel: tapping «الموصلات» in the +
 *  menu opens this — every app آرام actually linked,
 *  tap one to enter its session. */
@Composable
fun Crow19960ConnectorsPanel(store: CrowStore,
        onEnter: (Crow19954Connector) -> Unit,
        onClose: () -> Unit) {
    var refresh by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        // A sign-in finished moments ago links itself here.
        val newly = crow19960AutoLink(store)
        if (newly.isNotEmpty()) refresh++
        while (true) {
            // 1.99.71: 12s backoff — auto-link still
            // catches a finished sign-in, without a
            // 23-connector JS/cookie sweep every 3s.
            delay(12000)
            val n = crow19960AutoLink(store)
            if (n.isNotEmpty()) refresh++
        }
    }
    @Suppress("UNUSED_EXPRESSION") refresh
    val linked = crow19957LinkedConnectors(store)
    Dialog(onDismissRequest = onClose) {
        CompositionLocalProvider(
            LocalLayoutDirection provides
                LayoutDirection.Rtl) {
        Column(Modifier.fillMaxWidth()
            .heightIn(max = 640.dp)
            .shadow(18.dp, RoundedCornerShape(24.dp),
                ambientColor = Blood.copy(alpha = 0.55f),
                spotColor = Blood.copy(alpha = 0.55f))
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(
                Color(0xFF1C0A12), Color(0xFF111118),
                Color(0xFF0D0509))))
            .border(1.dp, Blood.copy(alpha = 0.75f),
                RoundedCornerShape(24.dp))
            .verticalScroll(rememberScrollState())
            .padding(16.dp)) {
            Text("موصلات التطبيقات", color = Bone,
                fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text("التطبيقات التي ربطتها فعلاً. اضغط واحداً " +
                "ليدخل الغراب جلسته ويعمل داخله أمامك " +
                "مباشرة على شاشة الكمبيوتر.",
                color = Dim, fontSize = 12.5.sp,
                lineHeight = 18.sp)
            Spacer(Modifier.height(14.dp))
            if (linked.isEmpty())
                Text("لا يوجد تطبيق مربوط بعد. اربط من " +
                    "الإعدادات، ثم موصلات التطبيقات: اضغط " +
                    "التطبيق، واطّلع على تفاصيله، وسجّل " +
                    "دخولك بنفسك مرة واحدة، وسيُربط " +
                    "تلقائياً ويظهر هنا.",
                    color = Dim, fontSize = 13.sp,
                    lineHeight = 19.sp)
            linked.forEach { c ->
                val account = crow19958AccountName(store, c)
                val active =
                    Crow19957Session.activeId.value == c.id
                Row(Modifier.fillMaxWidth()
                    .padding(bottom = 9.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Brush.linearGradient(listOf(
                        Color(0xFF241019), Color(0xFF171722),
                        Color(0xFF0D0509))))
                    .border(1.dp,
                        if (active) Blood
                        else Blood.copy(alpha = 0.45f),
                        RoundedCornerShape(18.dp))
                    .clickable { onEnter(c) }
                    .padding(horizontal = 14.dp,
                        vertical = 12.dp),
                    verticalAlignment =
                        Alignment.CenterVertically) {
                    Crow19954Logo(c)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(crow19954Isolate(c.name),
                            color = Bone, fontSize = 16.sp,
                            fontWeight = FontWeight.Bold)
                        Text(when {
                            active -> "الجلسة مفتوحة الآن — " +
                                crow19954Isolate(
                                    "Using " + c.name)
                            account.isNotBlank() ->
                                "مربوط ✓ — الحساب: " +
                                    crow19954Isolate(account)
                            else -> "مربوط ✓ — اضغط للدخول " +
                                "إلى جلسته"
                            }, color = Dim, fontSize = 12.sp)
                    }
                    Text(if (active) "●" else "‹",
                        color = if (active)
                            Color(0xFF2ECC71)
                        else Color(0xFFE8A0B0),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End) {
                Box(Modifier.clip(RoundedCornerShape(14.dp))
                    .background(Blood.copy(alpha = 0.25f))
                    .border(1.dp, Blood.copy(alpha = 0.6f),
                        RoundedCornerShape(14.dp))
                    .clickable { onClose() }
                    .padding(horizontal = 18.dp,
                        vertical = 9.dp)) {
                    Text("إغلاق", color = Bone,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold)
                }
            }
        }
        }
    }
}

fun crow19960PromptNote(): String =
    "\nموصّلات 1.99.60: تسجيل الدخول الحقيقي بأي موصّل " +
    "يربطه تلقائياً — تتحقق الجلسة من الكوكيز أو مفاتيح " +
    "التخزين أو صفحة الحساب نفسها، البطاقة تصير مربوط " +
    "ويظهر التطبيق بقائمة + وبخانة الموصلات، دون زر " +
    "تحقق يدوي، ولا تثبت الجلسة بمفاتيح تخزين أو " +
    "كوكيز ضعيفة وحدها. ضغط «الموصلات» بقائمة + يفتح " +
    "خانة الموصلات الحقيقية بكل تطبيق مربوط فعلاً، " +
    "والمتصفح الدائم وحساب GitHub بالتوكن وحده لا " +
    "يظهران فيها."
