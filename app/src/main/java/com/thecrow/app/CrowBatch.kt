package com.thecrow.app

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.torproject.jni.TorService
import java.io.File
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.zip.ZipInputStream

// ---------- VPN intent: card only on explicit activation ----------
data class VpnIntent(val action: String, val countryAr: String = "", val countryEn: String = "")

fun parseVpnIntent(text: String): VpnIntent? {
    val t = text.lowercase()
    if (!listOf("vpn", "في بي ان", "في بي إن").any { t.contains(it) }) return null
    val stop = listOf("الغ", "ألغ", "وقف", "أوقف", "اطفي", "أطفي", "stop", "cancel", "disconnect")
    val check = listOf("تحقق", "تأكد", "فحص", "check", "ip")
    val activate = listOf("فعل", "فعّل", "شغل", "شغّل", "اتصل", "وصل", "activate", "connect", "start", "turn on")
    val country = VPN_COUNTRIES.firstOrNull { text.contains(it.first) || t.contains(it.second.lowercase()) }
    return when {
        stop.any { t.contains(it) } -> VpnIntent("stop")
        activate.any { t.contains(it) } -> VpnIntent("activate", country?.first ?: "", country?.second ?: "")
        check.any { t.contains(it) } -> VpnIntent("check")
        else -> null // merely mentioning VPN never opens the card
    }
}

fun vpnCountryPair(text: String): Pair<String, String>? =
    VPN_COUNTRIES.firstOrNull { text.contains(it.first) || text.contains(it.second, true) }

/** VPNGate configs often omit the public vpn/vpn login and full-tunnel routes,
 *  so OpenVPN "starts" while traffic/IP never change. Normalise explicitly. */
fun normaliseVpnConfig(config: String): String {
    val lines = config.lines().map { it.trim() }
        .filter { it.isNotBlank() && !it.startsWith("auth-user-pass") &&
            !it.startsWith("redirect-gateway") && !it.startsWith("dhcp-option DNS") &&
            !it.startsWith("block-outside-dns") && !it.startsWith("route-nopull") }
    return (lines + listOf(
        "auth-user-pass",
        "redirect-gateway def1 bypass-dhcp",
        "dhcp-option DNS 1.1.1.1",
        "dhcp-option DNS 8.8.8.8",
        "block-outside-dns",
        "verb 3"
    )).joinToString("\n") + "\n"
}

data class IpInfo(val ip: String, val country: String, val code: String, val city: String, val org: String) {
    fun label() = "IP: $ip — الدولة: $country ($code)، المدينة: $city، المزود: $org"
}

suspend fun currentIpInfo(): IpInfo? {
    try {
        val (code, body) = Http.request("https://ipapi.co/json/", timeoutMs = 18000)
        if (code in 200..299) JSONObject(body).let { o ->
            if (o.optString("ip").isNotBlank()) return IpInfo(o.optString("ip"),
                o.optString("country_name"), o.optString("country_code"),
                o.optString("city"), o.optString("org"))
        }
    } catch (e: Throwable) { }
    return try {
        val (code, body) = Http.request("https://ipwho.is/", timeoutMs = 18000)
        if (code !in 200..299) null else JSONObject(body).let { o ->
            IpInfo(o.optString("ip"), o.optString("country"), o.optString("country_code"),
                o.optString("city"), o.optJSONObject("connection")?.optString("isp") ?: "")
                .takeIf { it.ip.isNotBlank() }
        }
    } catch (e: Throwable) { null }
}

fun vpnVerified(before: IpInfo?, after: IpInfo?, countryEn: String): Boolean {
    if (before == null || after == null || after.ip.isBlank()) return false
    if (after.ip == before.ip) return false
    if (countryEn.isBlank()) return true
    return after.country.equals(countryEn, true) ||
        after.country.contains(countryEn, true)
}

object CrowVpnController {
    val busy = mutableStateOf(false)
    val selectedCountry = mutableStateOf("")
    val requestNonce = mutableStateOf(0)
    val requestedCountry = mutableStateOf<Pair<String, String>?>(null)
    val lastResult = mutableStateOf("")

    fun request(countryAr: String, countryEn: String) {
        requestedCountry.value = countryAr to countryEn
        requestNonce.value++
    }

    /** Connect server-by-server; badge only after the public IP really changes
     *  to the requested country. Honest failure, never a fake active state. */
    suspend fun connectVerified(ctx: Context, countryAr: String, countryEn: String,
                                onStatus: (String) -> Unit = {}): String {
        if (busy.value) return "اتصال VPN جارٍ الآن؛ انتظر نتيجته."
        busy.value = true; selectedCountry.value = countryAr
        VpnState.activeCountry.value = ""; VpnState.status.value = "يتصل بـ$countryAr…"
        try {
            val before = currentIpInfo()
            onStatus("IP قبل VPN: ${before?.label() ?: "تعذّر قياسه"}")
            val servers = fetchVpnServers(countryEn)
            if (servers.isEmpty()) {
                VpnState.status.value = ""
                return "ما لقيت خادم VPN مجانياً شغالاً لدولة $countryAr هسه، فما فعّلت شيئاً وهمياً. جرّب دولة ثانية أو إعداد .ovpn خاصاً."
            }
            val failures = mutableListOf<String>()
            for ((index, server) in servers.take(5).withIndex()) {
                val raw = try {
                    String(android.util.Base64.decode(server.configB64, android.util.Base64.DEFAULT), Charsets.UTF_8)
                } catch (e: Throwable) { "" }
                if (!raw.contains("remote")) { failures += "${server.host}: إعداد غير صالح"; continue }
                onStatus("أجرّب خادم ${index + 1}/${minOf(5, servers.size)}: ${server.host} (${server.country}) وأتحقق من IP…")
                stopCrowVpn(ctx); delay(700)
                val started = startCrowVpn(ctx, countryAr, normaliseVpnConfig(raw), verified = false)
                if (started.startsWith("تعذّر")) { failures += "${server.host}: $started"; continue }
                var after: IpInfo? = null
                repeat(9) {
                    delay(3000)
                    after = currentIpInfo()
                    if (vpnVerified(before, after, countryEn)) return@repeat
                }
                if (vpnVerified(before, after, countryEn)) {
                    VpnState.activeCountry.value = countryAr
                    VpnState.status.value = "مفعّل ومتحقق"
                    val ok = "فعّلت VPN $countryAr بنفسي واتصلت فعلياً ✓\nقبل: ${before?.label()}\nبعد: ${after?.label()}\nالخادم: ${server.host}"
                    lastResult.value = ok; return ok
                }
                failures += "${server.host}: IP لم يتغير للدولة المطلوبة (${after?.label() ?: "لا قياس"})"
                stopCrowVpn(ctx)
            }
            VpnState.activeCountry.value = ""; VpnState.status.value = ""
            val fail = "جرّبت ${failures.size} خوادم $countryAr وما تغيّر IP فعلياً، فأوقفت VPN ولم أسمّه مفعّلاً.\n" +
                failures.joinToString("\n") { "- $it" } +
                "\nالخوادم المجانية العامة قد تكون محجوبة/مزدحمة على شبكتك؛ جرّب دولة ثانية أو إعداد .ovpn خاصاً."
            lastResult.value = fail; return fail
        } finally { busy.value = false }
    }
}

// ---------- Embedded Tor (tor-android TorService, no Orbot) ----------
object TorState {
    val active = mutableStateOf(false)
    val status = mutableStateOf("")
    val socksPort = mutableStateOf(0)
    val exitIp = mutableStateOf("")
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

object EmbeddedTor {
    @Volatile private var service: TorService? = null
    @Volatile private var connection: ServiceConnection? = null
    @Volatile private var starting = false

    suspend fun ensureStarted(ctx: Context): Int = withContext(Dispatchers.IO) {
        if (TorState.active.value && TorState.socksPort.value > 0) return@withContext TorState.socksPort.value
        synchronized(this@EmbeddedTor) {
            if (starting) return@synchronized
            starting = true
        }
        try {
            TorState.status.value = "يشغّل Tor المدمج داخل الغراب…"
            val torrc = TorService.getTorrc(ctx)
            torrc.parentFile?.mkdirs()
            torrc.writeText(embeddedTorrc())
            val intent = Intent(ctx, TorService::class.java)
            ctx.startService(intent)
            if (connection == null) {
                val conn = object : ServiceConnection {
                    override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
                        service = (binder as? TorService.LocalBinder)?.service
                    }
                    override fun onServiceDisconnected(name: ComponentName?) { service = null }
                }
                connection = conn
                ctx.bindService(intent, conn, Context.BIND_AUTO_CREATE)
            }
            var port = 0
            repeat(60) {
                port = try { service?.socksPort ?: 0 } catch (e: Throwable) { 0 }
                if (port > 0) return@repeat
                delay(500)
            }
            if (port <= 0) port = 9050 // torrc listener; verification below decides truth
            TorState.socksPort.value = port
            port
        } finally { synchronized(this@EmbeddedTor) { starting = false } }
    }

    fun stop(ctx: Context): String {
        return try {
            connection?.let { try { ctx.unbindService(it) } catch (e: Throwable) {} }
            connection = null; service = null
            ctx.stopService(Intent(ctx, TorService::class.java))
            TorState.active.value = false; TorState.status.value = ""; TorState.exitIp.value = ""
            CrowBrowser.clearProxy()
            "أوقفت Tor المدمج."
        } catch (e: Throwable) { "تعذّر إيقاف Tor: ${e.message}" }
    }
}

fun torProxy(): Proxy = Proxy(Proxy.Type.SOCKS,
    InetSocketAddress.createUnresolved("127.0.0.1", TorState.socksPort.value.takeIf { it > 0 } ?: 9050))

suspend fun torCheck(ctx: Context? = null): String = withContext(Dispatchers.IO) {
    var lastError = ""
    repeat(18) { attempt ->
        try {
            if (ctx != null) EmbeddedTor.ensureStarted(ctx)
            val conn = URL("https://check.torproject.org/api/ip")
                .openConnection(torProxy()) as HttpURLConnection
            conn.connectTimeout = 25000; conn.readTimeout = 25000
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 TheCrow")
            val code = conn.responseCode
            val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.readText() ?: ""
            conn.disconnect()
            val o = runCatching { JSONObject(body) }.getOrNull()
            if (o?.optBoolean("IsTor") == true) {
                TorState.active.value = true
                TorState.exitIp.value = o.optString("IP")
                TorState.status.value = "متصل ومتحقق"
                CrowBrowser.applyTorProxy(TorState.socksPort.value.takeIf { it > 0 } ?: 9050)
                return@withContext "Tor المدمج داخل الغراب شغال فعلياً ✓ دون Orbot. IP الخروج: ${o.optString("IP")} — تصفحي عبر شبكة Tor (SOCKS 127.0.0.1:${TorState.socksPort.value})."
            }
            lastError = "HTTP $code: ${body.take(160)}"
        } catch (e: Throwable) {
            lastError = e.message ?: e.javaClass.simpleName
        }
        if (attempt < 17) delay(5000)
    }
    TorState.active.value = false
    TorState.status.value = "غير متصل"
    "Tor المدمج لم يكمل الاتصال بعد (${lastError.take(220)}). الشبكة قد تحجب Tor أو تحتاج وقتاً أطول؛ لم أدّعِ اتصالاً غير متحقق."
}

suspend fun torFetch(url: String, ctx: Context? = null): String = withContext(Dispatchers.IO) {
    val u = try { URL(url) } catch (e: Exception) { return@withContext "رابط غير صالح." }
    if (u.protocol !in listOf("http", "https")) return@withContext "فقط http/https عبر Tor."
    val check = torCheck(ctx)
    if (!TorState.active.value) return@withContext check
    LiveWork.browser(url, "Tor")
    try {
        val conn = u.openConnection(torProxy()) as HttpURLConnection
        conn.connectTimeout = 45000; conn.readTimeout = 45000
        conn.instanceFollowRedirects = true
        conn.setRequestProperty("User-Agent", "Mozilla/5.0 TheCrow")
        val code = conn.responseCode
        val body = (if (code in 200..399) conn.inputStream else conn.errorStream)
            ?.bufferedReader(Charsets.UTF_8)?.readText() ?: ""
        conn.disconnect()
        if (code !in 200..299) "HTTP $code عبر Tor المدمج من $url"
        else "عبر Tor المدمج — المصدر: $url\n\n" + stripHtml(body).take(12000)
    } catch (e: Throwable) {
        "تعذّر الجلب عبر Tor المدمج: ${e.message ?: e.javaClass.simpleName}"
    }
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
