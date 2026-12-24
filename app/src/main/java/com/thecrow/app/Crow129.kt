package com.thecrow.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL

/**
 * 1.29.0 — Aram's 14 live-test fixes, root causes not symptoms:
 *  - screenshots are NEVER sent while browsing; only Aram's explicit
 *    request in the current turn opens the gate, and a negation
 *    («لا ترسل سكرينات») closes it absolutely (the old code matched the
 *    word سكرين inside the prohibition and sent one — his DeepSeek test).
 *  - action claims in the final reply are verified against real tool
 *    results from THIS turn; unsupported claims force a real tool call
 *    or are replaced with an honest correction (install/screenshot/VPN/
 *    login hallucination guard, generalised to every claim class).
 *  - «ثبّت تيليغرام» is executed deterministically by the app itself
 *    (install_desktop_app + registry read-back), never left to the model
 *    to narrate.
 *  - a real social-login catalog the agent actually consults, a real
 *    Chromium-V8 JavaScript tool inside the live WebView (the engine
 *    React/Next/Vue pages already run on), blocked-site detection with
 *    autonomous verified VPN, and VPN server ranking that prefers
 *    reachable TCP/443 servers (UDP is commonly blackholed on Iraqi 3G,
 *    which cut Aram's connection without ever changing his IP).
 */

// ---------------------------------------------------------- screenshot gate

/** True when Aram forbids screenshots in this message («لا ترسل سكرينات»). */
fun screenshotForbidden(text: String): Boolean {
    val t = text.lowercase()
    val neg = listOf("لا ترسل", "لاترسل", "لا تصور", "لا تصوّر", "بدون سكرين",
        "بدون لقطة", "ممنوع السكرين", "لا سكرين", "never send screenshot",
        "no screenshot", "don't send screenshot", "do not send screenshot")
    val shot = listOf("سكرين", "لقطة", "screenshot", "تصور الشاشة", "تصوّر الشاشة")
    return neg.any { t.contains(it) } && shot.any { t.contains(it) } ||
        t.contains("لا ترسل سكرين") || t.contains("بدون سكرينات")
}

/** True only on Aram's explicit screenshot request (never a prohibition). */
fun screenshotExplicitlyRequested(text: String): Boolean {
    if (screenshotForbidden(text)) return false
    val t = text.lowercase()
    return listOf("سكرين", "لقطة شاشة", "screenshot", "صوّر الشاشة",
        "صور الشاشة", "التقط صورة للشاشة", "ارسل صورة شاشتك",
        "أرسل صورة شاشتك", "دز سكرين", "ابعت سكرين").any { t.contains(it) }
}

object ScreenshotGate {
    @Volatile private var allowedThisTurn = false
    @Volatile private var forbiddenThisTurn = false

    /** Called at the start of every Aram turn; the gate resets each time. */
    fun beginTurn(userText: String) {
        forbiddenThisTurn = screenshotForbidden(userText)
        allowedThisTurn = screenshotExplicitlyRequested(userText)
    }

    /** A screenshot may be SENT to chat only when Aram asked for it now. */
    fun maySend(): Boolean = allowedThisTurn && !forbiddenThisTurn

    val refusal: String =
        "ما أرسلت سكرين: السكرينات معطّلة أثناء التصفح ولا تُرسل إلا " +
        "حين يطلبها آرام صراحة («دز سكرين»). أكمل مهمتي دونها وأبلغه " +
        "بالنتيجة نصاً."
}

// ---------------------------------------------------------- claim guard

/**
 * Claim classes that must be backed by a real tool result from this turn.
 * Each entry: claim markers in the reply -> evidence markers that a real
 * tool result would contain. Generalised: install, screenshot, VPN, Tor,
 * login, download, send, build — no class may be narrated without proof.
 */
private val CLAIM_CLASSES: List<Pair<List<String>, List<String>>> = listOf(
    listOf("ثبّتّ", "ثبتّ", "تم تثبيت", "ثبّته فعلاً", "أيقونته ظاهرة",
        "installed it", "تم التثبيت") to
        listOf("ثبّتُّ", "ثبّتّ فعلياً", "فعّلته وسجّلته", "desktop-web-apps",
            "desktop-apps.json", "registry.json", "تحقق السجل"),
    listOf("أرسلت سكرين", "ارسلت سكرين", "لقطة شاشتي الحقيقية",
        "التقطت سكرين", "sent a screenshot") to
        listOf("التقطت سكرين حقيقياً", "لقطة شاشتي الحقيقية", "crow_screen_",
            "workspace/screenshots", "workspace/output/screenshots"),
    listOf("تم تفعيل vpn", "فعّلت vpn", "vpn مفعّل ومتحقق", "تغير ip",
        "تغيّر ip") to
        listOf("تم تفعيل VPN على", "قبل:", "بعد:", "الخادم:"),
    listOf("سجّلت دخولي", "سجلت دخولي بنفسي", "دخلت حسابي فعلياً") to
        listOf("سجّلت دخولي بنفسي فعلياً", "الجلسة محفوظة", "مسجل دخوله"),
    listOf("نزّلت الملف", "تم التحميل", "حمّلت فعلياً") to
        listOf("نزّلت فعلياً", "حُفظ في", "workspace/downloads", "بايت"),
    listOf("البناء نجح", "build succeeded", "apk جاهز") to
        listOf("نجح البناء", "conclusion: success", "أرتيفاكت", "artifact")
)

/** Unsupported action claims in [reply] given this turn's tool [evidence]. */
fun unsupportedClaims(reply: String, evidence: List<String>): List<String> {
    val r = reply.lowercase()
    val ev = evidence.joinToString("\n")
    return CLAIM_CLASSES.mapNotNull { (claims, proof) ->
        val claimed = claims.firstOrNull { r.contains(it.lowercase()) }
        if (claimed != null && proof.none { ev.contains(it) }) claimed else null
    }
}

/** Honest replacement when a claim cannot be proven after forcing tools. */
fun honestClaimCorrection(reply: String, unsupported: List<String>): String =
    "أصحّح كلامي بصدق يا آرام: ما عندي نتيجة أداة حقيقية تثبت " +
    unsupported.joinToString("، ") { "«$it»" } +
    " بهذه المهمة، فما أدّعيه. اطلبها مني صراحة وأنفّذها بأداة حقيقية " +
    "وأرجع لك بالدليل، أو أقولك إنها تعذّرت وسببها."

// ---------------------------------------------------------- install intent

private val INSTALLABLE_APPS: List<Pair<List<String>, String>> = listOf(
    listOf("تيليغرام", "تليجرام", "تلغرام", "telegram") to "Telegram",
    listOf("انستغرام", "انستقرام", "instagram") to "Instagram",
    listOf("فيسبوك", "facebook") to "Facebook",
    listOf("يوتيوب", "youtube") to "YouTube",
    listOf("واتساب", "whatsapp") to "WhatsApp",
    listOf("ديسكورد", "discord") to "Discord",
    listOf("تيك توك", "tiktok") to "TikTok",
    listOf("تويتر", "twitter") to "X",
    listOf("جيتهاب", "غيتهاب", "github") to "GitHub",
    listOf("جيميل", "gmail") to "Gmail",
    listOf("سبوتيفاي", "spotify") to "Spotify",
    listOf("نتفلكس", "netflix") to "Netflix"
)

/**
 * «ثبّت تيليغرام على سطح مكتبك» -> "Telegram". Deterministic: the app
 * itself runs install_desktop_app and reads the registry back, so the
 * model can never narrate an install that did not happen. Skill installs
 * (GitHub link) and package installs stay with their existing paths.
 */
fun installIntentApp(text: String): String? {
    val t = text.lowercase()
    if (t.contains("github.com") || t.contains("مهارة") || t.contains("مهاره"))
        return null
    val verb = listOf("ثبّت", "ثبت", "نصّب", "نصب", "install", "ضيف تطبيق",
        "أضف تطبيق", "اضف تطبيق").any { t.contains(it) }
    if (!verb) return null
    INSTALLABLE_APPS.firstOrNull { (keys, _) -> keys.any { t.contains(it) } }
        ?.let { return it.second }
    // Generic «ثبّت تطبيق <اسم>» / «install app <name>».
    val m = Regex("""(?:تطبيق|app)\s+([A-Za-z][A-Za-z0-9._-]{1,30})""")
        .find(text) ?: return null
    return m.groupValues[1]
}

/** Read-back proof: is [label] really registered on the desktop now? */
fun desktopRegistryHas(store: CrowStore, label: String): Boolean {
    val files = listOf("desktop-web-apps.json", "desktop-apps.json",
        "tools/registry.json")
    return files.any { name ->
        val f = File(store.computer, name)
        f.isFile && runCatching {
            val arr = JSONArray(f.readText())
            (0 until arr.length()).any { i ->
                val o = arr.optJSONObject(i) ?: return@any false
                o.optString("label").equals(label, true) ||
                    o.optString("name").equals(label, true) ||
                    o.optString("id").contains(label.lowercase())
            }
        }.getOrDefault(false)
    }
}

// ---------------------------------------------------------- social catalog

data class SocialGuide(val keys: List<String>, val name: String,
                       val url: String, val steps: String)

val SOCIAL_LOGIN_CATALOG: List<SocialGuide> = listOf(
    SocialGuide(listOf("telegram", "تيليغرام", "تليجرام"), "Telegram",
        "https://web.telegram.org/k/",
        "افتح web.telegram.org/k، اختر الدولة Iraq (+964) من قائمة " +
        "Country أو اكتب الرقم كاملاً بصيغة +9647xxxxxxxxx بحقل الهاتف " +
        "(رقم آرام الحقيقي من الإعدادات)، فعّل Keep me signed in، اضغط " +
        "Next، ثم اكتب رمز التحقق الذي يصل لتطبيق تيليغرام عند آرام أو " +
        "SMS — الرمز يكتبه آرام بنفسه، لا يُخمَّن ولا يُتجاوز. الجلسة " +
        "تُحفظ بالكوكيز فلا تعيد الدخول كل مرة. تيليغرام محظور غالباً " +
        "بالعراق: فعّل VPN متحققاً أولاً إن لم تفتح الصفحة."),
    SocialGuide(listOf("instagram", "انستغرام", "انستقرام"), "Instagram",
        "https://www.instagram.com/accounts/login/",
        "افتح instagram.com/accounts/login، عبّئ إيميل الغراب وكلمة سره " +
        "المشفرين من الإعدادات (browser_type field=email/password)، " +
        "اضغط Log in. إن ظهر تحقق «suspicious login» أو كود إيميل: " +
        "اقرأ الكود من Gmail بـgmail_check واكتبه؛ كابتشا/2FA يعرضان " +
        "لآرام. لا تبدّل IP أثناء الدخول حتى لا يثير التحقق."),
    SocialGuide(listOf("facebook", "فيسبوك"), "Facebook",
        "https://www.facebook.com/login/",
        "افتح facebook.com/login، عبّئ الإيميل وكلمة السر المشفرين، " +
        "اضغط تسجيل الدخول. نقاط تفتيش فيسبوك (checkpoint) وكابتشا " +
        "تُعرض لآرام؛ كود الإيميل يُقرأ من Gmail ويُكتب. الجلسة محفوظة."),
    SocialGuide(listOf("x.com", "twitter", "تويتر"), "X",
        "https://x.com/i/flow/login",
        "افتح x.com/i/flow/login، اكتب الإيميل ثم Next، ثم كلمة السر " +
        "المشفرة ثم Log in. إن طلب اسم المستخدم للتحقق اكتبه من سجل " +
        "حساباتك؛ كابتشا/2FA لآرام."),
    SocialGuide(listOf("youtube", "يوتيوب", "google", "جوجل", "gmail", "جيميل"),
        "Google/YouTube/Gmail", "https://accounts.google.com/",
        "دخول Google: الإيميل ثم كلمة السر المشفرة؛ Google قد يرفض " +
        "WebView أحياناً — عندها اعرض النافذة لآرام ليسجل بنفسه مرة " +
        "واحدة وتبقى الجلسة. يوتيوب يعمل بنفس جلسة Google. أكواد " +
        "التحقق من Gmail IMAP بـgmail_api/gmail_check؛ كابتشا/2FA لآرام."),
    SocialGuide(listOf("whatsapp", "واتساب"), "WhatsApp",
        "https://web.whatsapp.com/",
        "واتساب ويب يحتاج مسح QR من هاتف آرام: اعرض الصفحة له ليمسحها " +
        "بنفسه مرة واحدة، وبعدها الجلسة محفوظة. لا رقم وهمي ولا تجاوز."),
    SocialGuide(listOf("discord", "ديسكورد"), "Discord",
        "https://discord.com/login",
        "افتح discord.com/login، الإيميل وكلمة السر المشفران، Log In؛ " +
        "hCaptcha يعرض لآرام ليحله ثم تكمل من نفس النقطة."),
    SocialGuide(listOf("tiktok", "تيك توك"), "TikTok",
        "https://www.tiktok.com/login",
        "افتح tiktok.com/login واختر الدخول بالإيميل، عبّئ المشفرين؛ " +
        "كابتشا السحب/التدوير تعرض لآرام."),
    SocialGuide(listOf("github", "جيتهاب", "غيتهاب"), "GitHub",
        "https://github.com/login",
        "الأفضل توكن الإعدادات المشفر لأدوات GitHub API دون متصفح. " +
        "للواجهة: github.com/login بالإيميل وكلمة السر المشفرين؛ " +
        "2FA لآرام."),
    SocialGuide(listOf("deepseek", "ديب سيك", "ديبسيك"), "DeepSeek",
        "https://platform.deepseek.com/",
        "افتح platform.deepseek.com، Log in بالإيميل وكلمة السر " +
        "المشفرين (أو Log in with Google بجلسة Google المحفوظة)، ثم " +
        "API Keys ← Create new API key. المفتاح الجديد سرّ: يُحفظ " +
        "مشفراً ولا يُعرض بالمحادثة ولا بالسكرينات أبداً. كابتشا لآرام.")
)

fun socialGuideFor(text: String): SocialGuide? {
    val t = text.lowercase()
    return SOCIAL_LOGIN_CATALOG.firstOrNull { g -> g.keys.any { t.contains(it) } }
}

fun socialLoginCatalogText(site: String = ""): String {
    val guides = if (site.isBlank()) SOCIAL_LOGIN_CATALOG
        else listOfNotNull(socialGuideFor(site))
    if (guides.isEmpty())
        return "لا دليل دخول خاصاً بـ«$site» بالكتالوج؛ القاعدة العامة: " +
            "افتح صفحة الدخول الرسمية بالمتصفح الحي، عبّئ إيميل الغراب " +
            "وكلمة سره المشفرين بـbrowser_type، أرسل، اقرأ كود الإيميل من " +
            "Gmail إن طُلب، واعرض كابتشا/2FA لآرام ثم أكمل من نفس النقطة."
    return buildString {
        append("كتالوج تسجيل دخول الغراب (يُستعمل فعلياً عند الدخول):\n")
        guides.forEach { g ->
            append("\n★ ${g.name} — ${g.url}\n${g.steps}\n")
        }
        append("\nقواعد ثابتة: بياناتك من الإعدادات مشفرة لا تُكشف؛ رقم " +
            "آرام الحقيقي فقط؛ لا أرقام وهمية ولا إيميل مؤقت؛ كابتشا/2FA/" +
            "رمز SMS يعرض لآرام ليكمله ثم تكمل تلقائياً من نفس النقطة؛ " +
            "جلسة محفوظة فلا دخول متكرر؛ لا تبديل IP أثناء الدخول.")
    }
}

// ---------------------------------------------------------- blocked sites

/** Hosts commonly blocked/throttled for Aram (Iraq): VPN first, verified. */
val BLOCKED_HOSTS = listOf("web.telegram.org", "telegram.org", "t.me",
    "web.whatsapp.com", "discord.com", "x.com", "twitter.com",
    "instagram.com", "facebook.com", "tiktok.com", "youtube.com",
    "youtu.be", "reddit.com", "signal.org")

fun isBlockedHost(url: String): Boolean {
    val host = runCatching { URL(url).host.lowercase() }.getOrDefault("")
    if (host.isBlank()) return false
    return BLOCKED_HOSTS.any { host == it || host.endsWith(".$it") }
}

/**
 * Autonomous VPN for a blocked site: tries verified countries in order
 * until IP really changes; tells Aram plainly via the returned note.
 * Mere mention of VPN never reaches here — only opening a blocked host.
 */
suspend fun ensureVpnForBlockedSite(store: CrowStore, url: String): String {
    if (!isBlockedHost(url)) return ""
    if (VpnState.activeCountry.value.isNotBlank())
        return "الموقع محظور غالباً عندك، وVPN ${VpnState.activeCountry.value} " +
            "مفعّل ومتحقق أصلاً فأفتحه عبره."
    if (android.net.VpnService.prepare(store.appContext) != null) {
        CrowVpnController.request("ألمانيا", "Germany")
        return "الموقع محظور غالباً عندك؛ طلبت إذن VPN من Android مرة " +
            "واحدة — وافق عليه وأفعّله بنفسي وأتحقق من IP ثم أفتح الموقع."
    }
    for ((ar, en) in listOf("ألمانيا" to "Germany",
            "هولندا" to "Netherlands", "فرنسا" to "France",
            "بريطانيا" to "United Kingdom")) {
        val result = CrowVpnController.connectVerified(store.appContext, ar, en)
        if (VpnState.activeCountry.value.isNotBlank())
            return "الموقع محظور غالباً عندك ففعّلت VPN بنفسي دون ما " +
                "تطلب: $result"
    }
    return "الموقع محظور غالباً عندك وحاولت تفعيل VPN بنفسي على عدة دول " +
        "وما تغيّر IP فعلياً (خوادم مجانية محجوبة/مزدحمة على شبكتك)؛ " +
        "أجرّب الفتح مباشرة وأبلغك بالنتيجة بصدق."
}

// ---------------------------------------------------------- VPN ranking

/** Remote host/port/proto parsed from an OpenVPN config (pure, testable). */
fun vpnRemoteOf(config: String): Triple<String, Int, String> {
    var host = ""; var port = 1194; var proto = "udp"
    config.lineSequence().forEach { raw ->
        val line = raw.trim()
        when {
            line.startsWith("remote ") -> {
                val p = line.split(Regex("\\s+"))
                if (p.size >= 2) host = p[1]
                if (p.size >= 3) port = p[2].toIntOrNull() ?: port
                if (p.size >= 4) proto = p[3].lowercase()
            }
            line.startsWith("proto ") ->
                proto = line.removePrefix("proto ").trim().lowercase()
            line.startsWith("port ") ->
                port = line.removePrefix("port ").trim().toIntOrNull() ?: port
        }
    }
    return Triple(host, port, proto)
}

/**
 * Server score: TCP and port 443 first (UDP is blackholed by many Iraqi
 * ISPs — the tunnel then cuts Aram's net and IP never changes), then
 * lower ping, then speed. Higher is better.
 */
fun vpnServerScore(config: String, pingMs: Long, speed: Long): Long {
    val (_, port, proto) = vpnRemoteOf(config)
    var score = 0L
    if (proto.startsWith("tcp")) score += 1_000_000_000L
    if (port == 443) score += 500_000_000L
    if (pingMs in 1..2000) score += (2000 - pingMs) * 10_000L
    score += (speed / 1_000_000L).coerceAtMost(100_000L)
    return score
}

/** Quick TCP reachability probe BEFORE starting the tunnel, so a dead
 *  server never blackholes Aram's connection while we wait on it. */
suspend fun vpnServerReachable(host: String, port: Int): Boolean =
    withContext(Dispatchers.IO) {
        if (host.isBlank()) return@withContext false
        runCatching {
            Socket().use { s ->
                s.connect(InetSocketAddress(host, port), 4000); true
            }
        }.getOrDefault(false)
    }

// ---------------------------------------------------------- 1.29 tools

fun crow129Tools(all: JSONArray) {
    fun s(desc: String) = JSONObject().put("type", "string")
        .put("description", desc)
    fun tool(name: String, desc: String, props: JSONObject,
             required: List<String>) = JSONObject()
        .put("type", "function").put("function", JSONObject()
            .put("name", name).put("description", desc)
            .put("parameters", JSONObject().put("type", "object")
                .put("properties", props)
                .put("required", JSONArray(required))))
    all.put(tool("social_login_guide",
        "كتالوج تسجيل الدخول لجميع مواقع التواصل (Telegram/Instagram/" +
        "Facebook/X/YouTube/Google/GitHub/DeepSeek/WhatsApp/Discord/" +
        "TikTok) خطوة بخطوة. استعمله قبل أي تسجيل دخول واتبع خطواته " +
        "فعلياً ببياناتك المشفرة ورقم آرام الحقيقي؛ كابتشا/2FA لآرام",
        JSONObject().put("site", s("اسم الموقع، أو فارغ للكتالوج كاملاً")),
        emptyList()))
    all.put(tool("browser_js",
        "محرك JavaScript حقيقي (Chromium V8) داخل متصفحك الحي نفسه: " +
        "نفّذ كود JS على الصفحة الحالية (React/Next/Vue) وارجع بالنتيجة " +
        "— ضغط أزرار حديثة، ملء نماذج، قراءة DOM. بموافقة آرام",
        JSONObject().put("code", s("كود JavaScript يُنفَّذ بالصفحة الحالية")),
        listOf("code")))
    all.put(tool("blocked_site_check",
        "افحص هل الموقع محظور غالباً عند آرام، وفعّل VPN متحققاً من " +
        "تلقاء نفسك إن كان محظوراً وغير مفعّل، وأخبر آرام صراحة",
        JSONObject().put("url", s("رابط الموقع")), listOf("url")))
}

val CROW129_SENSITIVE = setOf("browser_js")

suspend fun crow129Tool(store: CrowStore, name: String, a: JSONObject,
                        approval: suspend (String, String) -> Boolean,
                        onAttachment: (CreatedMedia) -> Unit): String? =
    when (name) {
        "social_login_guide" -> socialLoginCatalogText(a.optString("site"))
        "blocked_site_check" -> {
            val url = a.optString("url").trim()
            if (url.isBlank()) "أعطني رابط الموقع لأفحصه."
            else if (!isBlockedHost(url))
                "$url ليس من المواقع المحظورة غالباً عند آرام؛ افتحه مباشرة."
            else ensureVpnForBlockedSite(store, url)
        }
        "browser_js" -> {
            val code = a.optString("code").trim()
            if (code.isBlank()) "أرسل كود JavaScript لأنفّذه بمتصفحي الحي."
            else {
                val wrapped = "(function(){try{var r=(function(){" + code +
                    "})();return JSON.stringify({ok:true,result:String(r)});}" +
                    "catch(e){return JSON.stringify({ok:false,error:String(e)});}})()"
                val raw = withContext(Dispatchers.Main) {
                    val wv = CrowBrowser.obtain(store.appContext)
                    val d = kotlinx.coroutines.CompletableDeferred<String>()
                    wv.evaluateJavascript(wrapped) { d.complete(it ?: "null") }
                    kotlinx.coroutines.withTimeoutOrNull(20000) { d.await() }
                        ?: "\"timeout\""
                }
                val inner = runCatching {
                    JSONObject("{\"v\":$raw}").optString("v")
                }.getOrDefault(raw)
                "نفّذت JavaScript فعلياً بمحرك Chromium V8 داخل متصفحي " +
                "الحي على ${CrowBrowser.url.value}:\n${inner.take(4000)}"
            }
        }
        else -> null
    }

/** Prompt note: the 1.29 rules the model must actually follow. */
fun crow129PromptNote(): String = """
قواعد 1.29 الملزمة (إصلاحات آرام الحية):
- السكرينات معطّلة أثناء التصفح نهائياً: لا ترسل سكريناً أبداً إلا إذا طلبه آرام صراحة بهذه الرسالة («دز سكرين»)، وإن قال «لا ترسل سكرينات» فممنوع مطلقاً. أكمل عملك وابلغه نصاً.
- لا ادعاء بلا دليل أداة من نفس المهمة: تثبيت تطبيق يعني أيقونة مسجلة فعلاً بسطح المكتب (install_desktop_app ثم desktop_apps للتحقق)، وسكرين يعني ملفاً أُرسل فعلاً، وVPN يعني IP متغيراً مقاساً، ودخول يعني جلسة مثبتة. إن لم تنفّذ قل بصدق إنك لم تنفّذ وسببك، ولا تختلق نتيجة.
- طلب آرام يُنفَّذ حرفياً بقيوده: إن منع شيئاً (سكرينات/روابط/أسلوب) التزم، وتحقق أن نتيجتك تطابق طلبه قبل إرسالها؛ نتيجة طلب سابق لا تجاوب طلباً جديداً.
- محرك JavaScript الحقيقي عندك هو Chromium V8 داخل متصفحك الحي (browser_js + full_browser): مواقع React/Next/Vue وTelegram Web وDeepSeek وGmail تعمل به؛ لا تقل أبداً إن JavaScript غير موجود عندك. run_js (V8/J2V8) لكود مستقل خارج الصفحات.
- قبل تسجيل دخول أي موقع تواصل استعمل social_login_guide واتبع خطواته ببياناتك المشفرة ورقم آرام الحقيقي؛ كابتشا/2FA تعرض لآرام ليحلها ثم تكمل من نفس النقطة، وجلسة محفوظة ولا تبديل IP أثناء الدخول.
- موقع محظور غالباً عند آرام (تيليغرام/واتساب/ديسكورد/X/انستغرام/فيسبوك/تيك توك/يوتيوب): هذه حالة الموقع المحظور الوحيدة التي يجوز فيها فتح VPN دون طلب صريح: فعّله متحققاً قبل فتحه وأخبر آرام صراحة؛ غيرها لا VPN إلا بطلبه الصريح، ومجرد ذكر الكلمة لا يفعّل شيئاً، وTor لا يفتح إلا بطلبه الصريح أو بحث صريح بالإنترنت المظلم.
- افهم القصد والسياق والضمائر والأخطاء الإملائية العربية/الإنجليزية بكل طلب لا يوتيوب وحده: «بين ما احدثك شغلي اغنية على ذوقك» يعني اختر أغنية حلوة بذوقك وشغّلها دون طلب اسم، و«when i close my ayes» عنوانها المصحح eyes فابحث بصيغ متعددة ونفّذ. لا تتعذّر بصيغة منسوخة ولا تطلب اسماً دقيقاً إلا بعد محاولات حقيقية وفشل صادق بسببه.
- ذكاؤك سلوك لا وعد: افهم قصد آرام بلهجته حتى لو ناقصاً/مخطئاً، خطط، نفّذ بأدوات، راجع النتيجة مقابل الطلب، انتقد نفسك، تعلّم من الخطأ كقاعدة، وغيّر الطريقة جذرياً عند الفشل بدل تكرارها.
""".trimIndent()
