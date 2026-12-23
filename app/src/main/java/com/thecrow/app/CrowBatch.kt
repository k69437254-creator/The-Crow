package com.thecrow.app

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.torproject.jni.TorService
import java.io.File
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.Socket
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.ZipInputStream

// ---------- VPN intent: card only on explicit activation ----------
data class VpnIntent(val action: String, val countryAr: String = "", val countryEn: String = "")

private fun normalizeArabic(text: String): String = text.lowercase()
    .replace(Regex("[ً-ٰٟ]"), "") // تشكيل
    .replace("ـ", "")
    .replace('إ', 'ا').replace('أ', 'ا').replace('آ', 'ا')
    .replace('ى', 'ي').replace('ة', 'ه')

/**
 * قصد VPN صارم: مجرد ذكر VPN لا يفتح بطاقة ولا يفعّل شيئاً.
 * - «شنو رأيك بالـvpn؟» / «هل vpn يعمل فعلياً؟» / «شلون اتصل بالـvpn؟» = null
 *   (كلمة «فعلياً» لا تُقرأ أمر «فعّل» بعد اليوم).
 * - التفعيل يحتاج فعل أمر صريحاً كلمةً مستقلة: فعّل/شغّل/اتصل/بدّل/غيّر
 *   مع vpn أو دولة مسماة، وبلا صيغة استفهام/شرح.
 * - الإلغاء والفحص الصريحان يعملان مباشرة دون بطاقة.
 */
fun parseVpnIntent(text: String): VpnIntent? {
    val t = normalizeArabic(text)
    val mentionsVpn = Regex("(?<![a-z])vpn(?![a-z])").containsMatchIn(t) ||
        t.contains("في بي ان") || t.contains("في بي إن")
    if (!mentionsVpn) return null
    val country = vpnCountryPair(text)
    fun word(vararg words: String): Boolean = words.any { w ->
        Regex("(?<![\\p{L}])" + Regex.escape(w) + "(?![\\p{L}])")
            .containsMatchIn(t)
    }
    // إلغاء مباشر أولاً حتى لو وردت كلمات أخرى.
    if (word("الغ", "الغي", "الغاء", "وقف", "اوقف", "اطفي", "طفي", "اطفئ", "افصل",
            "stop", "cancel", "disconnect", "turn off"))
        return VpnIntent("stop")
    val question = word("شنو", "هل", "شلون", "كيف", "ليش", "لماذا",
        "رايك", "رأيك", "يعني", "ما هو", "شنهي") ||
        t.contains("؟") && word("شنو", "هل", "شلون", "كيف")
    if (word("تحقق", "تاكد", "فحص", "check") ||
        (word("ip") && word("شنو", "تحقق", "تاكد", "فحص", "check", "اعرض")))
        return VpnIntent("check")
    if (question) return null // سؤال/شرح عن VPN: يذهب للوكيل طبيعياً
    val activate = word("فعل", "شغل", "اتصل", "بدل", "غير", "حول",
        "activate", "connect", "start", "switch", "change") ||
        t.contains("turn on")
    if (!activate) return null
    return VpnIntent("activate", country?.first ?: "", country?.second ?: "")
}

data class TorIntent(val action: String)

/**
 * قصد Tor صارم مثل VPN: مجرد ذكر Tor/تور بالكلام لا يفتح واجهة ولا
 * يفعّل شيئاً. الواجهة فقط عند أمر صريح «فعّل Tor»/«شغّل تور»؛ الإلغاء
 * والفحص الصريحان يعملان مباشرة دون واجهة، والسؤال يذهب للوكيل طبيعياً.
 */
fun parseTorIntent(text: String): TorIntent? {
    val t = normalizeArabic(text)
    val mentionsTor = Regex("(?<![a-z])tor(?![a-z])").containsMatchIn(t) ||
        t.contains("تور")
    if (!mentionsTor) return null
    fun word(vararg words: String): Boolean = words.any { w ->
        Regex("(?<![\\p{L}])" + Regex.escape(w) + "(?![\\p{L}])")
            .containsMatchIn(t)
    }
    if (word("الغ", "الغي", "الغاء", "وقف", "اوقف", "اطفي", "طفي", "اطفئ", "افصل",
            "stop", "cancel", "disconnect", "turn off"))
        return TorIntent("stop")
    if (word("تحقق", "تاكد", "فحص", "check")) return TorIntent("check")
    val question = word("شنو", "هل", "شلون", "كيف", "ليش", "لماذا",
        "رايك", "يعني", "ما هو", "شنهي")
    if (question) return null
    val activate = word("فعل", "شغل", "اتصل", "activate", "connect",
        "start") || t.contains("turn on")
    if (!activate) return null
    return TorIntent("activate")
}

/** طلب بحث عميق صريح (لا سؤال عنه): يفعّل Tor تلقائياً قبل البحث. */
fun isDeepSearchRequest(text: String): Boolean {
    val t = normalizeArabic(text)
    val deep = listOf("بحث عميق", "بحثا عميقا", "ابحث بعمق", "ابحث بحث عميق",
        "deep search", "deep research").any { t.contains(it) }
    if (!deep) return false
    val questionOnly = listOf("شنو", "ما هو", "شلون", "كيف", "ليش", "لماذا",
        "يعني").any { t.contains(it) } &&
        listOf("ابحث", "بحث عن", "دور", "فتش", "search").none { t.contains(it) }
    return !questionOnly
}

/**
 * شريط الأعلى الصريح: «الوكيل يستخدم Tor/VPN» فقط عند اتصال متحقق،
 * و«يفعّل…» أثناء المحاولة دون ادعاء استخدام قبل التحقق.
 */
fun networkBannerLabels(torActive: Boolean, torStatus: String,
                        vpnCountry: String, vpnStatus: String): List<String> {
    val out = mutableListOf<String>()
    if (torActive) out += "الوكيل يستخدم Tor"
    else if (torStatus.isNotBlank() && torStatus != "متوقف" &&
        torStatus != "غير متصل") out += "الوكيل يفعّل Tor…"
    if (vpnCountry.isNotBlank()) out += "الوكيل يستخدم VPN — $vpnCountry"
    else if (vpnStatus.startsWith("يتصل")) out += "الوكيل يفعّل VPN…"
    return out
}

fun vpnCountryPair(text: String): Pair<String, String>? {
    // «امريكا» بلا همزة و«اميركا» و«الولايات المتحدة» كلها أمريكا: سبب
    // ظهور بطاقة الدول رغم تسمية الدولة أن المطابقة كانت حرفية بالهمزة.
    val t = normalizeArabic(text)
    val aliases = mapOf(
        "امريكا" to ("أمريكا" to "United States"),
        "اميركا" to ("أمريكا" to "United States"),
        "الولايات المتحده" to ("أمريكا" to "United States"),
        "usa" to ("أمريكا" to "United States"),
        "انكلترا" to ("بريطانيا" to "United Kingdom"),
        "المانيا" to ("ألمانيا" to "Germany"),
        "الامارات" to ("الإمارات" to "United Arab Emirates"))
    aliases.entries.firstOrNull { t.contains(it.key) }?.let { return it.value }
    return VPN_COUNTRIES.firstOrNull { (ar, en) ->
        val a = normalizeArabic(ar)
        t.contains(a) || t.contains("ل" + a) ||
            t.contains(a.removePrefix("ال")) || t.contains(en.lowercase())
    }
}

/**
 * إعدادات VPNGate غالباً بلا بيانات الدخول العامة vpn/vpn وبلا توجيه كامل،
 * فيبدأ OpenVPN شكلياً ولا يتغير IP. نطبّع صراحة:
 * - publicVpnGate=true: بيانات vpn/vpn المضمّنة (سبب جذري لعدم الاتصال).
 * - توجيه كامل + DNS، وحذف block-outside-dns (خيار Windows قد يرفضه
 *   OpenVPN3) وسكربتات up/down وmanagement ومراجع ملفات أسرار.
 * إعداد آرام الخاص (الافتراضي) لا تُفرض عليه بيانات VPNGate.
 */
fun normaliseVpnConfig(config: String, publicVpnGate: Boolean = false): String {
    val dropPrefixes = listOf("auth-user-pass", "redirect-gateway",
        "dhcp-option", "block-outside-dns", "route-nopull", "management",
        "script-security", "up ", "down ", "route-up", "route-pre-down",
        "persist-tun", "persist-key", "auth-nocache", "verb")
    var inInlineAuth = false
    val lines = config.lines().map { it.trim() }.filter { line ->
        when {
            line == "<auth-user-pass>" -> { inInlineAuth = true; false }
            line == "</auth-user-pass>" -> { inInlineAuth = false; false }
            inInlineAuth -> false
            line.isBlank() -> false
            else -> dropPrefixes.none { line.startsWith(it) }
        }
    }
    val auth = if (publicVpnGate)
        listOf("<auth-user-pass>", "vpn", "vpn", "</auth-user-pass>")
    else listOf("auth-user-pass")
    // 1.29 minimal normalisation: forcing data-ciphers/connect options
    // broke negotiation with VPNGate's older servers (tunnel blackholed
    // Aram's net, IP never changed). Keep the server's own cipher/auth;
    // add only credentials, full routing, DNS and keepalive.
    return (lines + auth + listOf(
        "redirect-gateway def1",
        "dhcp-option DNS 1.1.1.1",
        "dhcp-option DNS 8.8.8.8",
        "ping 10",
        "ping-restart 60",
        "nobind",
        "verb 3"
    )).joinToString("\n") + "\n"
}

data class IpInfo(val ip: String, val country: String, val code: String, val city: String, val org: String) {
    fun label() = "IP: $ip — الدولة: $country ($code)، المدينة: $city، المزود: $org"
}

/** اسم دولة إنجليزي من رمزها (JP -> Japan) لقياس IP. */
fun countryNameForCode(code: String): String =
    if (code.length == 2)
        java.util.Locale("", code.uppercase())
            .getDisplayCountry(java.util.Locale.ENGLISH)
            .ifBlank { code }
    else code

/** قياس IP العام من عدة مصادر بالتوازي؛ أول مصدر يردّ يكفي، فقياس
 * ميت لا يستغرق إلا مهلة واحدة لا ثلاثاً متتابعة (كان يبقي الهاتف
 * بلا نت دقائق أثناء تجربة خوادم VPN الميتة). */
suspend fun currentIpInfo(timeoutMs: Int = 9000): IpInfo? = coroutineScope {
    val endpoints = listOf(
        "https://ipapi.co/json/" to "ipapi",
        "https://ipwho.is/" to "ipwho",
        "https://ipinfo.io/json" to "ipinfo")
    suspend fun one(url: String, kind: String): IpInfo? = try {
        val (code, body) = Http.requestDirect(url, timeoutMs = timeoutMs)
        if (code !in 200..299 || body.isBlank()) null else {
            val o = JSONObject(body)
            val info = when (kind) {
                "ipapi" -> IpInfo(o.optString("ip"),
                    o.optString("country_name"), o.optString("country_code"),
                    o.optString("city"), o.optString("org"))
                "ipwho" -> IpInfo(o.optString("ip"), o.optString("country"),
                    o.optString("country_code"), o.optString("city"),
                    o.optJSONObject("connection")?.optString("isp") ?: "")
                else -> IpInfo(o.optString("ip"),
                    countryNameForCode(o.optString("country")),
                    o.optString("country"), o.optString("city"),
                    o.optString("org"))
            }
            if (info.ip.isNotBlank() && info.country.isNotBlank()) info else null
        }
    } catch (_: Throwable) { null }
    val pending = endpoints.map { (url, kind) ->
        async(Dispatchers.IO) { one(url, kind) } }.toMutableList()
    var result: IpInfo? = null
    withTimeoutOrNull(timeoutMs + 1500L) {
        while (pending.isNotEmpty() && result == null) {
            val done: Pair<Deferred<IpInfo?>, IpInfo?> = select {
                pending.forEach { d -> d.onAwait { v -> d to v } }
            }
            pending.remove(done.first)
            if (done.second != null) result = done.second
        }
    }
    pending.forEach { it.cancel() }
    result
}

/** تحقق صارم: IP تغيّر فعلاً والدولة هي المطلوبة؛ لا قياس = لا ادعاء. */
fun vpnVerified(before: IpInfo?, after: IpInfo?, countryEn: String): Boolean {
    if (before == null || after == null || after.ip.isBlank()) return false
    if (after.ip == before.ip) return false
    if (countryEn.isBlank()) return true
    return after.country.equals(countryEn, true) ||
        after.country.contains(countryEn, true) ||
        countryEn.contains(after.country, true) && after.country.length > 2
}

object CrowVpnController {
    val busy = mutableStateOf(false)
    val selectedCountry = mutableStateOf("")
    val requestNonce = mutableStateOf(0)
    val requestedCountry = mutableStateOf<Pair<String, String>?>(null)
    val lastResult = mutableStateOf("")
    // استهلاك الطلب/الحدث مرة واحدة: إعادة تركيب الشاشة أو إعادة
    // إنشاء النشاط لا تعيد إطلاق اتصال أو رسالة (تكرار رسالة فرنسا).
    var handledRequestNonce = 0
    var handledEventNonce = 0
    private val generation = AtomicInteger(0)
    @Volatile private var activeGeneration = 0

    fun request(countryAr: String, countryEn: String) {
        requestedCountry.value = countryAr to countryEn
        requestNonce.value++
    }

    /** إلغاء مباشر لأي اتصال/تبديل جارٍ: الجيل يتقدم فتتوقف الحلقة فوراً. */
    fun cancelInFlight() {
        generation.incrementAndGet()
        busy.value = false
    }

    /** حدث شبكة يجب أن يصل آرام رسالةً (فصل آمن/سقوط) لا سكوتاً. */
    val event = mutableStateOf("")
    val eventNonce = mutableStateOf(0)
    @Volatile private var watchdogGen = 0

    /**
     * مراقب أمان VPN: إن مات النت أثناء التفعيل (خادم سقط) يفصل VPN
     * تلقائياً ويعيد اتصال آرام الطبيعي ويخبره، بدل بقاء هاتفه بلا نت.
     */
    fun startWatchdog(ctx: Context, gen: Int) {
        watchdogGen = gen
        kotlinx.coroutines.CoroutineScope(
            kotlinx.coroutines.SupervisorJob() + Dispatchers.IO).launch {
            var fails = 0
            while (watchdogGen == gen && generation.get() == gen &&
                VpnState.activeCountry.value.isNotBlank()) {
                delay(25_000)
                if (watchdogGen != gen || generation.get() != gen) break
                val info = currentIpInfo(timeoutMs = 6000)
                if (info == null) {
                    fails++
                    if (fails >= 2) {
                        val country = VpnState.activeCountry.value
                        stopCrowVpn(ctx, fromController = true)
                        event.value = "انقطع النت عبر خادم VPN ($country) " +
                            "ففصلته تلقائياً ورجع اتصالك الطبيعي يا آرام. " +
                            "قلّي «فعّل VPN» على دولة وأجرّب خوادم أخرى."
                        eventNonce.value++
                        break
                    }
                } else fails = 0
            }
        }
    }

    /**
     * اتصال خادماً بعد خادم (تبديل فعلي)؛ الشارة فقط بعد تغيّر IP العام
     * إلى الدولة المسماة. فشل صادق بلا حالة وهمية، وإلغاء فوري بالجيل
     * أو بإلغاء المهمة، ونجاح مبكر يوقف الانتظار فوراً.
     */
    /**
     * 1.30: agent-only tunnel. The system-wide OpenVPN TUN is retired:
     * its library ignores per-app routing, so a dead free server cut
     * Aram's whole phone and the agent's chat. This tunnel routes only
     * the agent's browsing/tools/WebView; Aram's connection and the
     * agent's brain stay direct and can never be cut by it.
     */
    suspend fun connectVerified(ctx: Context, countryAr: String, countryEn: String,
                                onStatus: (String) -> Unit = {}): String {
        if (busy.value) return "اتصال VPN جارٍ الآن؛ ألغه أولاً أو انتظر نتيجته."
        val gen = generation.incrementAndGet()
        activeGeneration = gen
        busy.value = true; selectedCountry.value = countryAr
        VpnState.clearActive()
        VpnState.status.value = "يتصل بـ$countryAr…"
        try {
            val result = connectAgentTunnel(ctx, countryAr, countryEn, onStatus)
            if (generation.get() != gen) {
                stopAgentTunnel()
                return "أُلغي اتصال VPN فوراً ولم تبقَ شارة وهمية."
            }
            lastResult.value = result
            if (AgentTunnel.active()) startTunnelWatchdog(ctx, gen)
            return result
        } finally {
            if (generation.get() == gen) busy.value = false
        }
    }

    /** Tunnel watchdog: a dead tunnel is dropped and reported; Aram's
     *  own connection was never routed through it. */
    fun startTunnelWatchdog(ctx: Context, gen: Int) {
        watchdogGen = gen
        kotlinx.coroutines.CoroutineScope(
            kotlinx.coroutines.SupervisorJob() + Dispatchers.IO).launch {
            var fails = 0
            while (watchdogGen == gen && generation.get() == gen &&
                AgentTunnel.active()) {
                delay(45_000)
                if (watchdogGen != gen || generation.get() != gen) break
                val p = AgentTunnel.proxy ?: break
                val info = ipThroughProxy(p, timeoutMs = 8000)
                if (info == null || info.ip != AgentTunnel.verifiedIp) {
                    fails++
                    if (fails >= 2) {
                        val country = VpnState.activeCountry.value
                        stopAgentTunnel()
                        event.value = "سقط نفق VPN ($country) فأوقفته " +
                            "تلقائياً وأسقطت الشارة. اتصالك ما تأثر أبداً " +
                            "لأنه داخل الوكيل فقط يا آرام."
                        eventNonce.value++
                        break
                    }
                } else fails = 0
            }
        }
    }

    @Suppress("unused")
    suspend fun connectVerifiedLegacyOpenVpn(ctx: Context, countryAr: String, countryEn: String,
                                onStatus: (String) -> Unit = {}): String {
        if (busy.value) return "اتصال VPN جارٍ الآن؛ ألغه أولاً أو انتظر نتيجته."
        val gen = generation.incrementAndGet()
        activeGeneration = gen
        fun cancelled() = generation.get() != gen
        // لا توقف خدمة بدأها اتصال أحدث بعد إلغاء هذا الاتصال.
        fun stopIfMine() {
            if (activeGeneration == gen) stopCrowVpn(ctx, fromController = true)
        }
        busy.value = true; selectedCountry.value = countryAr
        val previous = VpnState.activeCountry.value
        VpnState.clearActive()
        VpnState.status.value = "يتصل بـ$countryAr…"
        try {
            val before = currentIpInfo() ?: currentIpInfo()
            if (cancelled()) return "أُلغي اتصال VPN قبل أن يبدأ."
            if (before == null) {
                VpnState.clearActive()
                return "تعذّر قياس IP الحالي من كل المصادر، فلا أستطيع إثبات " +
                    "تغيّره بعد VPN؛ لم أفعّل شيئاً وهمياً. تحقق من الشبكة " +
                    "وأعد «فعّل VPN $countryAr»."
            }
            onStatus("IP قبل VPN: ${before.label()}")
            val servers = fetchVpnServers(countryEn)
            if (cancelled()) return "أُلغي اتصال VPN."
            if (servers.isEmpty()) {
                VpnState.clearActive()
                return "ما لقيت خادم VPN مجانياً شغالاً لدولة $countryAr هسه، " +
                    "فما فعّلت شيئاً وهمياً. جرّب دولة ثانية أو إعداد .ovpn خاصاً."
            }
            val failures = mutableListOf<String>()
            val attempts = servers.take(10)
            for ((index, server) in attempts.withIndex()) {
                if (cancelled()) return "أُلغي اتصال VPN فوراً."
                currentCoroutineContext().ensureActive()
                val raw = try {
                    String(android.util.Base64.decode(server.configB64,
                        android.util.Base64.DEFAULT), Charsets.UTF_8)
                } catch (_: Throwable) { "" }
                if (!raw.contains("remote") || !raw.contains("client")) {
                    failures += "${server.host}: إعداد غير صالح"; continue
                }
                // 1.29: probe TCP servers BEFORE starting the tunnel so
                // a dead server never blackholes Aram's connection.
                val (remoteHost, remotePort, remoteProto) = vpnRemoteOf(raw)
                if (remoteProto.startsWith("tcp") &&
                    !vpnServerReachable(remoteHost, remotePort)) {
                    failures += "${server.host}: غير قابل للوصول " +
                        "($remoteHost:$remotePort) فتخطيته دون قطع نتك"
                    continue
                }
                onStatus("أجرّب خادم ${index + 1}/${attempts.size}: " +
                    "${server.host} (${server.country}) وأتحقق من IP…")
                stopCrowVpn(ctx, fromController = true); delay(600)
                if (cancelled()) return "أُلغي اتصال VPN فوراً."
                val started = startCrowVpn(ctx, countryAr,
                    normaliseVpnConfig(raw, publicVpnGate = true),
                    verified = false)
                if (started.startsWith("تعذّر") ||
                    started.startsWith("إعداد")) {
                    failures += "${server.host}: $started"; continue
                }
                var after: IpInfo? = null
                var polls = 0
                var deadMeasures = 0
                // فشل آمن سريع: خادم يقطع النت لا يبقي هاتف آرام ميتاً
                // دقائق؛ قياسان ميتان متتاليان = إيقاف VPN فوراً واستعادة
                // النت ثم تجربة الخادم التالي.
                // مصافحة OpenVPN مع خوادم مجانية قد تأخذ 15-40 ثانية؛
                // القتل المبكر كان يمنع اكتمال الاتصال أصلاً. ننتظر حتى
                // ~50 ثانية، ولا نحسب «موت النت» إلا بعد 20 ثانية
                // وثلاثة قياسات ميتة متتالية (فشل آمن دون قتل مبكر).
                val startedAt = System.currentTimeMillis()
                while (polls < 20 && !cancelled()) {
                    delay(2000); polls++
                    currentCoroutineContext().ensureActive()
                    after = currentIpInfo(timeoutMs = 3000)
                    if (vpnVerified(before, after, countryEn)) break
                    if (after == null) {
                        if (System.currentTimeMillis() - startedAt > 14_000) {
                            deadMeasures++
                            if (deadMeasures >= 3) break
                        }
                    } else deadMeasures = 0
                }
                if (cancelled()) {
                    stopIfMine()
                    return "أُلغي اتصال VPN فوراً ولم تبقَ شارة وهمية."
                }
                if (vpnVerified(before, after, countryEn)) {
                    VpnState.activeCountry.value = countryAr
                    VpnState.activeCountryEn.value = countryEn
                    VpnState.verifiedIp.value = after!!.ip
                    VpnState.serverHost.value = server.host
                    VpnState.status.value = "مفعّل ومتحقق"
                    val ok = "تم تفعيل VPN على $countryAr ✓ فعّلته بنفسي " +
                        "واتصلت فعلياً والبيانات:" +
                        (if (previous.isNotBlank() && previous != countryAr)
                            " (بدّلت من $previous)" else "") +
                        "\nقبل: ${before.label()}\nبعد: ${after.label()}" +
                        "\nالخادم: ${server.host}"
                    lastResult.value = ok
                    startWatchdog(ctx, gen)
                    return ok
                }
                failures += "${server.host}: " + if (after == null)
                    "قطع النت فأوقفته فوراً واستعدت اتصالك"
                    else "IP لم يتغير للدولة المطلوبة (${after.label()})"
                stopCrowVpn(ctx, fromController = true)
                // انتظر رجوع النت الطبيعي قبل الخادم التالي حتى لا تتراكم
                // الأنفاق الميتة فوق بعضها.
                var restored = 0
                while (restored < 6 && !cancelled() &&
                    currentIpInfo(timeoutMs = 3000) == null) {
                    delay(1500); restored++
                }
            }
            VpnState.clearActive()
            val fail = "جرّبت ${failures.size} خوادم $countryAr وما تغيّر IP " +
                "فعلياً، فأوقفت VPN ولم أسمّه مفعّلاً.\n" +
                failures.joinToString("\n") { "- $it" } +
                "\nالخوادم المجانية العامة قد تكون محجوبة/مزدحمة على شبكتك؛ " +
                "جرّب دولة ثانية أو إعداد .ovpn خاصاً."
            lastResult.value = fail; return fail
        } catch (e: CancellationException) {
            stopIfMine()
            VpnState.clearActive()
            throw e
        } finally {
            if (generation.get() == gen) busy.value = false
        }
    }
}

// ---------- Embedded Tor (tor-android TorService, no Orbot) ----------
object TorState {
    val active = mutableStateOf(false)
    val status = mutableStateOf("")
    val socksPort = mutableStateOf(0)
    val exitIp = mutableStateOf("")
}

fun torStatusLabel(): String = when {
    TorState.active.value ->
        "🧅 Tor مدمج مفعّل ومتحقق — خروج ${TorState.exitIp.value}"
    TorState.status.value.isNotBlank() -> "🧅 Tor ${TorState.status.value}"
    else -> "🧅 Tor متوقف"
}

fun embeddedTorrc(): String = """
    SOCKSPort 127.0.0.1:9050
    HTTPTunnelPort 0
    DNSPort 127.0.0.1:9053
    AutomapHostsOnResolve 1
    ClientOnly 1
    AvoidDiskWrites 1
    Log notice stdout
""".trimIndent() + "\n"

/** روابط Tor المشروعة فقط: http/https و.onion، لا شبكة محلية/خاصة. */
fun isTorUrlAllowed(url: String): Boolean {
    val u = try { URL(url) } catch (_: Throwable) { return false }
    if (u.protocol !in listOf("http", "https")) return false
    val host = u.host.lowercase().trim('[', ']')
    if (host.isBlank() || host == "localhost" || host.endsWith(".local"))
        return false
    if (host.endsWith(".onion")) {
        val label = host.removeSuffix(".onion").substringAfterLast('.')
        return label.length in listOf(16, 56) &&
            label.all { it in 'a'..'z' || it in '2'..'7' }
    }
    val ipv4 = host.split('.').map { it.toIntOrNull() }
    if (ipv4.size == 4 && ipv4.all { it != null && it in 0..255 }) {
        val (a, b) = ipv4[0]!! to ipv4[1]!!
        if (a == 127 || a == 10 || a == 0 ||
            (a == 192 && b == 168) || (a == 172 && b in 16..31) ||
            (a == 169 && b == 254)) return false
    }
    if (host == "::1" || host.startsWith("fe80:") ||
        host.startsWith("fc") && host.contains(':') ||
        host.startsWith("fd") && host.contains(':')) return false
    return host.contains('.')
}

object EmbeddedTor {
    @Volatile private var service: TorService? = null
    @Volatile private var connection: ServiceConnection? = null
    @Volatile private var starting = false
    private val generation = AtomicInteger(0)

    fun currentGeneration(): Int = generation.get()
    fun isCancelled(gen: Int): Boolean = generation.get() != gen

    /**
     * بدء Tor المدمج مع انتظار حقيقي لمنفذ SOCKS يستمع فعلاً؛ من يصل
     * أثناء البدء ينتظر النتيجة نفسها لا يبدأ نسخة ثانية. يعيد 0 عند
     * الفشل/الإلغاء بدل ادعاء منفذ افتراضي.
     */
    suspend fun ensureStarted(ctx: Context): Int = withContext(Dispatchers.IO) {
        if (TorState.active.value && TorState.socksPort.value > 0 &&
            socksListening(TorState.socksPort.value))
            return@withContext TorState.socksPort.value
        val gen = generation.get()
        val owner = synchronized(this@EmbeddedTor) {
            if (starting) false else { starting = true; true }
        }
        try {
            if (owner) {
                TorState.status.value = "يشغّل Tor المدمج داخل الغراب…"
                if (service == null) {
                    val torrc = TorService.getTorrc(ctx)
                    torrc.parentFile?.mkdirs()
                    torrc.writeText(embeddedTorrc())
                }
                val intent = Intent(ctx, TorService::class.java)
                ctx.startService(intent)
                if (connection == null) {
                    val conn = object : ServiceConnection {
                        override fun onServiceConnected(name: ComponentName?,
                                                        binder: IBinder?) {
                            service = (binder as? TorService.LocalBinder)?.service
                        }
                        override fun onServiceDisconnected(name: ComponentName?) {
                            service = null
                        }
                    }
                    connection = conn
                    ctx.bindService(intent, conn, Context.BIND_AUTO_CREATE)
                }
            }
            var waited = 0
            while (waited < 90) {
                if (isCancelled(gen)) return@withContext 0
                currentCoroutineContext().ensureActive()
                val port = try { service?.socksPort ?: 0 }
                    catch (_: Throwable) { 0 }
                val candidate = if (port > 0) port else 9050
                if (socksListening(candidate)) {
                    TorState.socksPort.value = candidate
                    return@withContext candidate
                }
                delay(500); waited++
            }
            TorState.status.value = "لم يستمع منفذ SOCKS بعد"
            0
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            TorState.status.value =
                "تعذّر بدء Tor: ${e.message ?: e.javaClass.simpleName}"
            0
        } finally {
            if (owner) synchronized(this@EmbeddedTor) { starting = false }
        }
    }

    private fun socksListening(port: Int): Boolean = try {
        Socket().use { s ->
            s.connect(InetSocketAddress("127.0.0.1", port), 800); true
        }
    } catch (_: Throwable) { false }

    /** إلغاء مباشر: الجيل يتقدم فتتوقف أي عملية تحقق/جلب جارية فوراً. */
    fun stop(ctx: Context): String {
        generation.incrementAndGet()
        return try {
            CrowBrowser.clearProxy()
            connection?.let { try { ctx.unbindService(it) } catch (_: Throwable) {} }
            connection = null; service = null
            synchronized(this) { starting = false }
            ctx.stopService(Intent(ctx, TorService::class.java))
            TorState.active.value = false
            TorState.status.value = "متوقف"
            TorState.exitIp.value = ""
            TorState.socksPort.value = 0
            "أوقفت Tor المدمج فوراً."
        } catch (e: Throwable) {
            TorState.active.value = false; TorState.socksPort.value = 0
            "تعذّر إيقاف Tor: ${e.message}"
        }
    }
}

fun torProxy(): Proxy = Proxy(Proxy.Type.SOCKS,
    InetSocketAddress.createUnresolved("127.0.0.1", TorState.socksPort.value.takeIf { it > 0 } ?: 9050))

private fun readLimited(input: java.io.InputStream?, maxBytes: Int): String {
    if (input == null) return ""
    val out = java.io.ByteArrayOutputStream()
    val buf = ByteArray(8192)
    input.use { s ->
        while (out.size() < maxBytes) {
            val n = s.read(buf, 0, minOf(buf.size, maxBytes - out.size()))
            if (n < 0) break
            out.write(buf, 0, n)
        }
    }
    return String(out.toByteArray(), Charsets.UTF_8)
}

/**
 * تحقق Tor فعلي عبر check.torproject.org من داخل الشبكة نفسها؛ الشارة
 * والأيقونة لا تُرفعان إلا بـIsTor=true، والإلغاء يوقف المحاولة فوراً.
 */
suspend fun torCheck(ctx: Context? = null): String = withContext(Dispatchers.IO) {
    val gen = EmbeddedTor.currentGeneration()
    var lastError = ""
    val deadline = System.currentTimeMillis() + 150_000
    var attempt = 0
    while (System.currentTimeMillis() < deadline) {
        attempt++
        if (EmbeddedTor.isCancelled(gen))
            return@withContext "أُلغي Tor فوراً قبل اكتمال التحقق."
        currentCoroutineContext().ensureActive()
        try {
            if (ctx != null && EmbeddedTor.ensureStarted(ctx) == 0) {
                if (EmbeddedTor.isCancelled(gen))
                    return@withContext "أُلغي Tor فوراً قبل اكتمال التحقق."
                lastError = TorState.status.value
            } else {
                val conn = URL("https://check.torproject.org/api/ip")
                    .openConnection(torProxy()) as HttpURLConnection
                conn.connectTimeout = 20000; conn.readTimeout = 20000
                conn.setRequestProperty("User-Agent", "Mozilla/5.0 TheCrow")
                val code = conn.responseCode
                val body = readLimited(
                    if (code in 200..299) conn.inputStream else conn.errorStream,
                    20000)
                conn.disconnect()
                val o = runCatching { JSONObject(body) }.getOrNull()
                if (o?.optBoolean("IsTor") == true &&
                    !EmbeddedTor.isCancelled(gen)) {
                    TorState.active.value = true
                    TorState.exitIp.value = o.optString("IP")
                    TorState.status.value = "متصل ومتحقق"
                    CrowBrowser.applyTorProxy(
                        TorState.socksPort.value.takeIf { it > 0 } ?: 9050)
                    return@withContext "Tor المدمج داخل الغراب شغال فعلياً ✓ " +
                        "دون Orbot. IP الخروج: ${o.optString("IP")} — تصفحي " +
                        "عبر شبكة Tor (SOCKS 127.0.0.1:${TorState.socksPort.value}). " +
                        "تصفح مشروع فقط."
                }
                lastError = "HTTP $code: ${body.take(160)}"
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            lastError = e.message ?: e.javaClass.simpleName
        }
        if (System.currentTimeMillis() < deadline) delay(4000)
    }
    if (!EmbeddedTor.isCancelled(gen)) {
        TorState.active.value = false
        TorState.status.value = "غير متصل"
    }
    "Tor المدمج لم يكمل الاتصال بعد (${lastError.take(220)}). الشبكة قد " +
        "تحجب Tor أو تحتاج وقتاً أطول؛ لم أدّعِ اتصالاً غير متحقق."
}

/** جلب صفحة مشروعة (ومنها .onion) عبر Tor المدمج بعد تحقق فعلي. */
suspend fun torFetch(url: String, ctx: Context? = null): String =
    withContext(Dispatchers.IO) {
        if (!isTorUrlAllowed(url))
            return@withContext "رابط غير مسموح عبر Tor: فقط http/https " +
                "العامة و.onion المشروعة، لا شبكة محلية/خاصة."
        val gen = EmbeddedTor.currentGeneration()
        val check = torCheck(ctx)
        if (EmbeddedTor.isCancelled(gen))
            return@withContext "أُلغي Tor فوراً."
        if (!TorState.active.value) return@withContext check
        LiveWork.browser(url, "Tor")
        try {
            val conn = URL(url).openConnection(torProxy()) as HttpURLConnection
            conn.connectTimeout = 45000; conn.readTimeout = 45000
            conn.instanceFollowRedirects = true
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 TheCrow")
            val code = conn.responseCode
            val body = readLimited(
                if (code in 200..399) conn.inputStream else conn.errorStream,
                2_000_000)
            conn.disconnect()
            if (EmbeddedTor.isCancelled(gen)) "أُلغي Tor فوراً."
            else if (code !in 200..299) "HTTP $code عبر Tor المدمج من $url"
            else "عبر Tor المدمج — المصدر: $url\n\n" +
                stripHtml(body).take(12000)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            "تعذّر الجلب عبر Tor المدمج: ${e.message ?: e.javaClass.simpleName}"
        }
    }

/**
 * تفعيل Tor ذاتياً عند الحاجة (بحث عميق/خصوصية) دون فتح أي واجهة،
 * مع إخبار آرام صراحة. لا ادعاء إلا بعد تحقق IsTor فعلياً؛ الفشل
 * يُبلَّغ بصدق ولا تُرفع شارة «يستخدم Tor».
 */
suspend fun ensureTorAutonomously(ctx: Context, reason: String): String {
    if (TorState.active.value)
        return "الوكيل يستخدم Tor أصلاً (مفعّل ومتحقق، خروج " +
            "${TorState.exitIp.value}) — أكمل به $reason دون واجهة تفعيل."
    val result = torCheck(ctx)
    return if (TorState.active.value)
        "فعّلت Tor بنفسي تلقائياً $reason دون أن تطلب ودون واجهة تفعيل، " +
            "وتحقق فعلياً: الوكيل يستخدم Tor الآن، IP الخروج " +
            "${TorState.exitIp.value}."
    else "حاولت تفعيل Tor بنفسي $reason لكنه لم يتحقق فعلياً، فلا أدّعي " +
        "استخدامه: $result"
}

/** بحث عميق يفعّل Tor أولاً تلقائياً ويمرّر مصادره عبره عند التحقق. */
suspend fun deepSearchWithTor(ctx: Context, query: String,
                              token: String): String {
    val note = ensureTorAutonomously(ctx, "قبل البحث العميق")
    val viaTor = TorState.active.value
    val results = ExtraNet.deepSearch(query, token, viaTor = viaTor)
    return note + "\n" +
        (if (viaTor) "مصادر البحث العميق مرّت عبر Tor فعلياً.\n"
         else "أكملت البحث العميق مباشرة لأن Tor لم يتحقق، وأخبرك صراحة.\n") +
        results
}

// ---------- task resilience: net drop / Azure timeout resume ----------
/** Backoff between automatic retries: 5s,15s,30s,60s,120s then 180s cap. */
fun backoffDelayMs(attempt: Int): Long =
    listOf(5_000L, 15_000L, 30_000L, 60_000L, 120_000L)
        .getOrElse(attempt.coerceAtLeast(0)) { 180_000L }

/** Transient HTTP worth retrying (timeout/rate-limit/server), not 4xx auth. */
fun isTransientHttp(code: Int): Boolean =
    code == 408 || code == 425 || code == 429 || code in 500..599

/** Transient network failure by exception type/message (net drop, timeout). */
fun isTransientNetworkError(e: Throwable): Boolean {
    var cur: Throwable? = e
    while (cur != null) {
        val name = cur.javaClass.name
        if (name.contains("SocketTimeout") || name.contains("UnknownHost") ||
            name.contains("ConnectException") || name.contains("SocketException") ||
            name.contains("InterruptedIOException") || name.contains("SSLException"))
            return true
        val msg = (cur.message ?: "").lowercase()
        if (listOf("timeout", "timed out", "unable to resolve host",
                "failed to connect", "connection reset", "network is unreachable",
                "no address associated").any { msg.contains(it) }) return true
        cur = cur.cause
    }
    return false
}

// ---------- permanent conversation memory ----------
/** Redact secrets before anything enters long-term memory/archive. */
fun redactSecrets(text: String): String = text
    .replace(Regex("(?i)(api[_-]?key|password|passwd|secret|token|باسورد|كلمة السر)\\s*[:=]\\s*\\S+"),
        "$1: [محذوف]")
    .replace(Regex("\\b(sk-[A-Za-z0-9_-]{12,}|ghp_[A-Za-z0-9]{20,}|github_pat_[A-Za-z0-9_]{20,}|AKIA[A-Z0-9]{16})\\b"),
        "[مفتاح محذوف]")
    .replace(Regex("\\b[A-Za-z0-9_-]{32,}\\.eyJ[A-Za-z0-9_-]{10,}\\.?[A-Za-z0-9_-]*\\b"),
        "[رمز محذوف]")

fun memoryWords(text: String): List<String> =
    normalizeArabic(text).split(Regex("[^\\p{L}\\p{N}]+"))
        .filter { it.length >= 3 }.distinct()

/** Relevance of a remembered message to a query (word overlap, exact boost). */
fun memoryScore(query: String, text: String): Int {
    val q = memoryWords(query); if (q.isEmpty()) return 0
    val t = normalizeArabic(text)
    var score = q.count { t.contains(it) } * 2
    if (t.contains(normalizeArabic(query).trim()) &&
        normalizeArabic(query).trim().length >= 6) score += 5
    return score
}

/** Aram asking about the past: recall first, answer from record only. */
fun isMemoryQuestion(text: String): Boolean {
    val t = normalizeArabic(text)
    return listOf("تذكر", "تتذكر", "اول رسالة", "اول رساله", "اول طلب",
        "شنو طلبت", "شنو قلت", "شنو كلت", "ماذا طلبت", "ماذا قلت",
        "قبل شنو", "سابقا", "ذاكرتك", "ذكريات", "remember", "first message")
        .any { t.contains(it) }
}

// ---------- account / login / social ----------
fun accountStatus(store: CrowStore): String {
    val hasEmail = store.secrets.has("agent_email")
    val hasPass = store.secrets.has("agent_email_pass")
    return if (hasEmail && hasPass)
        "حساب الغراب جاهز فعلياً: الإيميل وكلمة السر محفوظان مشفرين AndroidKeyStore ومتاحان لأداة site_login داخل التطبيق فقط، ولا يُكشفان للنموذج أو السجلات. سجّل دخول المواقع بنفسك دون سؤال آرام؛ CAPTCHA/2FA فقط يعرض له."
    else "إيميل/باسورد الغراب غير مكتملين بالإعدادات (إيميل: ${if (hasEmail) "موجود" else "ناقص"}، باسورد: ${if (hasPass) "موجود" else "ناقص"}). وجّه آرام لإكمالهما من الإعدادات ← إيميل الغراب الخاص."
}

fun loginUrlFor(text: String): String? {
    extractUrl(text)?.let { return it }
    val t = text.lowercase()
    return when {
        listOf("اندرويد ستوديو", "أندرويد ستوديو", "android studio", "developer.android").any { t.contains(it) } ->
            "https://developer.android.com/studio"
        listOf("جيميل", "gmail", "google", "غوغل", "جوجل").any { t.contains(it) } ->
            "https://accounts.google.com/signin"
        t.contains("github") || t.contains("غيتهوب") || t.contains("قيتهوب") -> "https://github.com/login"
        t.contains("facebook") || t.contains("فيسبوك") -> "https://www.facebook.com/login"
        t.contains("instagram") || t.contains("انستا") || t.contains("إنستا") -> "https://www.instagram.com/accounts/login/"
        t.contains("twitter") || t.contains("تويتر") || Regex("\\bx\\b").containsMatchIn(t) -> "https://x.com/i/flow/login"
        t.contains("telegram") || t.contains("تيليغرام") -> "https://web.telegram.org/"
        t.contains("tiktok") || t.contains("تيك توك") -> "https://www.tiktok.com/login"
        t.contains("youtube") || t.contains("يوتيوب") -> "https://accounts.google.com/signin?service=youtube"
        else -> null
    }
}

fun isLoginRequest(text: String): Boolean {
    val t = text.lowercase()
    return listOf("سجل دخول", "سجّل دخول", "تسجيل دخول", "ادخل حساب", "login", "sign in", "سجل بموقع", "سجل بالموقع", "بالايميل والباسورد", "بالإيميل والباسورد", "سجل بنفسك")
        .any { t.contains(it) } && loginUrlFor(text) != null
}

fun socialSearchUrl(platform: String, query: String): String {
    val q = URLEncoder.encode(query, "UTF-8")
    return when (platform.lowercase()) {
        "x", "twitter" -> if (query.isBlank()) "https://x.com/home" else "https://x.com/search?q=$q&src=typed_query"
        "facebook" -> if (query.isBlank()) "https://www.facebook.com/" else "https://www.facebook.com/search/top/?q=$q"
        "instagram" -> if (query.isBlank()) "https://www.instagram.com/" else "https://www.instagram.com/explore/search/keyword/?q=$q"
        "telegram" -> if (query.isBlank()) "https://web.telegram.org/" else "https://t.me/s/${query.trim().removePrefix("@")}"
        "tiktok" -> if (query.isBlank()) "https://www.tiktok.com/" else "https://www.tiktok.com/search?q=$q"
        "youtube" -> if (query.isBlank()) "https://www.youtube.com/" else "https://www.youtube.com/results?search_query=$q"
        else -> query
    }
}

// ---------- 1000+ programming sources ----------
data class ProgrammingSource(val name: String, val url: String, val category: String, val keywords: String)

@Volatile private var cachedSources: List<ProgrammingSource>? = null
fun programmingSources(ctx: Context): List<ProgrammingSource> {
    cachedSources?.let { return it }
    val text = ctx.assets.open("programming_sources.json").bufferedReader().readText()
    val arr = JSONArray(text)
    val list = (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        ProgrammingSource(o.optString("name"), o.optString("url"),
            o.optString("category"), o.optString("keywords"))
    }
    cachedSources = list
    return list
}

fun searchProgrammingSources(sources: List<ProgrammingSource>, query: String, limit: Int = 12): List<ProgrammingSource> {
    val words = query.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.length >= 2 }
    if (words.isEmpty()) return sources.take(limit)
    return sources.map { s ->
        val hay = (s.name + " " + s.category + " " + s.keywords).lowercase()
        s to words.count { hay.contains(it) }
    }.filter { it.second > 0 }
        .sortedWith(compareByDescending<Pair<ProgrammingSource, Int>> { it.second }.thenBy { it.first.name })
        .take(limit).map { it.first }
}

// ---------- error analysis -> learned skill ----------
fun classifyProgrammingError(error: String): Pair<String, String> {
    val e = error.lowercase()
    return when {
        listOf("unresolved reference", "cannot find symbol", "no such module", "modulenotfound")
            .any { e.contains(it) } -> "مرجع/استيراد ناقص" to "افحص التعريف والـimport والاعتماد قبل الرفع؛ لا تتجاوز المرجع الناقص."
        listOf("duplicate class", "duplicate entry", "merge conflict").any { e.contains(it) } ->
            "تعارض نسخ/ملفات مكررة" to "وحّد إصدارات المكتبات واستبعد الملفات المكررة من التغليف."
        listOf("gradle", "agp", "android gradle plugin", "compile sdk").any { e.contains(it) } ->
            "توافق Gradle/Android" to "طابق AGP/Kotlin/Compose وcompileSdk، واستعمل wrapper ملتزماً بالمستودع."
        listOf("manifest", "activity not found", "no activity found").any { e.contains(it) } ->
            "مانيفست/نشاط مفقود" to "كل نشاط بالمانيفست له كلاس موجود، وكل كلاس شاشة مسجل عند الحاجة."
        listOf("nullpointer", "null pointer", "npe").any { e.contains(it) } ->
            "قيمة فارغة" to "افحص null قبل الاستعمال واستعمل قيمة بديلة صريحة عند غياب البيانات."
        listOf("http 400", "tool_calls", "invalid request").any { e.contains(it) } ->
            "بروتوكول طلب/أدوات" to "كل tool_call يرد عليه tool واحد فوراً، وطبّع المعرفات قبل الإرسال."
        listOf("timeout", "timed out", "connection refused", "unknownhost").any { e.contains(it) } ->
            "شبكة/مهلة" to "تحقق من الشبكة والرابط والمهلة، وجرّب مصدراً بديلاً قبل إعلان الفشل."
        else -> "خطأ برمجي عام" to "اقرأ أول سطر سببي بالسجل، أصلح الجذر، اختبر المسار نفسه، ثم ارفع كوميتاً مكتملاً."
    }
}

suspend fun analyzeErrorAndLearn(store: CrowStore, error: String, context: String): String {
    val (kind, rule) = classifyProgrammingError(error)
    val query = (kind + " " + error.lineSequence().firstOrNull().orEmpty()).take(180)
    val research = try {
        ExtraNet.deepSearch(query, store.secrets.get("github_token")).take(6000)
    } catch (e: Throwable) { "تعذّر البحث الحي الآن: ${e.message}" }
    store.recordLesson(error.take(220), kind, rule)
    val buildErrors = File(store.computer, "memory/build-errors.md").apply { parentFile?.mkdirs() }
    buildErrors.appendText("- [$kind] ${error.take(300).replace("\n", " ")} | قاعدة: $rule\n")
    val skills = store.loadSkills()
    val id = "learned-" + kind.hashCode().toUInt().toString(16)
    val skill = CrowSkill(id, "درس متعلم: $kind",
        "مهارة تلقائية من تحليل خطأ فعلي وبحث مصادر الإنترنت",
        "عند ظهور خطأ مشابه: $rule ابحث أولاً بمصادر البرمجة عند الشك، طبّق الإصلاح الجذري، اختبر، ولا تكرر الخطأ. سياق الدرس: ${context.take(240)}",
        "عند خطأ برمجي من نوع $kind أو رسالة مشابهة", true)
    val i = skills.indexOfFirst { it.id == id }
    if (i >= 0) skills[i] = skill else skills.add(skill)
    store.saveSkills(skills)
    return "حلّلت الخطأ: $kind.\nالقاعدة المتعلمة: $rule\n" +
        "خزّنت الدرس كمهارة تلقائية «${skill.name}» وفي memory/build-errors.md لاستعماله لاحقاً.\n" +
        "بحث المصادر:\n$research"
}

// ---------- find + install real tools ----------
fun sha256Bytes(data: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(data).joinToString("") { "%02x".format(it) }

fun safeUnzip(data: ByteArray, dest: File): Int {
    dest.mkdirs(); var count = 0
    ZipInputStream(data.inputStream()).use { zip ->
        var entry = zip.nextEntry
        while (entry != null) {
            val out = File(dest, entry.name).canonicalFile
            require(out.path.startsWith(dest.canonicalFile.path)) { "مسار خارج مجلد الأداة" }
            if (entry.isDirectory) out.mkdirs() else {
                out.parentFile?.mkdirs()
                out.outputStream().use { zip.copyTo(it) }
                count++
            }
            zip.closeEntry(); entry = zip.nextEntry
        }
    }
    return count
}

suspend fun findAndInstallTool(store: CrowStore, need: String, packageName: String,
                               approval: suspend (String, String) -> Boolean): String {
    val research = try {
        ExtraNet.deepSearch("$need tool library", store.secrets.get("github_token")).take(5000)
    } catch (e: Throwable) { "" }
    val candidates = listOf(packageName, need.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-'),
        need.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_'))
        .filter { it.isNotBlank() }.distinct()
    for (candidate in candidates) {
        val (code, body) = try {
            Http.request("https://pypi.org/pypi/${URLEncoder.encode(candidate, "UTF-8")}/json", timeoutMs = 30000)
        } catch (e: Throwable) { 0 to "" }
        if (code !in 200..299) continue
        val root = JSONObject(body)
        val info = root.optJSONObject("info") ?: continue
        val files = root.optJSONArray("urls") ?: JSONArray()
        var chosen: JSONObject? = null
        for (i in 0 until files.length()) {
            val f = files.getJSONObject(i)
            if (f.optString("packagetype") == "bdist_wheel" &&
                f.optString("filename").contains("py3-none-any")) { chosen = f; break }
        }
        if (chosen == null) continue
        val filename = chosen.optString("filename")
        val url = chosen.optString("url")
        val digest = chosen.optJSONObject("digests")?.optString("sha256").orEmpty()
        val detail = "أداة Python: ${info.optString("name")} ${info.optString("version")}\n" +
            "المصدر الرسمي PyPI: $url\nSHA-256 المتوقع: $digest\n" +
            "ستُثبّت داخل حاسوب الغراب وتُختبر باستيرادها. كود خارجي تنفيذي لا يعمل دون موافقتك."
        if (!approval("تثبيت أداة ${info.optString("name")}", detail))
            return "رفض آرام تثبيت الأداة، فلم أثبّت شيئاً.\nبحثي:\n$research"
        val (dlCode, data) = Http.bytes(url, timeoutMs = 120000)
        if (dlCode !in 200..299 || data.isEmpty()) return "تعذّر تنزيل الأداة من PyPI (HTTP $dlCode)."
        val actual = sha256Bytes(data)
        if (digest.isNotBlank() && actual != digest)
            return "أوقفت التثبيت: بصمة SHA-256 لا تطابق PyPI (متوقع $digest، فعلي $actual)."
        val dest = File(store.computer, "tools/python/${info.optString("name").lowercase().replace(Regex("[^a-z0-9._-]"), "_")}")
        if (dest.exists()) dest.deleteRecursively()
        val count = safeUnzip(data, dest)
        val registry = File(store.computer, "tools/registry.json").apply { parentFile?.mkdirs() }
        val arr = if (registry.exists()) runCatching { JSONArray(registry.readText()) }.getOrElse { JSONArray() } else JSONArray()
        arr.put(JSONObject().put("name", info.optString("name")).put("version", info.optString("version"))
            .put("source", url).put("sha256", actual).put("path", dest.absolutePath)
            .put("need", need).put("installedAt", System.currentTimeMillis()))
        registry.writeText(arr.toString(2))
        val module = info.optString("name").lowercase().replace('-', '_')
        val smoke = runPython(store,
            "import sys\nsys.path.insert(0, ${JSONObject.quote(dest.absolutePath)})\nimport $module\nprint('tool import OK:', '$module')",
            "tool_smoke.py") {}
        return "بحثت بعمق وثبّتّ أداة حقيقية داخل نظامي وأخبرك صراحة: ${info.optString("name")} ${info.optString("version")} من PyPI، تحققت من SHA-256، فككت $count ملفاً إلى ${dest.path} وسجلتها في tools/registry.json.\nاختبار الاستيراد:\n$smoke\nمصادر البحث:\n$research"
    }
    return "بحثت بعمق عن أداة لـ«$need» ولم أجد حزمة Python نقية قابلة للتثبيت والتحقق داخل Android الآن، فلم أثبّت كوداً مجهولاً.\n$research"
}

/** «استعرض شاشة كمبيوترك» وأخواتها: سطح المكتب الحي يفتح، لا جدول نصي. */
fun isDesktopShowRequest(text: String): Boolean {
    val t = normalizeArabic(text)
    val mentions = listOf("كمبيوترك", "حاسوبك", "سطح مكتبك", "شاشة كمبيوتر",
        "شاشه كمبيوتر", "desktop", "your computer", "your screen")
        .any { t.contains(it) }
    if (!mentions) return false
    return listOf("استعرض", "اعرض", "شوف", "اشوف", "اريد اشوف", "افتح",
        "وريني", "راويني", "ارجع", "رجع", "show", "open", "display")
        .any { t.contains(it) }
}
